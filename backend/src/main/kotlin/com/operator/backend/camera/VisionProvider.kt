package com.operator.backend.camera

import com.operator.backend.usage.SpendMeter
import com.operator.backend.usage.SpendLimitException
import com.operator.backend.usage.Paid
import com.operator.backend.ai.ChatCompletionResponse
import com.operator.backend.ai.AIProviderException
import com.operator.backend.ai.ProviderError
import com.operator.core.camera.SceneDescription
import com.operator.core.camera.VisionConstraints
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import java.io.Closeable
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory

/** Describes an image. Nothing else: no identification, no storage (ADR-049). */
interface VisionProvider {
    val configured: Boolean
    suspend fun describe(question: String, image: ByteArray, mimeType: String): SceneDescription
    fun close() = Unit
}

/** The honest default when no vision model is configured. */
object NoVisionProvider : VisionProvider {
    override val configured = false
    override suspend fun describe(question: String, image: ByteArray, mimeType: String): SceneDescription =
        throw AIProviderException("No vision model configured; set OPERATOR_VISION_MODEL_ID")
}

/**
 * Milestone 16 vision over OpenRouter.
 *
 * The rules in [VisionConstraints] go in the system prompt on every call rather than being set
 * once somewhere: they are the reason this feature is allowed to exist, and a prompt that can be
 * edited without them is a prompt that will eventually be edited without them.
 */
class OpenRouterVisionProvider(
    private val apiKey: String,
    private val modelId: String,
    engine: HttpClientEngine? = null,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val requestTimeoutMillis: Long = 60_000,
    private val routing: com.operator.backend.ai.ProviderPreferences? = null,
    private val spend: SpendMeter = SpendMeter(),
) : VisionProvider, Closeable {

    private val log = LoggerFactory.getLogger("operator-vision")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    override val configured = apiKey.isNotBlank() && modelId.isNotBlank()

    private val client: HttpClient = (engine?.let { HttpClient(it) } ?: HttpClient(CIO) {
        engine { requestTimeout = requestTimeoutMillis }
    }).config {
        expectSuccess = false
        install(ContentNegotiation) { json(json) }
    }

    override suspend fun describe(question: String, image: ByteArray, mimeType: String): SceneDescription {
        if (!configured) throw AIProviderException("No vision model configured; set OPERATOR_VISION_MODEL_ID")
        if (image.isEmpty()) throw AIProviderException("No image to look at")

        val body = VisionRequestBody(
            model = modelId,
            messages = listOf(
                VisionMessage(
                    role = "system",
                    content = listOf(VisionContentPart(VisionContentPart.TEXT, text = SYSTEM_PROMPT)),
                ),
                VisionMessage(
                    role = "user",
                    content = listOf(
                        VisionContentPart(VisionContentPart.TEXT, text = "The user, who is wearing the camera, asked: $question"),
                        VisionContentPart(
                            VisionContentPart.IMAGE_URL,
                            imageUrl = VisionImageUrl(dataUrl(image, mimeType)),
                        ),
                    ),
                ),
            ),
            maxTokens = MAX_OUTPUT_TOKENS,
            temperature = 0.2,
            provider = routing,
        )

        val startedAt = System.nanoTime()
        val (response, text, reply) = try {
            spend.sending(Paid.VISION, SpendMeter.VISION_USD) { val response = client.post("$baseUrl/chat/completions") {
                header("Authorization", "Bearer $apiKey")
                header("X-OpenRouter-Title", "Operator")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
                val text = response.bodyAsText()
                val reply = if (response.status.isSuccess()) runCatching { json.decodeFromString(ChatCompletionResponse.serializer(), text) } else null
                if (reply != null) spend.add(Paid.VISION, reply.getOrNull()?.usage?.cost, SpendMeter.VISION_USD)
                Triple(response, text, reply)
            }
        } catch (e: SpendLimitException) {
            throw e
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AIProviderException("Vision request failed: ${e.message ?: e::class.simpleName}", retryable = true)
        }
        val latency = (System.nanoTime() - startedAt) / 1_000_000

        if (reply == null) {
            throw AIProviderException(
                "Vision ${response.status.value}: ${ProviderError.describe(text) ?: response.status.description}",
                status = response.status.value,
                retryable = response.status.value >= 500 || response.status == HttpStatusCode.TooManyRequests,
            )
        }
        val parsed = reply.getOrElse {
            // Length only. A vision response describes a real room, and a failed parse is not a
            // reason to write that description into a log file.
            log.warn("Unparseable vision response ({} bytes)", text.length)
            throw AIProviderException("Vision returned an unreadable response")
        }
        val content = parsed.choices.firstOrNull()?.message?.content
        if (content.isNullOrBlank()) {
            // Never the body itself: on a reply with no content the rest of it can still describe the
            // room, and this message is both logged and returned.
            throw AIProviderException(ProviderError.describe(text)?.let { "Vision failed: $it" } ?: "Vision returned no description")
        }
        return SceneDescription(
            text = content.trim(),
            model = parsed.model ?: modelId,
            latencyMillis = latency,
            imageBytes = image.size,
        )
    }

    override fun close() { runCatching { client.close() } }

    companion object {
        const val DEFAULT_BASE_URL = "https://openrouter.ai/api/v1"
        private const val MAX_OUTPUT_TOKENS = 300

        val SYSTEM_PROMPT: String = buildString {
            appendLine("You are Operator's eyes. You describe what is in front of the user, briefly.")
            appendLine("Answer the question first. One or two short sentences, spoken aloud: no preamble, lists or symbols.")
            appendLine()
            append(VisionConstraints.promptBlock())
        }
    }
}
