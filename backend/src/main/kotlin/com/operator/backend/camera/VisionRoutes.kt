package com.operator.backend.camera

import com.operator.backend.ai.ProviderError
import com.operator.backend.usage.SpendLimitException
import com.operator.backend.ai.AIProviderException
import com.operator.core.tts.SpeakableText
import com.operator.backend.transcription.readBounded
import com.operator.backend.usage.Paid
import com.operator.backend.usage.SpendMeter
import com.operator.backend.usage.UsageTracker
import com.operator.core.camera.VisionConstraints
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable
import org.slf4j.LoggerFactory
import java.net.URLDecoder

@Serializable
data class LookResponse(
    val text: String,
    val model: String? = null,
    val latencyMillis: Long = 0,
    val imageBytes: Int = 0,
)

/**
 * Milestone 16 camera context.
 *
 *   POST /look   body: the image bytes, content type image/jpeg or image/png
 *   X-Operator-Question: the question, URL-encoded. Not in the address, which servers and proxies write down.
 *
 * Raw bytes rather than JSON for the same reason `/transcribe` takes raw PCM: base64 would add a
 * third to every upload on a latency path, and the caller already holds the bytes.
 *
 * The image is sent and dropped. It is never written to disk, never stored, and never attached to
 * a memory - only the description survives, and the rules the model is given forbid that
 * description from identifying anyone (ADR-049).
 *
 * Whether Operator is *allowed* to look is decided on the phone, where the camera, the permission
 * and the mode are (`CameraContextPolicy`). The backend does not re-derive that; it describes what
 * it is sent.
 */
fun Route.visionRoutes(
    provider: VisionProvider,
    usage: UsageTracker,
    maxBodyBytes: Int = DEFAULT_MAX_IMAGE_BYTES,
    spend: SpendMeter? = null,
) {
    val log = LoggerFactory.getLogger("operator-vision")

    // Asked first, so that no photograph is taken that nothing can look at.
    get("/look") {
        when {
            !provider.configured -> call.respond(HttpStatusCode.NotFound, mapOf("error" to "No vision model configured"))
            spend?.affords(Paid.VISION, SpendMeter.VISION_USD) == false -> call.respond(spend.noLooking(), mapOf("error" to SpendMeter.REACHED))
            else -> call.respond(mapOf("available" to true))
        }
    }

    post("/look") {
        val question = call.request.headers[QUESTION_HEADER]?.let { runCatching { URLDecoder.decode(it, Charsets.UTF_8) }.getOrNull() }?.trim()?.takeIf { it.isNotEmpty() }
            // An older app, or one that got it wrong. Describing the view would answer a question nobody asked.
            ?: return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "No question. Is the app as new as this computer's Operator?"))
        val mimeType = call.request.headers["Content-Type"]
            ?.substringBefore(';')
            ?.trim()
            ?.takeIf { it in ALLOWED_IMAGE_TYPES }
            ?: run {
                call.respond(
                    HttpStatusCode.UnsupportedMediaType,
                    mapOf("error" to "Content-Type must be one of ${ALLOWED_IMAGE_TYPES.joinToString()}"),
                )
                return@post
            }

        val bytes = call.receiveChannel().readBounded(maxBodyBytes)
        if (bytes == null) {
            call.respond(
                HttpStatusCode.PayloadTooLarge,
                mapOf("error" to "image exceeds $maxBodyBytes bytes"),
            )
            return@post
        }
        if (bytes.isEmpty()) {
            call.respond(HttpStatusCode.BadRequest, mapOf("error" to "no image"))
            return@post
        }

        // Before the model, whatever the phone allowed: the picture of a stranger goes nowhere.
        if (VisionConstraints.asksWho(question)) {
            call.respond(LookResponse(text = VisionConstraints.WILL_NOT_IDENTIFY, imageBytes = bytes.size))
            return@post
        }

        val description = try {
            provider.describe(question.take(MAX_QUESTION_CHARS), bytes, mimeType)
        } catch (e: AIProviderException) {
            if (e is SpendLimitException) return@post call.respond(spend.noLooking(), mapOf("error" to e.message))
            // Neither the question nor the description: what a camera saw is exactly the thing that
            // should not accumulate in a log file.
            log.warn("Look failed: {}", ProviderError.forLog(e.message))
            val status = when {
                e.status == null -> HttpStatusCode.ServiceUnavailable
                e.status in 400..499 -> HttpStatusCode.UnprocessableEntity
                else -> HttpStatusCode.BadGateway
            }
            call.respond(status, mapOf("error" to (e.message ?: "vision failed")))
            return@post
        }

        usage.record(
            kind = "vision",
            provider = "openrouter",
            model = description.model ?: "unknown",
            tier = "VISION",
            // Counted as characters rather than tokens: what an image costs in tokens depends on
            // the model's own tiling, which is not reported, and inventing a number would be worse
            // than recording the one thing actually known.
            characters = bytes.size,
            latencyMillis = description.latencyMillis,
        )
        call.respond(
            LookResponse(
                text = SpeakableText.clean(VisionConstraints.review(description.text)),
                model = description.model,
                latencyMillis = description.latencyMillis,
                imageBytes = description.imageBytes,
            ),
        )
    }
}

private const val QUESTION_HEADER = "X-Operator-Question"
private const val MAX_QUESTION_CHARS = 500
private val ALLOWED_IMAGE_TYPES = setOf("image/jpeg", "image/png", "image/webp")

/** A glasses photo, not a raw sensor dump. Large enough for a JPEG, small enough to bound cost. */
private const val DEFAULT_MAX_IMAGE_BYTES = 6 * 1024 * 1024

/** Looking stops before answering does, and the phone should not say that everything has. */
private fun SpendMeter?.noLooking(): HttpStatusCode =
    if (this?.affords(Paid.MODEL, SpendMeter.MODEL_USD) == true) HttpStatusCode.TooManyRequests else HttpStatusCode.PaymentRequired
