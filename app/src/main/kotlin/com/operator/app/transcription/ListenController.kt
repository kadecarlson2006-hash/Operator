package com.operator.app.transcription

import android.util.Log
import com.operator.app.audio.MicrophoneSource
import com.operator.app.backend.BackendException
import com.operator.app.backend.OperatorBackend
import com.operator.app.backend.TranscribeResponse
import com.operator.core.audio.PcmClip
import com.operator.core.audio.RouteSelection
import com.operator.core.audio.SpeechSegmenter
import com.operator.core.audio.VoiceActivityDetector
import com.operator.core.transcription.RollingTranscript
import com.operator.core.transcription.Speaker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ListenStatus(val label: String) {
    IDLE("Idle"),
    CALIBRATING("Learning the room"),
    LISTENING("Listening"),
    CAPTURING("Capturing speech"),
    TRANSCRIBING("Transcribing"),
    RECONNECTING("Reconnecting to the microphone"),
    ERROR("Error"),
}

/** One finished utterance. Held in memory only, and only until the panel is cleared. */
data class TranscriptLine(
    val text: String,
    val empty: Boolean,
    val audioSeconds: Double?,
    /** Backend-reported provider latency. */
    val latencyMillis: Long?,
    /** Measured on the phone: utterance ended to transcript rendered. */
    val roundTripMillis: Long?,
)

data class ListenState(
    val status: ListenStatus = ListenStatus.IDLE,
    val listening: Boolean = false,
    /** Most recent frame level (0..1), for the meter. */
    val level: Float = 0f,
    val transcripts: List<TranscriptLine> = emptyList(),
    val utterances: Int = 0,
    val route: String? = null,
    val error: String? = null,
)

interface ListeningSession {
    val listening: Boolean
    fun start(selection: RouteSelection)
    fun stop()
}

/**
 * The hearing path on the phone (Milestone 8): open microphone → voice-activity detection →
 * one utterance → backend → transcript.
 *
 * Two rules from the brief are structural here rather than incidental:
 *  - Silence never leaves the device. Frames the detector rejects are dropped where they are
 *    read; only a complete utterance is ever uploaded.
 *  - No raw audio is retained. Segments are handed to the uploader and released; transcripts are
 *    a bounded in-memory list that is never written to disk, and the text is not logged.
 */
