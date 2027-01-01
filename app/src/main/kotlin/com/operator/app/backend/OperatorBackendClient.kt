package com.operator.app.backend

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.cancel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.Closeable

@Serializable
data class AskRequest(
    val prompt: String,
    val tier: String? = null,
    val sessionId: String? = null,
    /** Operator mode decides which memory scopes the backend may read (ADR-026). */
    val mode: String? = null,
    val wit: String? = null,
    /** The rolling conversation window (Milestone 11), oldest line first. */
    val transcript: List<String> = emptyList(),
    /** So "today" is the user's today. */
    val timeZone: String? = null,
)

/** A memory the backend put in front of the model, with the reason it chose it. */
@Serializable
data class UsedMemory(val id: String, val type: String, val content: String, val confidence: Float = 0f, val why: String = "")

/** Present when the request was an explicit "remember that…" command. */
@Serializable
data class MemoryWritten(val id: String, val type: String, val content: String, val updatedExisting: Boolean = false, val embedded: Boolean = false)

@Serializable
data class AskResponse(
    val text: String,
    val model: String,
    val tier: String,
    val routingReason: String? = null,
    val promptVersion: String? = null,
    val latencyMillis: Long = 0,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val costUsd: Double? = null,
    val upstreamProvider: String? = null,
    val memoriesUsed: List<UsedMemory> = emptyList(),
    /** Transcript lines the backend actually used, after its own cap. */
    val transcriptLines: Int = 0,
    val memoryWritten: MemoryWritten? = null,
    val retrievalMillis: Long? = null,
    val semanticRetrieval: Boolean = false,
    val retrievalNote: String? = null,
)

/** The transcript of one utterance (Milestone 8). */
@Serializable
data class TranscribeResponse(
    val text: String,
    val provider: String = "",
    val languageCode: String? = null,
    val audioSeconds: Double? = null,
    val latencyMillis: Long = 0,
    /** True when the audio held no recognisable speech. Silence is a result, not an error. */
    val empty: Boolean = false,
)

/** What the camera saw, in words. The picture itself is already gone. */
@Serializable
data class LookResponse(val text: String = "", val model: String? = null, val latencyMillis: Long = 0)

/** What the decision stage decided (Milestone 12). Silence is the ordinary answer. */
@Serializable
data class DecideResponse(
    val shouldSpeak: Boolean = false,
    val category: String = "NO_RESPONSE",
    /** A short diagnostic label, never the model's reasoning. */
    val reasonCode: String? = null,
    val response: String? = null,
    /** Said after the answer, and not part of it. */
    val notice: String? = null,
    val confidence: Float = 0f,
    val urgency: Float = 0f,
    val relevance: Float = 0f,
    /** True when the local rules refused before any model was consulted. */
    val gatedLocally: Boolean = false,
    val modelCalled: Boolean = false,
    val model: String? = null,
    /** True when the model wanted to speak and the local rules overruled it. */
    val suppressedAfterModel: Boolean = false,
    val latencyMillis: Long = 0,
    /** True when live search backed the answer rather than the model's own recollection. */
    val searched: Boolean = false,
    /** Who supplied it, when that was not a web search. */
    val liveSource: String? = null,
    /** Where the time went: memory retrieval, then the model call including any search. */
    val retrievalMillis: Long = 0,
    val modelMillis: Long = 0,
    /** Turning what was said into a search query, before the search could start. */
    val rewriteMillis: Long = 0,
    /** The user's alone: made from what they had remembered, or from their reminders. */
    val forUser: Boolean = false,
    /** What was stored, to be said instead of [response] when it was put together from more than one line. */
    val readBack: String? = null,
    /** Operator asked something, and a word or two said next may be the answer. */
    val expectsReply: Boolean = false,
)

@Serializable
private data class DecideRequest(
    val trigger: String,
    val transcript: List<String> = emptyList(),
    val mode: String? = null,
    val wit: String? = null,
    val recentComments: List<String> = emptyList(),
    val muted: Boolean = false,
    val sessionId: String? = null,
    val question: String? = null,
    val conversation: List<String> = emptyList(),
    /** So "today" is the user's today. */
    val timeZone: String? = null,
    val replyTo: String? = null,
    val named: Boolean = true,
    val turn: Long? = null,
)

/** One thing Operator was asked to remember. */
@Serializable
data class SavedMemory(val id: String, val content: String)

/** Milestone 14: what the user thought of something Operator said. */
@Serializable
data class FeedbackRequest(
    val comment: String,
    val verdict: String,
    val trigger: String = "AMBIENT",
    val confidence: Float = 0f,
    val relevance: Float = 0f,
    val category: String? = null,
    val sessionId: String? = null,
)

