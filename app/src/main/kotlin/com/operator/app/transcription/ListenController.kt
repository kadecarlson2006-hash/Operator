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
import com.operator.core.wake.Admission
import com.operator.core.wake.NameChime
import com.operator.core.wake.NameFollower
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.SupervisorJob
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
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

enum class ListenStatus(val label: String) {
    IDLE("Idle"),
    CALIBRATING("Learning the room"),
    LISTENING("Listening"),
    CAPTURING("Capturing speech"),
    TRANSCRIBING("Transcribing"),
    RECONNECTING("Reconnecting to the microphone"),
    TAKEN("Another app is using the microphone"),
    ERROR("Error");

    /** Nothing said now would be heard. */
    val deaf: Boolean get() = this == RECONNECTING || this == TAKEN || this == ERROR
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
    /** Whose voice the phone took it for, if one it was taught. */
    val voice: String? = null,
)

data class ListenState(
    val status: ListenStatus = ListenStatus.IDLE,
    val listening: Boolean = false,
    /** Most recent frame level (0..1), for the meter. */
    val level: Float = 0f,
    val transcripts: List<TranscriptLine> = emptyList(),
    val utterances: Int = 0,
    val dropped: Int = 0,
    /** Sounds this session judged to be the room, not a voice. */
    val discardedAsNoise: Int = 0,
    /** Sent, but never came back as words. */
    val failed: Int = 0,
    /** Times the phone itself heard the name. */
    val nameHeard: Int = 0,
    /** Things said that were not for Operator, and so were never sent. */
    val keptOnPhone: Int = 0,
    /** Lines written down whose voice was one the phone had been taught. */
    val voicesKnown: Int = 0,
    val route: String? = null,
    /** Whether the microphone in use is a headset's, once Android says. */
    val throughHeadset: Boolean? = null,
    val error: String? = null,
)

interface ListeningSession {
    val listening: Boolean
    fun start(selection: RouteSelection)

    /** Closes the microphone but delivers everything already heard. */
    fun pause()