class ListenController(
    private val microphone: MicrophoneSource,
    private val backend: OperatorBackend,
    private val scope: CoroutineScope,
    /** The rolling window each transcript joins (Milestone 11). */
    private val transcript: RollingTranscript = RollingTranscript(),
    private val sessionId: String? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxTranscripts: Int = 10,
) : ListeningSession {
    private val _state = MutableStateFlow(ListenState())
    val state: StateFlow<ListenState> = _state.asStateFlow()

    private var listenJob: Job? = null
    private var uploadJob: Job? = null

    /**
     * Utterances waiting to be transcribed. Bounded, and the oldest is dropped under pressure:
     * a backlog of stale speech is worth less than staying responsive, and an unbounded queue
     * would hold raw audio in memory indefinitely.
     */
    private var queue: Channel<Utterance>? = null

    /** What the room sounded like when the microphone last closed, and through which one. */
    private class LearnedRoom(val selection: RouteSelection, val noiseFloor: Float, val atMillis: Long)
    private var room: LearnedRoom? = null

    private class Utterance(val clip: PcmClip, val endedAtMillis: Long) {
        /** When the first word was spoken: the clip runs up to the moment the segment closed. */
        val startedAtMillis: Long get() = endedAtMillis - clip.samples.size * 1_000L / clip.sampleRateHz
    }

    override val listening: Boolean get() = listenJob?.isActive == true

    override fun start(selection: RouteSelection) {
        if (listening) return
        if (!backend.configured) {
            _state.update { it.copy(status = ListenStatus.ERROR, error = "No backend URL configured. Set OPERATOR_BACKEND_URL in local.properties.") }
            return
        }
        val channel = Channel<Utterance>(capacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        queue = channel
        _state.update { it.copy(status = ListenStatus.CALIBRATING, listening = true, error = null) }

        uploadJob = scope.launch {
            // Several uploads at once, delivered in the order spoken. One at a time, a single
            // stalled transcription held up everything behind it: live, a minute of talking lost
            // three utterances off the end of this queue while one request hung for 15 s. In
            // order, because the rolling window appends as lines arrive and the decision stage
            // reads the last line as the latest thing said.
            val permits = Semaphore(MAX_UPLOADS_IN_FLIGHT)
            val inOrder = Channel<Pair<Utterance, Deferred<Result<TranscribeResponse>>>>(capacity = MAX_UPLOADS_IN_FLIGHT)
            launch { for ((utterance, result) in inOrder) deliver(utterance, result.await()) }
            for (utterance in channel) {
                permits.acquire()
                inOrder.send(utterance to async { try { upload(utterance) } finally { permits.release() } })
            }
            inOrder.close()
        }

        listenJob = scope.launch {
            // Passed explicitly rather than inherited: this is the one place that knows the frame
            // size, so it is the only place the milliseconds-to-frames arithmetic can be checked.
            // Operator closes the microphone to speak and reopens it straight after, which is
            // exactly when a follow-up comes. Relearning the same room made it deaf for that second.
            val known = room?.takeIf { it.selection == selection && clock() - it.atMillis < ROOM_REMEMBERED_MILLIS }
            val detector = VoiceActivityDetector(
                calibrationFrames = if (known == null) CALIBRATION_FRAMES else SETTLE_FRAMES,
                hangoverFrames = HANGOVER_FRAMES,
                knownNoiseFloor = known?.noiseFloor,
            )
            val segmenter = SpeechSegmenter(
                sampleRateHz = SAMPLE_RATE_HZ,
                frameSamples = FRAME_SAMPLES,
                detector = detector,
                preRollFrames = PRE_ROLL_FRAMES,
                minSpeechMillis = MIN_SPEECH_MILLIS,
                maxSegmentMillis = MAX_SEGMENT_MILLIS,
            )
            try {
                listenWithRetry(selection) { frame ->
                    val segment = segmenter.accept(frame)
                    _state.update {
                        it.copy(
                            level = segmenter.level,
                            error = if (it.status == ListenStatus.RECONNECTING) null else it.error,
                            route = microphone.actualRoute?.summary ?: it.route,
                            status = when {
                                it.status == ListenStatus.TRANSCRIBING -> it.status
                                detector.calibrating -> ListenStatus.CALIBRATING
                                segmenter.capturing -> ListenStatus.CAPTURING
                                else -> ListenStatus.LISTENING
                            },
                        )
                    }
                    if (segment != null) {
                        _state.update { it.copy(utterances = it.utterances + 1) }
                        channel.trySend(Utterance(segment, clock()))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Listening stopped", e)
                _state.update { it.copy(status = ListenStatus.ERROR, listening = false, error = e.message ?: e::class.simpleName) }
            } finally {
                if (!detector.calibrating) room = LearnedRoom(selection, detector.noiseFloor, clock())
                // Anything still being spoken when we stop is not uploaded: the user asked us to stop.
                segmenter.reset()
                channel.close()
            }
        }
    }

    /**
     * Keeps the microphone open through a brief failure. A Bluetooth link drops for a second when
     * the glasses are taken off or a call ends, and that used to end listening for good while the
     * notification went on saying Operator was listening.
     */
    private suspend fun listenWithRetry(selection: RouteSelection, onFrame: suspend (ShortArray) -> Unit) {
        var failures = 0
        while (true) {
            try {
                microphone.listen(selection).collect { frame ->
                    failures = 0
                    onFrame(frame)
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (failures == RETRY_DELAYS_MILLIS.size) throw e
                Log.w(TAG, "Microphone lost, trying again", e)
                _state.update { it.copy(status = ListenStatus.RECONNECTING, error = e.message ?: e::class.simpleName) }
                delay(RETRY_DELAYS_MILLIS[failures++])
            }
        }
    }

    /** Stops immediately. In-flight audio is discarded rather than uploaded after the fact. */
    override fun stop() {
        listenJob?.cancel()
        listenJob = null
        uploadJob?.cancel()
        uploadJob = null
        queue?.close()
        queue = null
        _state.update {
            it.copy(
                status = if (it.status == ListenStatus.ERROR) it.status else ListenStatus.IDLE,
                listening = false,
                level = 0f,
            )
        }
    }

    /**
     * Drops every transcript held in memory, including the rolling window. CLEAR has to mean
     * cleared: leaving the window populated would keep feeding prompts what the user just asked
     * to forget.
     */
    fun clearTranscripts() {
        transcript.clear()
        _state.update { it.copy(transcripts = emptyList(), utterances = 0) }
    }

    /** The network half: may run alongside other uploads. Only a backend failure is caught. */
    private suspend fun upload(utterance: Utterance): Result<TranscribeResponse> {
        _state.update { it.copy(status = ListenStatus.TRANSCRIBING) }
        return try {
            Result.success(
                backend.transcribe(
                    pcm = utterance.clip.samples.toLittleEndianBytes(),
                    sampleRateHz = utterance.clip.sampleRateHz,
                    channels = utterance.clip.channels,
                    sessionId = sessionId,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackendException) {
            Result.failure(e)
        }
    }

    /** The delivery half: strictly one at a time, in the order the utterances were spoken. */
    private fun deliver(utterance: Utterance, result: Result<TranscribeResponse>) {
        try {
            val response = result.getOrThrow()
            val line = TranscriptLine(
                text = response.text,
                empty = response.empty || response.text.isBlank(),
                audioSeconds = response.audioSeconds,
                latencyMillis = response.latencyMillis,
                roundTripMillis = clock() - utterance.endedAtMillis,
            )
            // Joins the rolling window (Milestone 11). Speaker is UNKNOWN: the provider returns
            // text, not diarisation. Empty results are not turns and are not added.
            if (!line.empty) transcript.add(response.text, Speaker.UNKNOWN, utterance.endedAtMillis, utterance.startedAtMillis)
            _state.update {
                it.copy(
                    transcripts = (it.transcripts + line).takeLast(maxTranscripts),
                    status = if (it.listening) ListenStatus.LISTENING else ListenStatus.IDLE,
                    error = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackendException) {
            // Deliberately no transcript text in the log: transcript logging is off by default.
            Log.w(TAG, "Transcription failed")
            _state.update {
                it.copy(
                    status = if (it.listening) ListenStatus.LISTENING else ListenStatus.IDLE,
                    error = e.message,
                )
            }
        }
    }

    /**
     * Internal rather than private so the tests can feed exactly as much silence as
     * [CALIBRATION_FRAMES] requires, instead of hard-coding a number that goes stale the next time
     * calibration changes - which is how the last change broke six of them.
     */
    internal companion object {
        const val TAG = "ListenController"
        const val SAMPLE_RATE_HZ = 16_000
        const val FRAME_SAMPLES = 320 // 20 ms

        /**
         * Sound, not counting pauses. "Yes" and "stop" run about 250 ms; a knock or the
         * attention chime does not reach this.
         */
        const val MIN_SPEECH_MILLIS = 180L

        /**
         * A second of room before the gate may open, in frames of [FRAME_SAMPLES] at
         * [SAMPLE_RATE_HZ]. Long enough to span several noise events; a shorter window lets a
         * door closing set the noise floor for the whole session (risk 33).
         */
        const val CALIBRATION_MILLIS = 1_000

        // Int arithmetic throughout: a const val may not contain a call such as toInt().
        const val CALIBRATION_FRAMES = CALIBRATION_MILLIS / (FRAME_SAMPLES * 1_000 / SAMPLE_RATE_HZ)

        /**
         * How long a pause may last inside one utterance. The detector's default is 240 ms, and
         * live "The blue package arrives Friday at seven thirty." arrived as three utterances -
         * "the blue package" / "arrives" / "friday at 7:30" - because ordinary pauses between
         * phrases run longer than that. Costs the same again in wait before each upload.
         */
        const val HANGOVER_MILLIS = 700
        const val HANGOVER_FRAMES = HANGOVER_MILLIS / (FRAME_SAMPLES * 1_000 / SAMPLE_RATE_HZ)

        /**
         * Kept from before the gate opened. At 80 ms the glasses lost "The" from "The blue
         * package": a soft first word sits below the gate, and 300 ms covers one.
         */
        const val PRE_ROLL_FRAMES = 15

        /** Skipped on reopening into a known room, for the pop a link makes as it comes up. */
        const val SETTLE_FRAMES = 5
        const val ROOM_REMEMBERED_MILLIS = 60_000L
        val RETRY_DELAYS_MILLIS = longArrayOf(500, 1_000, 2_000, 4_000)
        const val MAX_SEGMENT_MILLIS = 20_000L

        /** Uploads allowed at once. Bounded because each holds an utterance's audio in memory. */
        const val MAX_UPLOADS_IN_FLIGHT = 3
    }
}

/** PCM-16 little-endian, the layout the backend's /transcribe expects. */
internal fun ShortArray.toLittleEndianBytes(): ByteArray {
    val out = ByteArray(size * 2)
    for (i in indices) {
        val v = this[i].toInt()
        out[i * 2] = v.toByte()
        out[i * 2 + 1] = (v shr 8).toByte()
    }
    return out
}