@Serializable
data class FeedbackResponse(
    val id: String = "",
    val verdict: String = "",
    /** How much the floors are now raised. Shown so the effect of a tap is visible, not magic. */
    val penalty: Float = 0f,
    val note: String = "",
)

/** A failed backend call, already phrased for the user. */
class BackendException(
    message: String,
    /** Nothing answered at all, as opposed to answering with a refusal. */
    val unreachable: Boolean = false,
    /** The day's money is used up (ADR-060). Trying again will not help until tomorrow. */
    val spent: Boolean = false,
    /** Only looking and searching are over for today. Questions are still answered. */
    val extrasSpent: Boolean = false,
) : Exception(message)

/**
 * Talks to the Operator backend (Milestone 6). The phone holds no provider credentials: it sends
 * a prompt to `POST /ai/respond` and renders what comes back (ADR-005).
 */
interface OperatorBackend {
    val configured: Boolean
    suspend fun ask(
        prompt: String,
        tier: String? = null,
        sessionId: String? = null,
        mode: String? = null,
        wit: String? = null,
        transcript: List<String> = emptyList(),
    ): AskResponse

    /**
     * Sends one utterance for transcription. [pcm] is little-endian PCM-16, which is what
     * AudioRecord produces; sending it raw avoids the third that base64 would add on the
     * latency path.
     */
    suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int = 1, sessionId: String? = null, overheard: Boolean = false): TranscribeResponse

    /** The spending notice was spoken, so it need not be sent again. */
    suspend fun noticeHeard() = Unit

    /** Asks whether Operator should say anything at all (Milestone 12). */
    suspend fun decide(
        trigger: String,
        transcript: List<String> = emptyList(),
        mode: String? = null,
        wit: String? = null,
        recentComments: List<String> = emptyList(),
        muted: Boolean = false,
        sessionId: String? = null,
        /** What was asked, name removed. Null lets the backend take the last line heard. */
        question: String? = null,
        /** What was said between the user and Operator lately. */
        conversation: List<String> = emptyList(),
        /** What Operator had asked, when this may be the answer. */
        replyTo: String? = null,
        named: Boolean = true,
        /** Counts what was said by name. A gap means something was said that did not come here. */
        turn: Long? = null,
    ): DecideResponse

    /** Everything kept, newest first. */
    suspend fun memories(): List<SavedMemory> = emptyList()

    /** Deletes one for good. */
    suspend fun forget(id: String) { throw BackendException("This backend keeps no memories") }

    /** Whether a photograph would be looked at. Asked before one is taken. */
    suspend fun canLook(): Boolean = false

    /** Describes one photograph. */
    suspend fun look(question: String, image: ByteArray, mimeType: String): LookResponse =
        throw BackendException("This backend cannot look at pictures")

    /**
     * Records what the user thought of a comment (Milestone 14). The backend decides what to do
     * with it; the phone only reports the verdict and the scores the comment carried.
     */
    suspend fun sendFeedback(
        comment: String,
        verdict: String,
        trigger: String = "AMBIENT",
        confidence: Float = 0f,
        relevance: Float = 0f,
        category: String? = null,
        sessionId: String? = null,
    ): FeedbackResponse = throw BackendException("This backend does not accept feedback")

    fun close() = Unit
}

interface SpeechAudioStream : Closeable {
    val sampleRateHz: Int
    val channels: Int
    suspend fun read(buffer: ByteArray): Int
}

interface OperatorSpeechBackend {
    val speechConfigured: Boolean
    suspend fun openSpeech(text: String): SpeechAudioStream
}