    /** Closes the microphone and discards what has not been delivered. */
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
    /** True while the phone is making a sound of its own that the microphone should not take in. */
    private val ignoring: () -> Boolean = { false },
    /** Whether an utterance may leave the phone: the clip, and when it was spoken from and to. */
    private val admits: (PcmClip, Long, Long, Boolean) -> Admission = { _, _, _, _ -> Admission.SEND },
    /** Listens for the name in each utterance as it is said, off the microphone's thread. */
    private val follows: (Int) -> NameFollower? = { null },
    /** The name has just been said. Called once for an utterance, while it may still be going on. */
    private val onName: () -> Unit = {},
    /** The same, and then they stopped, which asks for an answer. */
    private val onNameAlone: () -> Unit = {},
    private val admitOn: CoroutineContext = EmptyCoroutineContext,
    /** Something said was sent and never came back as words. */
    private val onFailed: (BackendException, Admission) -> Unit = { _, _ -> },
    /** Whether a sound about to be discarded as noise is wanted after all: the clip, and the time now. */
    private val spares: (PcmClip, Long) -> Boolean = { _, _ -> false },
    /** Where to listen now, asked again after a failure: Android renumbers a headset that reconnects. */
    private val reselect: (RouteSelection) -> RouteSelection = { it },
    /** Another app has the microphone, and what arrives is not the room being quiet. */
    private val taken: () -> Boolean = { false },
    /** Whose voice a clip is, if it is one this phone was taught. Worked out on the phone; only asked of what is sent. */
    private val whose: (PcmClip) -> String? = { null },
    /** Where [whose] runs. Its own place: a model that is slow, or never comes back, must hold up nothing else. */
    private val voiceOn: CoroutineContext = EmptyCoroutineContext,
) : ListeningSession {
    /** One clip at a time is asked whose it is. While one is being worked out, the next is nobody's. */
    private val tellingVoice = java.util.concurrent.atomic.AtomicBoolean(false)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun known(voice: Deferred<String?>): String? = if (voice.isCompleted && !voice.isCancelled) voice.getCompleted() else null

    /**
     * Whose voice, for the screen. Not a child of the uploads: it can fail, or never end, and the
     * line is written down all the same.
     */
    private fun voiceOf(clip: PcmClip): Deferred<String?> {
        // Not CompletableDeferred(null): that is one with no parent, and never done.
        if (!tellingVoice.compareAndSet(false, true)) return CompletableDeferred<String?>().apply { complete(null) }
        return scope.async(voiceOn + SupervisorJob()) {
            try {
                whose(clip)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // An Error too: out of memory loading the model must not end the listening.
                Log.w(TAG, "Could not tell the voice: ${e::class.simpleName}")
                null
            } finally {
                tellingVoice.set(false)
            }
        }
    }

    private val _state = MutableStateFlow(ListenState())
    val state: StateFlow<ListenState> = _state.asStateFlow()

    private var listenJob: Job? = null
    private val uploadJobs: MutableSet<Job> = java.util.concurrent.CopyOnWriteArraySet()

    /** Utterances lost because the network could not keep up. Shown, because silence hid it. */
    private fun countDropped() = _state.update { it.copy(dropped = it.dropped + 1) }

    /**
     * Utterances waiting to be transcribed. Bounded, and the oldest is dropped under pressure:
     * a backlog of stale speech is worth less than staying responsive, and an unbounded queue
     * would hold raw audio in memory indefinitely.
     */
    private var queue: Channel<Utterance>? = null

    /** What the room sounded like when the microphone last closed, and through which one. */
    private class LearnedRoom(val selection: RouteSelection, val noiseFloor: Float, val atMillis: Long)
    private var room: LearnedRoom? = null

    /** Operator closes the microphone to speak. What Android gave it last time still holds then, unless it is asked for another. */
    private var lastSelection: RouteSelection? = null

    private class Utterance(val clip: PcmClip, val endedAtMillis: Long, val named: Boolean = false) {
        /** When the first word was spoken: the clip runs up to the moment the segment closed. */
        val startedAtMillis: Long get() = endedAtMillis - clip.samples.size * 1_000L / clip.sampleRateHz
    }

    private class Sent(val utterance: Utterance, val admission: Admission, val result: Deferred<Result<TranscribeResponse>>, val voice: Deferred<String?>)

    override val listening: Boolean get() = listenJob?.isActive == true

    override fun start(selection: RouteSelection) {
        if (listening) return
        if (!backend.configured) {
            _state.update { it.copy(status = ListenStatus.ERROR, error = "No backend URL configured. Set OPERATOR_BACKEND_URL in local.properties.") }
            return
        }
        val session = Capture()
        capture = session
        val channel = Channel<Utterance>(capacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST) {
            // Thrown away by a STOP is not lost to a slow network.
            if (!session.discarded) countDropped()
        }
        queue = channel
        _state.update { it.copy(status = ListenStatus.CALIBRATING, listening = true, throughHeadset = it.throughHeadset.takeIf { selection == lastSelection }, error = null) }
        lastSelection = selection

        // What was heard before a pause is delivered before what comes after it.
        val earlier = uploadJobs.toList()
        val uploads = scope.launch {
            // Several uploads at once, delivered in the order spoken. One at a time, a single
            // stalled transcription held up everything behind it: live, a minute of talking lost
            // three utterances off the end of this queue while one request hung for 15 s. In
            // order, because the rolling window appends as lines arrive and the decision stage
            // reads the last line as the latest thing said.
            val permits = Semaphore(MAX_UPLOADS_IN_FLIGHT)
            val inOrder = Channel<Sent>(capacity = MAX_UPLOADS_IN_FLIGHT)
            launch {
                earlier.joinAll()
                for (sent in inOrder) {
                    val result = sent.result.await()
                    // Whose voice is for the screen only, so the words do not wait long for it.
                    val voice = if (sent.voice.isCompleted) known(sent.voice) else withTimeoutOrNull(VOICE_WAIT_MILLIS) { sent.voice.join(); known(sent.voice) }
                    deliver(sent.utterance, sent.admission, result, voice)
                }
            }
            for (utterance in channel) {
                // One at a time and before anything is queued: whether this one may go can depend
                // on the name having been in the one before it.
                val admitted = withContext(admitOn) { admits(utterance.clip, utterance.startedAtMillis, utterance.endedAtMillis, utterance.named) }
                if (!admitted.sent) {
                    _state.update { it.copy(keptOnPhone = it.keptOnPhone + 1) }
                    continue
                }
                if (admitted == Admission.SEND_NAMED) _state.update { it.copy(nameHeard = it.nameHeard + 1) }
                permits.acquire()
                // Alongside the upload. The line waits for it a moment at most, see [deliver]'s caller.
                val voice = voiceOf(utterance.clip)
                inOrder.send(Sent(utterance, admitted, async { try { upload(utterance, admitted) } finally { permits.release() } }, voice))
            }
            inOrder.close()
        }
        uploadJobs += uploads
        uploads.invokeOnCompletion { uploadJobs -= uploads }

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
            var following: Following? = null
            val segmenter = SpeechSegmenter(
                sampleRateHz = SAMPLE_RATE_HZ,
                frameSamples = FRAME_SAMPLES,
                detector = detector,
                preRollFrames = PRE_ROLL_FRAMES,
                minSpeechMillis = MIN_SPEECH_MILLIS,
                maxSegmentMillis = MAX_SEGMENT_MILLIS,
                spares = { following?.heard == true || spares(it, clock()) },
            )
            val toFollow = Channel<Pair<Following, ShortArray>>(FOLLOW_FRAMES)
            launch(admitOn) { follow(toFollow) }
            try {
                listenWithRetry(selection) { frame ->
                    if (taken()) {
                        if (_state.value.status != ListenStatus.TAKEN) {
                            // What was said until then is still wanted, and the room has not changed.
                            segmenter.flush()?.let { clip -> channel.trySend(Utterance(clip, clock(), following?.heard == true)) }
                            following = null
                            _state.update { it.copy(status = ListenStatus.TAKEN, level = 0f, error = ListenStatus.TAKEN.label) }
                        }
                        return@listenWithRetry
                    }
                    if (ignoring()) return@listenWithRetry
                    val segment = segmenter.accept(frame)
                    if (segmenter.capturing) {
                        val current = following
                        val now = current ?: Following().also { following = it }
                        // Falling behind costs the early chime and nothing else: the finished clip is checked too.
                        for (f in if (current == null) segmenter.captured else listOf(frame)) toFollow.trySend(now to f)
                        if (now.heard && !now.told) { now.told = true; onName() }
                        if (now.chime.due(now.heard, detector.lastFrameLoud)) onNameAlone()
                    }
                    val named = following?.heard == true
                    if (!segmenter.capturing) following = null
                    _state.update {
                        it.copy(
                            level = segmenter.level,
                            discardedAsNoise = segmenter.discardedAsNoise,
                            error = if (it.status == ListenStatus.RECONNECTING || it.status == ListenStatus.TAKEN) null else it.error,
                            route = microphone.actualRoute?.summary ?: it.route,
                            throughHeadset = microphone.actualRoute?.usesCommunicationLink ?: it.throughHeadset,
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
                        channel.trySend(Utterance(segment, clock(), named))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Listening stopped: ${e::class.simpleName}")
                _state.update { it.copy(status = ListenStatus.ERROR, listening = false, error = e.message ?: e::class.simpleName) }
            } finally {
                toFollow.close()
                if (!detector.calibrating) room = LearnedRoom(selection, detector.noiseFloor, clock())
                // On a pause, whoever was mid-sentence is still heard. On a stop they are not: the
                // uploads are already cancelled, because the user asked for exactly that.
                if (session.keepTail) segmenter.flush()?.let { channel.trySend(Utterance(it, clock(), following?.heard == true)) }
                following = null
                segmenter.reset()
                channel.close()
            }
        }
    }

    /** One utterance being listened to for the name as it is said. */
    private class Following {
        @Volatile var heard = false
        var told = false
        val chime = NameChime(pauseFrames = PAUSE_FRAMES, wordFrames = WORD_FRAMES, leadFrames = LEAD_FRAMES)
    }

    private suspend fun follow(frames: Channel<Pair<Following, ShortArray>>) {
        var on: Following? = null
        var follower: NameFollower? = null
        try {
            for ((utterance, frame) in frames) {
                if (utterance !== on) {
                    follower?.release()
                    follower = null
                    on = utterance
                    follower = follows(SAMPLE_RATE_HZ)
                }
                if (!utterance.heard && follower?.hears(frame) == true) utterance.heard = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The finished clip is still checked for the name.
            Log.w(TAG, "Cannot follow speech for the name: ${e::class.simpleName}")
        } finally {
            follower?.release()
        }
    }

    /**
     * Keeps the microphone open through a brief failure. A Bluetooth link drops for a second when
     * the glasses are taken off or a call ends, and that used to end listening for good while the
     * notification went on saying Operator was listening.
     */
    private suspend fun listenWithRetry(selection: RouteSelection, onFrame: suspend (ShortArray) -> Unit) {
        var failures = 0
        var worked = false
        var current = selection
        while (true) {
            try {
                microphone.listen(current).collect { frame ->
                    failures = 0
                    worked = true
                    onFrame(frame)
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // One that never opened is a real fault to report. One that did is a headset out of
                // reach, and the session is still wanted when it comes back.
                if (failures == RETRY_DELAYS_MILLIS.size && !worked) throw e
                Log.w(TAG, "Microphone lost, trying again", e)
                _state.update { it.copy(status = ListenStatus.RECONNECTING, throughHeadset = null, error = e.message ?: e::class.simpleName) }
                delay(RETRY_DELAYS_MILLIS.getOrElse(failures++) { RETRY_SLOWLY_MILLIS })
                current = reselect(current)
            }
        }
    }

    /** One opening of the microphone. Its own object because the next can begin before this one has wound up. */
    private class Capture {
        var keepTail = false

        @Volatile
        var discarded = false
    }
    private var capture: Capture? = null

    override fun pause() {
        capture?.keepTail = true
        closeMicrophone()
    }

    private fun closeMicrophone() {
        listenJob?.cancel()
        listenJob = null
        queue = null
        _state.update {
            it.copy(
                status = if (it.status == ListenStatus.ERROR) it.status else ListenStatus.IDLE,
                listening = false,
                level = 0f,
            )
        }
    }

    /** Stops immediately. In-flight audio is discarded rather than uploaded after the fact. */
    override fun stop() {
        capture?.keepTail = false
        capture?.discarded = true
        // Every one, including those still delivering from before a pause: nothing said before a
        // mute may arrive after it.
        uploadJobs.toList().forEach { it.cancel() }
        queue?.cancel()
        closeMicrophone()
        _state.update { it.copy(throughHeadset = null) }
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

    /** Writing something down says nothing about who has the microphone now. */
    private fun ListenState.afterUpload() = if (status == ListenStatus.TAKEN) status else if (listening) ListenStatus.LISTENING else ListenStatus.IDLE

    /** The network half: may run alongside other uploads. Only a backend failure is caught. */
    private suspend fun upload(utterance: Utterance, admission: Admission): Result<TranscribeResponse> {
        _state.update { if (it.status == ListenStatus.TAKEN) it else it.copy(status = ListenStatus.TRANSCRIBING) }
        return try {
            // Capped because lines are delivered in order: past this, everything said since is being
            // held up by one request that is not coming back.
            withTimeoutOrNull(UPLOAD_TIMEOUT_MILLIS) {
                backend.transcribe(
                    pcm = utterance.clip.samples.toLittleEndianBytes(),
                    sampleRateHz = utterance.clip.sampleRateHz,
                    channels = utterance.clip.channels,
                    sessionId = sessionId,
                    overheard = admission == Admission.OVERHEARD,
                )
            }?.let { Result.success(it) } ?: Result.failure(BackendException("That took too long to write down."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Anything at all: one bad reply must not end the uploads while the microphone stays open.
            Result.failure(if (e is BackendException) e else BackendException("Transcription failed."))
        }
    }

    /** The delivery half: strictly one at a time, in the order the utterances were spoken. */
    private fun deliver(utterance: Utterance, admission: Admission, result: Result<TranscribeResponse>, voice: String? = null) {
        try {
            val response = result.getOrThrow()
            val line = TranscriptLine(
                text = response.text,
                empty = response.empty || response.text.isBlank(),
                audioSeconds = response.audioSeconds,
                latencyMillis = response.latencyMillis,
                roundTripMillis = clock() - utterance.endedAtMillis,
                voice = voice,
            )
            // Joins the rolling window (Milestone 11). Speaker is UNKNOWN: the provider returns
            // text, not diarisation. Empty results are not turns and are not added.
            if (!line.empty) transcript.add(response.text, Speaker.UNKNOWN, utterance.endedAtMillis, utterance.startedAtMillis, admission == Admission.SEND_NAMED, voice)
            _state.update {
                it.copy(
                    voicesKnown = it.voicesKnown + if (voice != null && !line.empty) 1 else 0,
                    transcripts = (it.transcripts + line).takeLast(maxTranscripts),
                    status = it.afterUpload(),
                    error = it.error.takeIf { _ -> it.status == ListenStatus.TAKEN },
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackendException) {
            // Deliberately no transcript text in the log: transcript logging is off by default.
            Log.w(TAG, "Transcription failed")
            onFailed(e, admission)
            // Keeping what is left of the money for questions is not a fault to show all day.
            val saving = e.spent && (admission == Admission.OVERHEARD || admission == Admission.NAME_CHECK)
            _state.update {
                it.copy(
                    failed = it.failed + if (saving) 0 else 1,
                    status = it.afterUpload(),
                    error = if (saving) it.error else e.message,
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
        const val RETRY_SLOWLY_MILLIS = 15_000L
        const val MAX_SEGMENT_MILLIS = 20_000L

        /** Quiet after the name that means it was all they said: 240 ms, where a pause between words is shorter. */
        const val PAUSE_FRAMES = 12
        /** Sound after the name is known that means they went on: 100 ms. */
        /** "Um, hey, Operator" takes less than this. */
        const val LEAD_FRAMES = 65
        const val WORD_FRAMES = 5
        /** Five seconds of speech waiting to be listened to for the name. */
        const val FOLLOW_FRAMES = 256

        /** Uploads allowed at once. Bounded because each holds an utterance's audio in memory. */
        const val MAX_UPLOADS_IN_FLIGHT = 3

        /** How long a line that has been written down waits to learn whose voice it was. */
        const val VOICE_WAIT_MILLIS = 250L

        /** Room for the backend's own two attempts of 6 s. */
        const val UPLOAD_TIMEOUT_MILLIS = 13_000L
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
