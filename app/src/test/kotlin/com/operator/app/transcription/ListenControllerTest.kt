package com.operator.app.transcription

import com.operator.app.audio.MicrophoneSource
import com.operator.app.backend.AskResponse
import com.operator.app.backend.BackendException
import com.operator.app.backend.OperatorBackend
import com.operator.app.backend.TranscribeResponse
import com.operator.core.audio.AudioRoute
import com.operator.core.audio.RouteSelection
import com.operator.core.transcription.RollingTranscript
import com.operator.core.transcription.Speaker
import com.operator.core.wake.Admission
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalCoroutinesApi::class)
class ListenControllerTest {

    private companion object {
        const val FRAME = 320 // 20 ms at 16 kHz
    }

    private fun silence() = ShortArray(FRAME)

    private fun speech(amplitude: Float = 0.4f) =
        ShortArray(FRAME) { i -> (sin(2 * PI * 300 * i / 16000.0) * amplitude * Short.MAX_VALUE).toInt().toShort() }

    /** A microphone whose frames the test pushes by hand. */
    private class FakeMic(override val actualRoute: AudioRoute? = null) : MicrophoneSource {
        val frames = Channel<ShortArray>(Channel.UNLIMITED)
        var listenCalls = 0
        var lastSelection: RouteSelection? = null
        override fun listen(selection: RouteSelection): Flow<ShortArray> {
            listenCalls++
            lastSelection = selection
            return frames.consumeAsFlow()
        }
    }

    private class ExplodingMic(private val error: Exception) : MicrophoneSource {
        override val actualRoute: AudioRoute? = null
        override fun listen(selection: RouteSelection): Flow<ShortArray> = flow { throw error }
    }

    private class FakeBackend(
        private val text: String = "lights down",
        private val failure: Exception? = null,
        override val configured: Boolean = true,
    ) : OperatorBackend {
        val uploads = mutableListOf<ByteArray>()
        var lastSampleRate: Int? = null
        override suspend fun ask(
            prompt: String,
            tier: String?,
            sessionId: String?,
            mode: String?,
            wit: String?,
            transcript: List<String>,
        ): AskResponse = throw UnsupportedOperationException("this fake only transcribes")

        override suspend fun decide(
            trigger: String,
            transcript: List<String>,
            mode: String?,
            wit: String?,
            recentComments: List<String>,
            muted: Boolean,
            sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?
        ) = throw UnsupportedOperationException("this fake does not decide")

        override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse {
            uploads += pcm
            lastSampleRate = sampleRateHz
            failure?.let { throw it }
            return TranscribeResponse(text = text, provider = "fake", audioSeconds = 0.5, latencyMillis = 30, empty = text.isBlank())
        }
    }

    /**
     * Feeds enough silence for the detector to learn the room, then one utterance and a pause.
     *
     * The calibration count is derived from the controller's own constant rather than written out.
     * It was hard-coded at 20, and when calibration lengthened to a second these tests failed with
     * no utterance ever produced - the gate cannot open while the room is still being learned.
     */
    private suspend fun FakeMic.speakOnce(speechFrames: Int = 30) {
        repeat(ListenController.CALIBRATION_FRAMES + 5) { frames.send(ShortArray(FRAME)) }
        repeat(speechFrames) { n -> frames.send(ShortArray(FRAME) { i -> (sin(2 * PI * 300 * i / 16000.0) * (0.15 + 0.1 * (n % 4)) * Short.MAX_VALUE).toInt().toShort() }) }
        // Past the hangover, read from the controller for the same reason as calibration above.
        repeat(ListenController.HANGOVER_FRAMES + 5) { frames.send(ShortArray(FRAME)) }
    }