/** Ktor/OkHttp implementation. */
class OperatorBackendClient(
    private val address: () -> String?,
    /** Pairs this phone with the backend; put there by the build (ADR-055). Not a provider key. */
    private val token: () -> String? = { null },
    /** Told whenever nothing answers, so that the computer can be looked for. */
    private val onUnreachable: () -> Unit = {},
    /** It answered, whatever was thought of it before. */
    private val onReached: () -> Unit = {},
) : OperatorBackend, OperatorSpeechBackend {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val streams = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client by lazy {
        HttpClient(OkHttp) {
            // Just above the longest the backend will take over an answer, so that the backend
            // bounds the wait and its own error arrives rather than a false "unreachable".
            engine { config { readTimeout(70, java.util.concurrent.TimeUnit.SECONDS) } }
            expectSuccess = false
            install(ContentNegotiation) { json(json) }
        }
    }

    override val configured: Boolean get() = !address().isNullOrBlank()
    override val speechConfigured: Boolean get() = configured

    private fun base(): String = address()?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        ?: throw BackendException("No backend address yet.")

    private fun HttpRequestBuilder.authorize() {
        token()?.takeIf { it.isNotBlank() }?.let { header(HttpHeaders.Authorization, "Bearer $it") }
    }

    /**
     * One request, with every way it can fail turned into a [BackendException]. The body is read
     * inside the same guard: a link lost halfway through a reply used to escape it and take the
     * app down.
     */
    private suspend inline fun <reified T> post(path: String, what: String, crossinline fill: HttpRequestBuilder.() -> Unit): T {
        val base = base()
        val (status, text) = try {
            val response = client.post("$base$path") { authorize(); fill() }
            response.status.value to response.bodyAsText()
        } catch (e: CancellationException) {
            // The user changing their mind, not the backend being unreachable.
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Backend unreachable: ${e::class.simpleName}")
            throw unreachable()
        }
        if (status !in 200..299) throw BackendException(refusal(what, status, text), spent = status == PAYMENT_REQUIRED, extrasSpent = path == "/look" && status == TOO_MANY)
        onReached()
        return try {
            json.decodeFromString<T>(text)
        } catch (e: Exception) {
            throw BackendException("$what: unreadable reply.")
        }
    }

    private fun unreachable(): BackendException {
        onUnreachable()
        return BackendException("Can't reach your computer.", unreachable = true)
    }

    /** Whether an Operator that knows this phone is at [at]. Quick, because several may be tried. */
    suspend fun probe(at: String): Reach = try {
        withTimeout(if (BackendLocator.isTunnel(at)) TUNNEL_TIMEOUT_MILLIS else PROBE_TIMEOUT_MILLIS) {
            val status = client.get("$at/paired") { authorize() }.status.value
            when (status) {
                in 200..299 -> Reach.CONNECTED
                401 -> Reach.NOT_PAIRED
                else -> Reach.NOT_FOUND
            }
        }
    } catch (_: TimeoutCancellationException) {
        Reach.NOT_FOUND
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Reach.NOT_FOUND
    }

    private fun refusal(what: String, status: Int, body: String): String {
        val said = runCatching { json.parseToJsonElement(body).jsonObject["error"]?.jsonPrimitive?.content }.getOrNull()
        return if (status == 401) said ?: "This phone is not paired with Operator."
        else "$what failed ($status)${said?.let { ": $it" } ?: ""}"
    }

    override suspend fun ask(
        prompt: String,
        tier: String?,
        sessionId: String?,
        mode: String?,
        wit: String?,
        transcript: List<String>,
    ): AskResponse = post("/ai/respond", "Asking") { jsonBody(AskRequest(prompt, tier, sessionId, mode, wit, transcript, java.util.TimeZone.getDefault().id)) }

    override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse =
        post("/transcribe?sampleRateHz=$sampleRateHz&channels=$channels${sessionId?.let { "&sessionId=$it" } ?: ""}${if (overheard) "&overheard=true" else ""}", "Transcription") {
            contentType(ContentType.Application.OctetStream)
            setBody(pcm)
        }

    override suspend fun canLook(): Boolean {
        val base = base()
        val (status, text) = try {
            withTimeoutOrNull(PROBE_TIMEOUT_MILLIS) { client.get("$base/look") { authorize() }.let { it.status.value to it.bodyAsText() } }
                ?: throw java.io.IOException("no answer")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw unreachable()
        }
        // Only "not found" means no model is set up. Anything else, such as a phone that is not paired, is its own fault.
        if (status == NOT_FOUND) return false
        if (status !in 200..299) throw BackendException(refusal("Looking", status, text), spent = status == PAYMENT_REQUIRED, extrasSpent = status == TOO_MANY)
        return true
    }

    override suspend fun memories(): List<SavedMemory> = reading("Your memories") { client.get("${base()}/memory/search?limit=200") { authorize() } }
        .let { text -> try { json.decodeFromString<List<SavedMemory>>(text) } catch (e: Exception) { throw BackendException("Your memories: unreadable reply.") } }

    override suspend fun forget(id: String) { reading("Forgetting") { client.delete("${base()}/memory/$id") { authorize() } } }

    private suspend fun reading(what: String, ask: suspend () -> io.ktor.client.statement.HttpResponse): String {
        val (status, text) = try {
            withTimeoutOrNull(LIST_TIMEOUT_MILLIS) { ask().let { it.status.value to it.bodyAsText() } } ?: throw java.io.IOException("no answer")
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackendException) {
            throw e
        } catch (e: Exception) {
            throw unreachable()
        }
        if (status !in 200..299) throw BackendException(refusal(what, status, text))
        return text
    }

    override suspend fun noticeHeard() {
        client.post("${base()}/usage/heard") { authorize() }
    }

    override suspend fun look(question: String, image: ByteArray, mimeType: String): LookResponse =
        post("/look", "Looking") {
            header("X-Operator-Question", java.net.URLEncoder.encode(question, "UTF-8"))
            contentType(ContentType.parse(mimeType))
            setBody(image)
        }

    override suspend fun decide(
        trigger: String,
        transcript: List<String>,
        mode: String?,
        wit: String?,
        recentComments: List<String>,
        muted: Boolean,
        sessionId: String?,
        question: String?,
        conversation: List<String>,
        replyTo: String?,
        named: Boolean,
        turn: Long?,
    ): DecideResponse = withTimeoutOrNull(DECIDE_TIMEOUT_MILLIS) { post<DecideResponse>("/decide", "Deciding") {
        jsonBody(DecideRequest(trigger, transcript, mode, wit, recentComments, muted, sessionId, question, conversation, java.util.TimeZone.getDefault().id, replyTo, named, turn))
    } } ?: throw BackendException("That took too long to answer.")

    override suspend fun sendFeedback(
        comment: String,
        verdict: String,
        trigger: String,
        confidence: Float,
        relevance: Float,
        category: String?,
        sessionId: String?,
    ): FeedbackResponse = post("/feedback", "Feedback") {
        jsonBody(FeedbackRequest(comment, verdict, trigger, confidence, relevance, category, sessionId))
    }

    /**
     * Opens the voice stream and returns as soon as it starts.
     *
     * The response is held open by a coroutine of its own because the client keeps a body streaming
     * only inside `execute`; outside it, the whole reply is downloaded before the first byte is
     * handed over, and every answer waited for its last word to be synthesised.
     */
    override suspend fun openSpeech(text: String): SpeechAudioStream {
        val base = base()
        val opened = CompletableDeferred<SpeechAudioStream>()
        val finished = CompletableDeferred<Unit>()
        val holder = streams.launch {
            try {
                client.preparePost("$base/tts/synthesize") { authorize(); jsonBody(SynthesizeRequest(text)) }.execute { response ->
                    if (response.status.value !in 200..299) {
                        throw BackendException(refusal("Speaking", response.status.value, response.bodyAsText()), spent = response.status.value == PAYMENT_REQUIRED)
                    }
                    val sampleRate = response.headers["X-Operator-Sample-Rate"]?.toIntOrNull()
                    val channels = response.headers["X-Operator-Channels"]?.toIntOrNull()
                    if (sampleRate == null || sampleRate !in 8_000..48_000 || channels != 1) {
                        throw BackendException("Speaking: unsupported audio ($sampleRate Hz, $channels channels)")
                    }
                    opened.complete(BackendSpeechAudioStream(response.bodyAsChannel(), sampleRate, channels) { finished.complete(Unit) })
                    finished.await()
                }
            } catch (e: CancellationException) {
                opened.completeExceptionally(BackendException("Speaking was stopped."))
                throw e
            } catch (e: BackendException) {
                opened.completeExceptionally(e)
            } catch (e: Exception) {
                Log.w(TAG, "Speech backend unreachable: ${e::class.simpleName}")
                opened.completeExceptionally(unreachable())
            }
        }
        try {
            return opened.await()
        } catch (e: Throwable) {
            holder.cancel()
            throw e
        }
    }

    private inline fun <reified T> HttpRequestBuilder.jsonBody(body: T) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    override fun close() {
        streams.cancel()
        runCatching { client.close() }
    }

    private companion object {
        const val TAG = "OperatorBackendClient"
        /** Past the longest deadline the backend can be given (25 s), so its own apology arrives first. */
        const val DECIDE_TIMEOUT_MILLIS = 30_000L
        const val NOT_FOUND = 404
        const val LIST_TIMEOUT_MILLIS = 10_000L
        const val PROBE_TIMEOUT_MILLIS = 2_000L
        /** Over mobile data, and the first time the tunnel is used in a while. */
        const val TUNNEL_TIMEOUT_MILLIS = 6_000L
        const val PAYMENT_REQUIRED = 402
        const val TOO_MANY = 429
    }
}

@Serializable
private data class SynthesizeRequest(val text: String)

private class BackendSpeechAudioStream(
    private val channel: ByteReadChannel,
    override val sampleRateHz: Int,
    override val channels: Int,
    private val onClose: () -> Unit,
) : SpeechAudioStream {
    override suspend fun read(buffer: ByteArray): Int = channel.readAvailable(buffer, 0, buffer.size)
    override fun close() {
        channel.cancel()
        onClose()
    }
}
