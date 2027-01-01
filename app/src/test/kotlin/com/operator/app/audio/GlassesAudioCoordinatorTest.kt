package com.operator.app.audio

import com.operator.app.backend.SpeakingSession
import com.operator.app.backend.SpeechPhase
import com.operator.app.backend.SpeechState
import com.operator.app.transcription.ListeningSession
import com.operator.core.audio.RouteSelection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GlassesAudioCoordinatorTest {
    private class FakeListening : ListeningSession {
        override var listening = false
        var starts = 0
        var stops = 0
        var pauses = 0
        override fun start(selection: RouteSelection) { listening = true; starts++ }
        override fun pause() { listening = false; pauses++ }
        override fun stop() { listening = false; stops++ }
    }

    private class FakeSpeaking : SpeakingSession {
        private val mutableState = MutableStateFlow(SpeechState())
        override val state: StateFlow<SpeechState> = mutableState
        override fun speak(text: String): Boolean {
            if (text.isBlank()) return false
            mutableState.value = SpeechState(phase = SpeechPhase.PLAYING, text = text)
            return true
        }
        override fun cancel() { mutableState.value = SpeechState(cancelled = true) }
        fun complete() { mutableState.value = SpeechState() }
    }

    @Test
    fun `speaking pauses an active microphone and resumes after playback`() = runTest {
        val listening = FakeListening()
        val speaking = FakeSpeaking()
        val coordinator = GlassesAudioCoordinator(listening, speaking, this, { RouteSelection.Default }, { true })

        assertTrue(coordinator.startListening())
        assertTrue(coordinator.speak("Good evening."))
        assertFalse(listening.listening)
        runCurrent()
        assertFalse(listening.listening)

        speaking.complete()
        advanceUntilIdle()
        assertTrue(listening.listening)
        assertEquals(2, listening.starts)
    }

    @Test
    fun `a moment without the glasses keeps what was heard, and a mute does not`() = runTest {
        val listening = FakeListening()
        val coordinator = GlassesAudioCoordinator(listening, FakeSpeaking(), this, { RouteSelection.Default }, { true })
        coordinator.startListening()
        coordinator.hold()
        assertFalse(listening.listening)
        assertEquals(1 to 0, listening.pauses to listening.stops)
        coordinator.unmute()
        assertTrue(listening.listening)
        coordinator.speak("In Salina: sunny.")
        coordinator.hold()
        assertTrue(coordinator.willSayAgain)
        assertTrue("said from the beginning", coordinator.sayAgain())
        assertFalse("and once", coordinator.sayAgain())
        coordinator.hold()
        assertFalse("nor after a second dropout", coordinator.willSayAgain)
        coordinator.mute()
        assertEquals(1, listening.stops)
        assertFalse("not after a mute", coordinator.sayAgain())
    }

    @Test
    fun `mute revokes pending microphone resume`() = runTest {
        val listening = FakeListening()
        val speaking = FakeSpeaking()
        var allowed = true
        val coordinator = GlassesAudioCoordinator(listening, speaking, this, { RouteSelection.Default }, { allowed })

        coordinator.startListening()
        coordinator.speak("Stop now.")
        allowed = false
        coordinator.mute()
        advanceUntilIdle()

        assertFalse(listening.listening)
        assertTrue(speaking.state.value.cancelled)
    }

    @Test
    fun `starting while Operator speaks waits its turn and keeps the session`() = runTest {
        val listening = FakeListening()
        val speaking = FakeSpeaking()
        val coordinator = GlassesAudioCoordinator(listening, speaking, this, { RouteSelection.Default }, { true })
        coordinator.speak("One moment.")

        assertTrue(coordinator.startListening())
        assertTrue(coordinator.session.value)
        assertFalse(listening.listening)
        speaking.complete()
        advanceUntilIdle()
        assertTrue(listening.listening)
    }

    @Test
    fun `speaking keeps what was heard, muting discards it, and unmuting resumes`() = runTest {
        val listening = FakeListening()
        val speaking = FakeSpeaking()
        var allowed = true
        val coordinator = GlassesAudioCoordinator(listening, speaking, this, { RouteSelection.Default }, { allowed })
        coordinator.startListening()
        coordinator.speak("Answer.")
        assertEquals("a question asked over the answer still arrives", 0, listening.stops)
        speaking.complete()
        advanceUntilIdle()

        allowed = false
        coordinator.mute()
        assertEquals(1, listening.stops)
        assertTrue("muting is not ending the session", coordinator.session.value)
        allowed = true
        coordinator.unmute()
        assertTrue(listening.listening)
    }

    @Test
    fun `nothing reopens the microphone once the user stopped`() = runTest {
        val listening = FakeListening()
        val speaking = FakeSpeaking()
        val coordinator = GlassesAudioCoordinator(listening, speaking, this, { RouteSelection.Default }, { true })
        coordinator.startListening()
        coordinator.speak("Answer.")
        coordinator.stopListening()
        speaking.complete()
        advanceUntilIdle()
        coordinator.reopen()
        coordinator.unmute()
        assertFalse(listening.listening)
    }

    @Test
    fun `ending the session ends the voice and whatever else was going on, once`() = runTest {
        val speaking = FakeSpeaking()
        var ended = 0
        val coordinator = GlassesAudioCoordinator(FakeListening(), speaking, this, { RouteSelection.Default }, { true }, onEnded = { ended++ })
        coordinator.startListening()
        coordinator.speak("Today: Dentist at 2:30 PM.")
        coordinator.stopListening()
        assertTrue(speaking.state.value.cancelled)
        coordinator.stopListening()
        assertEquals(1, ended)
        // With no session, what is being said was started somewhere else.
        coordinator.speak("A test of the voice.")
        coordinator.stopListening()
        assertTrue(speaking.state.value.busy)
        speaking.complete()
        advanceUntilIdle()
    }
}