    @Test
    fun `an utterance is uploaded and its transcript appears`() = runTest {
        val mic = FakeMic()
        val backend = FakeBackend()
        val controller = ListenController(mic, backend, this)

        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()

        assertEquals(1, backend.uploads.size)
        assertEquals(16_000, backend.lastSampleRate)
        val state = controller.state.value
        assertEquals(1, state.transcripts.size)
        assertEquals("lights down", state.transcripts.first().text)
        assertFalse(state.transcripts.first().empty)
        assertEquals(1, state.utterances)
        assertNotNull(state.transcripts.first().roundTripMillis)

        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `silence alone is never uploaded`() = runTest {
        val mic = FakeMic()
        val backend = FakeBackend()
        val controller = ListenController(mic, backend, this)

        controller.start(RouteSelection.Default)
        repeat(200) { mic.frames.send(silence()) }
        advanceUntilIdle()

        assertEquals(0, backend.uploads.size)
        assertEquals(0, controller.state.value.utterances)
        assertTrue(controller.state.value.transcripts.isEmpty())

        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `stopping closes the microphone and discards speech in progress`() = runTest {
        val mic = FakeMic()
        val backend = FakeBackend()
        val controller = ListenController(mic, backend, this)

        controller.start(RouteSelection.Default)
        repeat(20) { mic.frames.send(silence()) }
        repeat(10) { mic.frames.send(speech()) } // still talking
        advanceUntilIdle()
        assertTrue(controller.listening)

        controller.stop()
        advanceUntilIdle()

        assertFalse(controller.listening)
        assertEquals(ListenStatus.IDLE, controller.state.value.status)
        assertEquals(0f, controller.state.value.level, 0.0001f)
        assertEquals("audio cut short by STOP must not be uploaded afterwards", 0, backend.uploads.size)
        mic.frames.close()
    }

    @Test
    fun `an empty transcript is shown as such rather than as an error`() = runTest {
        val mic = FakeMic()
        val backend = FakeBackend(text = "")
        val controller = ListenController(mic, backend, this)

        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()

        val line = controller.state.value.transcripts.single()
        assertTrue(line.empty)
        assertNull(controller.state.value.error)

        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `a backend failure is reported and listening continues`() = runTest {
        val mic = FakeMic()
        val backend = FakeBackend(failure = BackendException("backend unreachable"))
        val controller = ListenController(mic, backend, this)

        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()

        assertEquals("backend unreachable", controller.state.value.error)
        assertTrue(controller.state.value.transcripts.isEmpty())
        assertTrue("a failed upload must not stop the microphone", controller.listening)

        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `starting without a configured backend fails fast and opens no microphone`() = runTest {
        val mic = FakeMic()
        val controller = ListenController(mic, FakeBackend(configured = false), this)

        controller.start(RouteSelection.Default)
        advanceUntilIdle()

        assertEquals(ListenStatus.ERROR, controller.state.value.status)
        assertFalse(controller.listening)
        assertEquals("the microphone must not open with nowhere to send audio", 0, mic.listenCalls)
    }

    @Test
    fun `a microphone failure surfaces as an error rather than a silent stop`() = runTest {
        val controller = ListenController(ExplodingMic(IllegalStateException("mic busy")), FakeBackend(), this)

        controller.start(RouteSelection.Default)
        advanceUntilIdle()

        assertEquals(ListenStatus.ERROR, controller.state.value.status)
        assertEquals("mic busy", controller.state.value.error)
        assertFalse(controller.state.value.listening)
    }

    @Test
    fun `start is ignored while already listening`() = runTest {
        val mic = FakeMic()
        val controller = ListenController(mic, FakeBackend(), this)

        controller.start(RouteSelection.Default)
        advanceUntilIdle()
        controller.start(RouteSelection.Default)
        advanceUntilIdle()

        assertEquals(1, mic.listenCalls)

        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `transcripts are bounded and can be cleared`() = runTest {
        val mic = FakeMic()
        val backend = FakeBackend()
        val controller = ListenController(mic, backend, this, maxTranscripts = 2)

        controller.start(RouteSelection.Default)
        repeat(3) { mic.speakOnce() }
        advanceUntilIdle()

        assertEquals(2, controller.state.value.transcripts.size)
        assertEquals(3, controller.state.value.utterances)

        controller.clearTranscripts()
        assertTrue(controller.state.value.transcripts.isEmpty())
        assertEquals(0, controller.state.value.utterances)

        controller.stop()
        mic.frames.close()
    }

    // --- Milestone 11: the rolling window ---

    @Test
    fun `a transcript joins the rolling window`() = runTest {
        val mic = FakeMic()
        val window = RollingTranscript()
        val controller = ListenController(mic, FakeBackend(text = "meeting moved to Thursday"), this, window)

        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()

        assertEquals(listOf("meeting moved to Thursday"), window.entries().map { it.text })
        assertEquals(
            "the provider gives text, not diarisation, so the speaker is not known",
            Speaker.UNKNOWN,
            window.entries().single().speaker,
        )

        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `a stalled upload does not hold up the rest, and lines still arrive in order`() = runTest {
        // Live, one transcription hung for 15 s and, uploads going one at a time, three
        // utterances queued behind it were dropped. Now they upload alongside it; the window must
        // still read in the order spoken, because the decision stage takes the last line as latest.
        val mic = FakeMic()
        val window = RollingTranscript()
        var calls = 0
        val started = mutableListOf<Long>()
        val backend = object : OperatorBackend {
            override val configured = true
            override suspend fun ask(prompt: String, tier: String?, sessionId: String?, mode: String?, wit: String?, transcript: List<String>): AskResponse =
                throw UnsupportedOperationException()
            override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?) =
                throw UnsupportedOperationException()
            override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse {
                val n = ++calls
                started += testScheduler.currentTime
                if (n == 1) kotlinx.coroutines.delay(12_000)
                return TranscribeResponse(text = "line $n", provider = "fake", audioSeconds = 0.5, latencyMillis = 30, empty = false)
            }
        }
        val controller = ListenController(mic, backend, this, window)

        controller.start(RouteSelection.Default)
        repeat(3) { mic.speakOnce() }
        advanceUntilIdle()

        assertEquals(3, calls)
        assertTrue("the later uploads must not wait for the stalled one: $started", started.all { it < 12_000 })
        assertEquals(listOf("line 1", "line 2", "line 3"), window.entries().map { it.text })

        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `an empty transcript is not a turn in the window`() = runTest {
        val mic = FakeMic()
        val window = RollingTranscript()
        val controller = ListenController(mic, FakeBackend(text = "  "), this, window)

        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()

        assertTrue("silence heard as nothing is not conversation", window.entries().isEmpty())

        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `a failed upload leaves the window untouched`() = runTest {
        val mic = FakeMic()
        val window = RollingTranscript()
        val controller = ListenController(mic, FakeBackend(failure = BackendException("no route to host")), this, window)

        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()

        assertTrue("nothing was heard, so nothing should be remembered", window.entries().isEmpty())

        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `clearing drops the rolling window too, not just the panel`() = runTest {
        val mic = FakeMic()
        val window = RollingTranscript()
        val controller = ListenController(mic, FakeBackend(), this, window)

        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()
        assertEquals(1, window.entries().size)

        controller.clearTranscripts()

        assertTrue("CLEAR must mean cleared, or prompts keep seeing it", window.entries().isEmpty())
        assertTrue(controller.state.value.transcripts.isEmpty())

        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `the uploaded bytes are little-endian pcm of the captured samples`() {
        val samples = shortArrayOf(0, 1, -1, 258, Short.MAX_VALUE, Short.MIN_VALUE)
        val bytes = samples.toLittleEndianBytes()
        assertEquals(samples.size * 2, bytes.size)
        val decoded = ShortArray(samples.size) { i ->
            val lo = bytes[i * 2].toInt() and 0xFF
            val hi = bytes[i * 2 + 1].toInt()
            ((hi shl 8) or lo).toShort()
        }
        assertTrue(samples.contentEquals(decoded))
    }

    @Test
    fun `a click is not speech, however long the pause kept after it`() = runTest {
        // Every buzz of the phone was uploaded: the 700 ms kept after a sound counted as speech.
        val mic = FakeMic()
        val backend = FakeBackend()
        val controller = ListenController(mic, backend, this)
        controller.start(RouteSelection.Default)
        mic.speakOnce(speechFrames = 4)
        advanceUntilIdle()
        assertEquals(0, backend.uploads.size)
        mic.speakOnce(speechFrames = 13) // 260 ms: a short "yes"
        advanceUntilIdle()
        assertEquals(1, backend.uploads.size)
        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `reopening after a reply hears a follow-up at once`() = runTest {
        // Operator closes the microphone to speak. Relearning the room on return made it deaf for
        // a second, exactly when the follow-up comes.
        var mic = FakeMic()
        val source = object : MicrophoneSource {
            override val actualRoute: AudioRoute? = null
            override fun listen(selection: RouteSelection) = mic.listen(selection)
        }
        val backend = FakeBackend()
        val controller = ListenController(source, backend, this)
        controller.start(RouteSelection.Default)
        repeat(ListenController.CALIBRATION_FRAMES + 5) { mic.frames.send(silence()) }
        advanceUntilIdle()
        controller.stop()
        advanceUntilIdle()

        mic = FakeMic()
        controller.start(RouteSelection.Default)
        repeat(ListenController.SETTLE_FRAMES + 2) { mic.frames.send(silence()) }
        repeat(30) { mic.frames.send(speech(0.15f + 0.1f * (it % 4))) }
        repeat(ListenController.HANGOVER_FRAMES + 5) { mic.frames.send(silence()) }
        advanceUntilIdle()
        assertEquals(1, backend.uploads.size)
        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `a microphone that drops for a moment is picked up again`() = runTest {
        val mic = FakeMic()
        var attempts = 0
        val source = object : MicrophoneSource {
            override val actualRoute: AudioRoute? = null
            override fun listen(selection: RouteSelection) =
                if (++attempts <= 2) flow<ShortArray> { throw IllegalStateException("link lost") } else mic.listen(selection)
        }
        val backend = FakeBackend()
        val controller = ListenController(source, backend, this)
        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()
        assertEquals(3, attempts)
        assertEquals(1, backend.uploads.size)
        assertNull("the error clears once it is heard again", controller.state.value.error)
        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `which microphone it is stays known while Operator speaks, and follows a move`() = runTest {
        fun route(kind: com.operator.core.audio.AudioRouteKind) = AudioRoute(1, "x", kind, isSource = true, isSink = false)
        val frames = Channel<ShortArray>(Channel.UNLIMITED)
        var given = route(com.operator.core.audio.AudioRouteKind.BLUETOOTH_SCO)
        var opened = false
        val source = object : MicrophoneSource {
            override val actualRoute: AudioRoute? get() = given.takeIf { opened }
            override fun listen(selection: RouteSelection) = kotlinx.coroutines.flow.flow { for (f in frames) { opened = true; emit(f) } }
        }
        val controller = ListenController(source, FakeBackend(), this)
        suspend fun frame() { frames.send(ShortArray(FRAME)); runCurrent() }
        controller.start(RouteSelection.Default); frame()
        assertEquals(true, controller.state.value.throughHeadset)
        given = route(com.operator.core.audio.AudioRouteKind.BUILTIN_MIC); frame()
        assertEquals("moved under way", false, controller.state.value.throughHeadset)
        controller.pause(); opened = false
        assertEquals("while it speaks", false, controller.state.value.throughHeadset)
        controller.start(RouteSelection.Default); runCurrent()
        assertEquals("and until this one says", false, controller.state.value.throughHeadset)
        controller.pause()
        controller.start(RouteSelection(route(com.operator.core.audio.AudioRouteKind.BLUETOOTH_SCO), null)); runCurrent()
        assertNull("another one was asked for", controller.state.value.throughHeadset)
        controller.stop()
        frames.close()
    }

    @Test
    fun `a microphone another app has taken is not a quiet room`() = runTest {
        val mic = FakeMic()
        val backend = FakeBackend()
        var taken = false
        val controller = ListenController(mic, backend, this, taken = { taken })
        controller.start(RouteSelection.Default)
        mic.speakAndHold(); runCurrent()
        taken = true
        mic.frames.send(ShortArray(FRAME)); runCurrent()
        assertEquals(ListenStatus.TAKEN, controller.state.value.status)
        assertTrue("it has not stopped, and comes back by itself", controller.listening)
        advanceUntilIdle()
        assertEquals("what was said until then is not lost", 1, backend.uploads.size)
        assertEquals("nor does writing it down give the microphone back", ListenStatus.TAKEN, controller.state.value.status)
        assertEquals(ListenStatus.TAKEN.label, controller.state.value.error)
        repeat(100) { mic.frames.send(ShortArray(FRAME)) }; runCurrent()
        assertEquals(ListenStatus.TAKEN, controller.state.value.status)
        taken = false
        mic.frames.send(ShortArray(FRAME)); runCurrent()
        assertTrue("the room is still known", controller.state.value.status in setOf(ListenStatus.LISTENING, ListenStatus.CAPTURING))
        mic.speakOnce(); advanceUntilIdle()
        assertEquals("and what was said afterwards", 2, backend.uploads.size)
        assertNull(controller.state.value.error)
        controller.stop()
        mic.frames.close()
    }

    /** Speaks without the pause afterwards, so the utterance is still open. */
    private suspend fun FakeMic.speakAndHold() {
        repeat(ListenController.CALIBRATION_FRAMES + 5) { frames.send(ShortArray(FRAME)) }
        repeat(30) { n -> frames.send(ShortArray(FRAME) { i -> (sin(2 * PI * 300 * i / 16000.0) * (0.15 + 0.1 * (n % 4)) * Short.MAX_VALUE).toInt().toShort() }) }
    }

    @Test
    fun `a pause delivers the sentence it interrupted, even when listening restarts at once`() = runTest {
        val mic = FakeMic()
        val window = RollingTranscript()
        val controller = ListenController(mic, FakeBackend(), this, window)
        controller.start(RouteSelection.Default)
        mic.speakAndHold()
        runCurrent()

        controller.pause()
        controller.start(RouteSelection.Default)
        advanceUntilIdle()
        assertEquals(listOf("lights down"), window.entries().map { it.text })
        controller.stop()
    }

    @Test
    fun `a stop discards what was interrupted, including from before a pause`() = runTest {
        val mic = FakeMic()
        val window = RollingTranscript()
        val controller = ListenController(mic, FakeBackend(), this, window)
        controller.start(RouteSelection.Default)
        mic.speakAndHold()
        runCurrent()

        controller.pause()
        controller.stop()
        advanceUntilIdle()
        assertTrue(window.entries().isEmpty())
    }

    @Test
    fun `what is not for Operator is never uploaded`() = runTest {
        val mic = FakeMic()
        val backend = FakeBackend()
        val controller = ListenController(mic, backend, this, admits = { _, _, _, _ -> Admission.KEEP })
        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()
        assertTrue(backend.uploads.isEmpty())
        assertEquals(1, controller.state.value.keptOnPhone)
        controller.stop()
    }

    /** In plain numbers, so that changing one of them is a decision and not an accident. */
    @Test
    fun `a clip keeps a moment before the voice, rides out a pause, and ends soon after`() = runTest {
        val mic = FakeMic()
        val backend = FakeBackend()
        val controller = ListenController(mic, backend, backgroundScope)
        suspend fun talk(frames: Int) = repeat(frames) { n -> mic.frames.send(speech(0.15f + 0.1f * (n % 4))); runCurrent() }
        suspend fun quiet(frames: Int) = repeat(frames) { mic.frames.send(silence()); runCurrent() }
        controller.start(RouteSelection.Default)
        quiet(55)
        talk(30); quiet(32); talk(30)
        assertEquals("0.64 s is a pause for breath", 0, backend.uploads.size)
        quiet(38)
        assertEquals("and 0.76 s is the end", 1, backend.uploads.size)
        // 0.3 s before, 1.84 s of it, and 0.7 s after.
        assertTrue("${backend.uploads[0].size / 640}", backend.uploads[0].size / 640 in 138..144)
        controller.stop()
    }

    @Test
    fun `a clip is never longer than twenty seconds`() = runTest {
        val mic = FakeMic()
        val backend = FakeBackend()
        val controller = ListenController(mic, backend, backgroundScope)
        controller.start(RouteSelection.Default)
        repeat(55) { mic.frames.send(silence()) }
        repeat(1_050) { n -> mic.frames.send(if (n % 12 > 8) silence() else speech(0.15f + 0.1f * (n % 4))); runCurrent() }
        assertEquals(1, backend.uploads.size)
        assertTrue("${backend.uploads[0].size / 640}", backend.uploads[0].size / 640 in 990..1_005)
        controller.stop()
    }

    @Test
    fun `what was only overheard is sent as that`() = runTest {
        val seen = mutableListOf<Boolean>()
        for (admission in listOf(Admission.SEND, Admission.OVERHEARD)) {
            val mic = FakeMic()
            val fake = FakeBackend()
            val backend = object : OperatorBackend by fake {
                override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse { seen += overheard; return fake.transcribe(pcm, sampleRateHz, channels, sessionId, overheard) }
            }
            val controller = ListenController(mic, backend, this, admits = { _, _, _, _ -> admission })
            controller.start(RouteSelection.Default); mic.speakOnce(); advanceUntilIdle(); controller.stop()
        }
        assertEquals(listOf(false, true), seen)
    }

    @Test
    fun `what was on its way at a stop is not added afterwards`() = runTest {
        val mic = FakeMic()
        val answer = kotlinx.coroutines.CompletableDeferred<TranscribeResponse>()
        val backend = object : OperatorBackend by FakeBackend() {
            override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse = answer.await()
        }
        val window = RollingTranscript()
        val controller = ListenController(mic, backend, this, window)
        controller.start(RouteSelection.Default); mic.speakOnce(); runCurrent()
        // Speaking in between, which closes the microphone by itself.
        controller.pause(); runCurrent()
        controller.stop()
        answer.complete(TranscribeResponse(text = "late", provider = "fake", audioSeconds = 0.5, latencyMillis = 30, empty = false))
        advanceUntilIdle()
        assertTrue(window.entries().isEmpty())
        assertEquals(3 to 13_000L, ListenController.MAX_UPLOADS_IN_FLIGHT to ListenController.UPLOAD_TIMEOUT_MILLIS)
    }

    @Test
    fun `a failure to be heard is reported`() = runTest {
        val mic = FakeMic()
        val failures = mutableListOf<BackendException>()
        val gone = BackendException("gone", unreachable = true)
        val controller = ListenController(mic, FakeBackend(failure = gone), this, onFailed = { why, _ -> failures += why })
        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()
        assertTrue(failures.single().unreachable)
        controller.stop()
    }

    @Test
    fun `a voice the phone was taught is shown beside the line, and is not what travels`() = runTest {
        val mic = FakeMic()
        val window = RollingTranscript()
        val controller = ListenController(mic, FakeBackend(), this, window, whose = { "You" })
        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()
        val line = window.entries().single()
        assertEquals("You", line.voice)
        assertEquals("You", line.shownAs)
        assertEquals("what travels is who the speaker is, and that is still Someone", "Someone", line.speaker.label)
        assertFalse("a voice is not the name: the line was not said to Operator", line.named)
        assertEquals(0, controller.state.value.nameHeard)
        assertEquals("You", controller.state.value.transcripts.single().voice)
        assertEquals(1, controller.state.value.voicesKnown)
        controller.stop()
    }

    @Test
    fun `a voice model that never answers, or dies, costs the label and nothing else`() = runTest {
        val hang = java.util.concurrent.CountDownLatch(1)
        val stuck = java.util.concurrent.Executors.newSingleThreadExecutor()
        try {
            val cases = listOf<Pair<kotlin.coroutines.CoroutineContext, (com.operator.core.audio.PcmClip) -> String?>>(
                stuck.asCoroutineDispatcher() to { hang.await(); "You" },
                kotlin.coroutines.EmptyCoroutineContext to { throw OutOfMemoryError("thirty megabytes") },
            )
            for ((where, whose) in cases) {
                val mic = FakeMic()
                val window = RollingTranscript()
                val controller = ListenController(mic, FakeBackend(), this, window, whose = whose, voiceOn = where)
                controller.start(RouteSelection.Default)
                repeat(3) { mic.speakOnce(); advanceUntilIdle() }
                assertEquals("every line is written down", 3, window.entries().size)
                assertTrue(window.entries().all { it.voice == null && !it.named })
                assertTrue("and it is still listening", controller.listening)
                assertEquals(ListenStatus.LISTENING, controller.state.value.status)
                controller.stop()
            }
        } finally {
            hang.countDown()
            stuck.shutdownNow()
        }
    }

    @Test
    fun `a voice nobody was taught, or one that cannot be told, is Someone`() = runTest {
        for (whose in listOf<(com.operator.core.audio.PcmClip) -> String?>({ null }, { error("no model") })) {
            val mic = FakeMic()
            val window = RollingTranscript()
            val controller = ListenController(mic, FakeBackend(), this, window, whose = whose)
            controller.start(RouteSelection.Default)
            mic.speakOnce()
            advanceUntilIdle()
            assertEquals("Someone", window.entries().single().shownAs)
            assertEquals(0, controller.state.value.voicesKnown)
            controller.stop()
        }
    }

    @Test
    fun `what stays on the phone is never asked whose voice it is`() = runTest {
        val mic = FakeMic()
        var asked = 0
        val controller = ListenController(mic, FakeBackend(), this, admits = { _, _, _, _ -> Admission.KEEP }, whose = { asked++; "You" })
        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()
        assertEquals(0, asked)
        controller.stop()
    }

    @Test
    fun `the name heard by the phone travels with the words`() = runTest {
        val mic = FakeMic()
        val window = RollingTranscript()
        val controller = ListenController(mic, FakeBackend(), this, window, admits = { _, _, _, _ -> Admission.SEND_NAMED })
        controller.start(RouteSelection.Default)
        mic.speakOnce()
        advanceUntilIdle()
        assertTrue(window.entries().single().named)
        assertEquals(1, controller.state.value.nameHeard)
        controller.stop()
    }

    @Test
    fun `a headset out of reach for a long time is still picked up, wherever it is by then`() = runTest {
        val mic = FakeMic()
        val renumbered = RouteSelection.Default.copy()
        var attempts = 0
        val source = object : MicrophoneSource {
            override val actualRoute: AudioRoute? = null
            override fun listen(selection: RouteSelection): Flow<ShortArray> = when (++attempts) {
                1 -> flow { emit(ShortArray(FRAME)); throw IllegalStateException("link lost") }
                in 2..9 -> flow { throw IllegalStateException("still gone") }
                else -> { mic.lastSelection = selection; mic.listen(selection) }
            }
        }
        val controller = ListenController(source, FakeBackend(), this, reselect = { renumbered })
        controller.start(RouteSelection.Default)
        advanceTimeBy(20_000)
        assertEquals(ListenStatus.RECONNECTING, controller.state.value.status)
        advanceTimeBy(120_000)
        runCurrent()
        assertEquals(10, attempts)
        assertTrue(controller.listening)
        assertTrue(mic.lastSelection === renumbered)
        controller.stop()
        mic.frames.close()
    }

    @Test
    fun `a line that never comes back is counted and does not hold up the next`() = runTest {
        val mic = FakeMic()
        val answers = ArrayDeque(listOf(kotlinx.coroutines.CompletableDeferred<TranscribeResponse>(), null))
        val fake = FakeBackend(text = "second")
        val backend = object : OperatorBackend by fake {
            override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse =
                answers.removeFirst()?.await() ?: fake.transcribe(pcm, sampleRateHz, channels, sessionId)
        }
        val window = RollingTranscript()
        val controller = ListenController(mic, backend, this, window)
        controller.start(RouteSelection.Default)
        mic.speakOnce()
        mic.speakOnce()
        advanceTimeBy(ListenController.UPLOAD_TIMEOUT_MILLIS - 1)
        assertTrue(window.entries().isEmpty())
        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf("second"), window.entries().map { it.text })
        assertEquals(1, controller.state.value.failed)
        controller.stop()
        advanceUntilIdle()
        assertEquals("a stop is not a slow network", 0, controller.state.value.dropped)
    }

    /** Hears the name after [after] frames, and counts what is left open. */
    private class FakeFollower(private val after: Int, private val open: java.util.concurrent.atomic.AtomicInteger) : com.operator.core.wake.NameFollower {
        private var frames = 0
        init { open.incrementAndGet() }
        override fun hears(samples: ShortArray) = ++frames >= after
        override fun release() { open.decrementAndGet() }
    }

    @Test
    fun `the name alone is answered before the sentence has even ended`() = runTest {
        val mic = FakeMic()
        val open = java.util.concurrent.atomic.AtomicInteger()
        var named = 0
        var alone = 0
        val flags = mutableListOf<Boolean>()
        val controller = ListenController(
            mic, FakeBackend(), backgroundScope, clock = { 0L },
            admits = { _, _, _, known -> flags += known; Admission.SEND },
            follows = { FakeFollower(after = ListenController.PRE_ROLL_FRAMES + 22, open) }, onName = { named++ }, onNameAlone = { alone++ },
        )
        controller.start(RouteSelection())
        repeat(ListenController.CALIBRATION_FRAMES) { mic.frames.send(silence()) }
        repeat(25) { mic.frames.send(speech(0.1f + 0.3f * (it % 5) / 5)); runCurrent() }
        assertEquals(1, named)
        assertEquals(0, alone)
        repeat(ListenController.PAUSE_FRAMES + 1) { mic.frames.send(silence()); runCurrent() }
        assertEquals("a quarter of a second after the name", 1, alone)
        assertEquals("nothing is sent yet", 0, flags.size)
        repeat(ListenController.HANGOVER_FRAMES + 5) { mic.frames.send(silence()); runCurrent() }
        assertEquals(listOf(true), flags)
        controller.stop()
        runCurrent()
        assertEquals("every listener is let go", 0, open.get())
    }

    @Test
    fun `a question in the same breath as the name is not chimed over`() = runTest {
        val mic = FakeMic()
        var alone = 0
        val controller = ListenController(
            mic, FakeBackend(), backgroundScope, clock = { 0L },
            follows = { FakeFollower(after = 20, java.util.concurrent.atomic.AtomicInteger()) }, onNameAlone = { alone++ },
        )
        controller.start(RouteSelection())
        repeat(ListenController.CALIBRATION_FRAMES) { mic.frames.send(silence()) }
        repeat(60) { mic.frames.send(speech(0.1f + 0.3f * (it % 5) / 5)); runCurrent() }
        repeat(ListenController.HANGOVER_FRAMES + 5) { mic.frames.send(silence()); runCurrent() }
        assertEquals(0, alone)
        controller.stop()
    }
}
