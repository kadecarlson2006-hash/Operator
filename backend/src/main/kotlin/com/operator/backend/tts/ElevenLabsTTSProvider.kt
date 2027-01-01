package com.operator.backend.tts

import com.operator.backend.usage.SpendMeter
import com.operator.backend.usage.Spender
import com.operator.backend.usage.Paid
import com.operator.backend.ai.ProviderError
import com.operator.core.tts.TTSAudioStream
import com.operator.core.tts.TTSProvider
import com.operator.core.tts.TTSRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.cancel
import io.ktor.utils.io.readAvailable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.Closeable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class TTSProviderException(
    message: String,
    val status: Int? = null,
    val retryable: Boolean = false,
    /** Ours, not the provider's: the day's money is used up and nothing was sent. */
    val spent: Boolean = false,
) : RuntimeException(message)

@Serializable
private data class ElevenLabsRequest(
    val text: String,
    @SerialName("model_id") val modelId: String,
)

/** Streams ElevenLabs raw 24 kHz PCM without buffering a complete utterance in memory. */
class ElevenLabsTTSProvider(
    private val apiKey: String,
    engine: HttpClientEngine? = null,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val requestTimeoutMillis: Long = 60_000,
    private val spend: SpendMeter = SpendMeter(),
) : TTSProvider, Closeable {
    override val name = "elevenlabs"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val client = (engine?.let { HttpClient(it) } ?: HttpClient(CIO) {
        engine { requestTimeout = requestTimeoutMillis }
    }).config {
        expectSuccess = false
        install(ContentNegotiation) { json(json) }
    }
    private val streams = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val active = ConcurrentHashMap.newKeySet<ElevenLabsAudioStream>()

    override suspend fun open(request: TTSRequest): TTSAudioStream {
        require(request.text.isNotBlank()) { "speech text must not be blank" }
        val voiceId = request.voiceId?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("ElevenLabs voice ID is not configured")
        val modelId = request.modelId?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("ElevenLabs model ID is not configured")
        val expectedUsd = request.text.length * SpendMeter.SPEECH_USD_PER_CHARACTER
        if (!spend.reserve(Paid.SPEECH, expectedUsd, Spender.ASKED)) throw TTSProviderException(SpendMeter.REACHED, status = 402, spent = true)
        val setAside = AtomicBoolean(true)
        fun free() { if (setAside.getAndSet(false)) spend.release(expectedUsd) }
        // Held open by a coroutine of its own: the client streams a body only inside `execute`, and
        // outside it waited for the whole reply to be synthesised before the first byte.
        val opened = CompletableDeferred<TTSAudioStream>()
        val finished = CompletableDeferred<Unit>()
        val holder = streams.launch {
            try {
                client.preparePost("$baseUrl/text-to-speech/${voiceId.encodeURLPathPart()}/stream?output_format=$OUTPUT_FORMAT") {
                    header("xi-api-key", apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(ElevenLabsRequest(request.text, modelId))
                }.execute { response ->
                    if (response.status.value !in 200..299) throw refusal(response)
                    // Checked above, with room to spare: what is being spoken has already been paid for.
                    spend.add(Paid.SPEECH, null, expectedUsd)
                    free()
                    opened.complete(
                        ElevenLabsAudioStream(response.bodyAsChannel()) {
                            active.remove(it)
                            finished.complete(Unit)
                        }.also(active::add),
                    )
                    finished.await()
                }
            } catch (e: CancellationException) {
                if (!opened.isCompleted) spend.lost(Paid.SPEECH, e, expectedUsd)
                opened.completeExceptionally(TTSProviderException("Speech was cancelled"))
                throw e
            } catch (e: TTSProviderException) {
                opened.completeExceptionally(e)
            } catch (e: Exception) {
                if (!opened.isCompleted) spend.lost(Paid.SPEECH, e, expectedUsd)
                opened.completeExceptionally(TTSProviderException("ElevenLabs request failed: ${e::class.simpleName}", retryable = true))
            }
        }
        holder.invokeOnCompletion { free() }
        try {
            return opened.await()
        } catch (e: Throwable) {
            holder.cancel()
            throw e
        }
    }

    private suspend fun refusal(response: HttpResponse) = TTSProviderException(
        "ElevenLabs ${response.status.value}: ${ProviderError.describe(response.bodyAsText()) ?: response.status.description}",
        status = response.status.value,
        retryable = response.status == HttpStatusCode.TooManyRequests || response.status.value >= 500,
    )

    override fun cancel() = active.toList().forEach(ElevenLabsAudioStream::close)

    override fun close() {
        cancel()
        streams.cancel()
        client.close()
    }

    private class ElevenLabsAudioStream(
        private val channel: ByteReadChannel,
        private val onClose: (ElevenLabsAudioStream) -> Unit,
    ) : TTSAudioStream {
        override val sampleRateHz = SAMPLE_RATE_HZ
        override val channels = 1
        private var closed = false

        override suspend fun read(buffer: ByteArray): Int {
            if (closed) return -1
            val read = channel.readAvailable(buffer, 0, buffer.size)
            if (read == -1) close()
            return read
        }

        override fun close() {
            if (closed) return
            closed = true
            channel.cancel()
            onClose(this)
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.elevenlabs.io/v1"
        const val SAMPLE_RATE_HZ = 24_000
        const val OUTPUT_FORMAT = "pcm_24000"
    }
}
