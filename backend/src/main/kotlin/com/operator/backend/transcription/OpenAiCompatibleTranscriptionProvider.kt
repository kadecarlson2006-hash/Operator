package com.operator.backend.transcription

import com.operator.backend.usage.SpendMeter
import com.operator.backend.usage.SpendLimitException
import com.operator.backend.usage.Paid
import com.operator.backend.ai.AIProviderException
import com.operator.backend.ai.ProviderError
import com.operator.core.audio.PcmClip
import com.operator.core.audio.WavEncoder
import com.operator.core.transcription.Transcript
import com.operator.core.transcription.TranscriptionProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import java.io.Closeable

/**
 * Speech-to-text over the OpenAI-compatible `/audio/transcriptions` endpoint (Milestone 8).
 *
 * The credential lives here, on the backend, and never on the phone (ADR-005). Audio arrives as
 * PCM that already passed the device's voice-activity gate, is encoded to WAV in memory, posted,
 * and dropped: this class keeps no copy of it and writes nothing to disk.
 *
 * See [TranscriptionApi] for where the wire format was verified.
 */
class OpenAiCompatibleTranscriptionProvider(
    private val apiKey: String,
    private val modelId: String,
    private val baseUrl: String = DEFAULT_BASE_URL,
    /** Optional hint; leave null to let the model detect the language. */
    private val languageCode: String? = null,
    override val name: String = "openai-compatible",
    engine: HttpClientEngine? = null,
    private val spend: SpendMeter = SpendMeter(),
) : TranscriptionProvider, Closeable {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    private val client: HttpClient = (engine?.let { HttpClient(it) } ?: HttpClient(CIO) {
        engine { requestTimeout = ATTEMPT_TIMEOUT_MILLIS }
    }).config {
        expectSuccess = false
    }

    /** Audio seconds billed by the most recent call, when the provider reports them. */
    @Volatile
    var lastAudioSeconds: Double? = null
        private set

    override suspend fun transcribe(clip: PcmClip): Transcript {
        require(clip.samples.isNotEmpty()) { "Refusing to transcribe an empty clip" }
        val wav = WavEncoder.encode(clip)
        val startedAt = System.currentTimeMillis()

        val expectedUsd = clip.durationMillis / 1000.0 * SpendMeter.HEARING_USD_PER_SECOND
        val (response, body, reply) = postWithOneRetry(wav, expectedUsd)
        if (reply == null) {
            throw AIProviderException(
                "Transcription ${response.status.value}: ${ProviderError.describe(body) ?: response.status.description}",
                status = response.status.value,
                retryable = response.status.value >= 500 || response.status.value == 429,
            )
        }

        // Some gateways answer 200 with an error envelope; treat that as the failure it is.
        ProviderError.describe(body)?.let { throw AIProviderException("Transcription failed: $it") }

        val parsed = reply.getOrElse { throw AIProviderException("Unreadable transcription response") }

        // An empty transcript is a legitimate outcome, not a failure: the gate can open on a door
        // slam. Silence is a first-class result, so this returns it and lets the caller decide.
        val seconds = parsed.duration ?: parsed.usage?.seconds
        lastAudioSeconds = seconds
        return Transcript(
            text = spokenText(parsed),
            languageCode = parsed.language ?: languageCode,
            latencyMillis = System.currentTimeMillis() - startedAt,
            audioSeconds = seconds ?: clip.durationMillis / 1000.0,
            provider = name,
        )
    }

    private fun spokenText(parsed: TranscriptionResponse): String =
        if (parsed.segments.none { it.isImagined }) parsed.text.trim()
        else parsed.segments.filterNot { it.isImagined }.joinToString(" ") { it.text.trim() }.trim()

    /**
     * One retry when no response came back at all. Live, a minute of talking lost three
     * utterances: two requests stalled upstream until the client's 15 s timeout while healthy ones
     * took 0.4-6 s, and the phone uploads one at a time, so everything said meanwhile queued behind
     * them and the oldest was dropped. A stall is not slowness; asking again is what cleared the
     * same stall on the model path. An HTTP error is returned as it is - that is an answer.
     */
    private suspend fun postWithOneRetry(wav: ByteArray, expectedUsd: Double): Triple<HttpResponse, String, Result<TranscriptionResponse>?> {
        var failure: Exception? = null
        repeat(ATTEMPTS) {
            try {
                return spend.sending(Paid.HEARING, expectedUsd) { val response = client.post("$baseUrl/audio/transcriptions") {
                    header(HttpHeaders.Authorization, "Bearer $apiKey")
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                append("model", modelId)
                                append("response_format", "verbose_json")
                                languageCode?.let { append("language", it) }
                                append(
                                    key = "file",
                                    value = wav,
                                    headers = Headers.build {
                                        append(HttpHeaders.ContentType, "audio/wav")
                                        append(HttpHeaders.ContentDisposition, "filename=\"utterance.wav\"")
                                    },
                                )
                            },
                        ),
                    )
                }
                    val body = response.bodyAsText()
                    val reply = if (response.status.value in 200..299) runCatching { json.decodeFromString(TranscriptionResponse.serializer(), body) } else null
                    if (reply != null) spend.add(Paid.HEARING, reply.getOrNull()?.usage?.cost, expectedUsd)
                    Triple(response, body, reply)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SpendLimitException) {
                throw e
            } catch (e: Exception) {
                failure = e
            }
        }
        throw AIProviderException(
            "Transcription request failed after $ATTEMPTS attempts: ${failure?.message ?: failure?.let { it::class.simpleName }}",
            retryable = true,
        )
    }

    override fun close() = client.close()

    companion object {
        private const val ATTEMPTS = 2

        /** Per attempt. Thirty healthy calls in a row took 2.8 s at most; past this it has stalled, not slowed. */
        private const val ATTEMPT_TIMEOUT_MILLIS = 6_000L
        /** Overridable so the same shape can address a self-hosted or third-party endpoint. */
        const val DEFAULT_BASE_URL = "https://api.openai.com/v1"
    }
}
