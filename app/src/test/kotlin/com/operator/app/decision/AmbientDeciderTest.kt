package com.operator.app.decision

import kotlinx.coroutines.test.runCurrent
import com.operator.core.conversation.Turn
import com.operator.core.transcription.RollingTranscript
import com.operator.core.transcription.Speaker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AmbientDeciderTest {

    private class Recorder {
        var calls = 0
        var lastTrigger: String? = null
        fun decide(trigger: String): Boolean { calls++; lastTrigger = trigger; return true }
    }

    private fun decider(
        transcript: RollingTranscript,
        scope: kotlinx.coroutines.CoroutineScope,
        recorder: Recorder,
        audioAllowed: () -> Boolean = { true },
        settleMillis: Long = 2_500,
    ) = AmbientDecider(transcript, scope, { trigger -> recorder.decide(trigger) }, audioAllowed, settleMillis)

    @Test
    fun `being named makes it a direct address`() = runTest {
        // The failure that prompted this: "Operator, what are the colours in the rainbow" was
        // judged as AMBIENT, faced the strict uninvited floors, and produced silence (ADR-051).
        val t = RollingTranscript()
        val r = Recorder()
        val d = decider(t, this, r)
        d.setEnabled(true)

        t.add("Operator, what are all the colors in the rainbow")
        advanceUntilIdle()

        assertEquals("DIRECT_ADDRESS", r.lastTrigger)

        // The watcher runs until switched off, and runTest waits for every child of the test
        // scope. Leaving it on hangs the test for the full 60s timeout rather than failing.
        d.setEnabled(false)
    }

    @Test
    fun `an ordinary remark stays ambient`() = runTest {
        val t = RollingTranscript()
        val r = Recorder()
        val d = decider(t, this, r)
        d.setEnabled(true)

        t.add("the deadline moved to Thursday")
        advanceUntilIdle()

        assertEquals("AMBIENT", r.lastTrigger)

        d.setEnabled(false)
    }

    @Test
    fun `it does nothing until switched on`() = runTest {
        val t = RollingTranscript()
        val r = Recorder()
        val d = decider(t, this, r)

        t.add("someone is talking")
        advanceUntilIdle()

        assertFalse("off by default: the thresholds are estimates", d.enabled)
        assertEquals(0, r.calls)
    }

    @Test
    fun `once on, it decides after the room goes quiet`() = runTest {
        val t = RollingTranscript()
        val r = Recorder()
        val d = decider(t, this, r)
        d.setEnabled(true)

        t.add("are we still on for Thursday")
        advanceTimeBy(1_000)
        assertEquals("still mid-conversation", 0, r.calls)

        advanceTimeBy(2_000)
        advanceUntilIdle()
        assertEquals(1, r.calls)
        assertEquals(1, d.state.value.considered)

        d.setEnabled(false)
    }

    @Test
    fun `someone still talking restarts the wait rather than interrupting them`() = runTest {
        val t = RollingTranscript()
        val r = Recorder()
        val d = decider(t, this, r)
        d.setEnabled(true)

        repeat(4) {
            t.add("line $it")
            advanceTimeBy(1_000)   // each new line lands before the lull elapses
            assertEquals("a thought in progress is not a gap to fill", 0, r.calls)
        }

        advanceUntilIdle()
        assertEquals("one decision for the whole exchange, not one per line", 1, r.calls)

        d.setEnabled(false)
    }

    @Test
    fun `Operator's own last word is not something to react to`() = runTest {
        val t = RollingTranscript()
        val r = Recorder()
        val d = decider(t, this, r)
        d.setEnabled(true)

        t.add("The deadline moved to Thursday.", Speaker.OPERATOR)
        advanceUntilIdle()

        assertEquals("replying to itself is how a loop starts", 0, r.calls)

        d.setEnabled(false)
    }

    @Test
    fun `it does not decide when audio is not allowed`() = runTest {
        val t = RollingTranscript()
        val r = Recorder()
        val d = decider(t, this, r, audioAllowed = { false })
        d.setEnabled(true)

        t.add("someone is talking")
        advanceUntilIdle()

        assertEquals(0, r.calls)

        d.setEnabled(false)
    }

    @Test
    fun `switching off stops it mid-wait`() = runTest {
        val t = RollingTranscript()
        val r = Recorder()
        val d = decider(t, this, r)
        d.setEnabled(true)

        t.add("someone is talking")
        advanceTimeBy(1_000)
        d.setEnabled(false)
        advanceUntilIdle()

        assertEquals("a pending decision is abandoned, not delivered late", 0, r.calls)
        assertFalse(d.enabled)
        assertFalse(d.state.value.waiting)
    }

    @Test
    fun `an empty window is nothing to decide about`() = runTest {
        val t = RollingTranscript()
        val r = Recorder()
        val d = decider(t, this, r)
        d.setEnabled(true)

        advanceUntilIdle()
        assertEquals(0, r.calls)

        t.add("something")
        advanceUntilIdle()
        assertEquals(1, r.calls)

        t.clear()
        advanceUntilIdle()
        assertEquals("clearing the window is not new speech", 1, r.calls)

        d.setEnabled(false)
    }

    @Test
    fun `enabling twice does not start two watchers`() = runTest {
        val t = RollingTranscript()
        val r = Recorder()
        val d = decider(t, this, r)
        d.setEnabled(true)
        d.setEnabled(true)

        t.add("someone is talking")
        advanceUntilIdle()

        assertEquals(1, r.calls)

        d.setEnabled(false)
    }

    // --- Being spoken to ---

    private class Asked {
        val questions = mutableListOf<Turn.Question>()
        val turns = mutableListOf<Turn>()
        val ambient = mutableListOf<String>()
    }

    private fun attentive(t: RollingTranscript, scope: kotlinx.coroutines.CoroutineScope, a: Asked, audioAllowed: () -> Boolean = { true }) =
        AmbientDecider(
            t, scope,
            decide = { a.ambient += it; true },
            audioAllowed = audioAllowed,
            ask = { a.questions += it; true },
            onAddressed = { a.turns += it },
        ).also { it.attend() }

    @Test
    fun `a question goes at once, without waiting for a lull`() = runTest {
        val t = RollingTranscript()
        val a = Asked()
        val d = attentive(t, this, a)
        t.add("Hey Operator, what's the weather")
        runCurrent()
        assertEquals("no virtual time may pass", 0L, testScheduler.currentTime)
        assertEquals(listOf("what's the weather"), a.questions.map { it.text })
        d.attend(false)
    }

    @Test
    fun `it answers to its name even when it may not volunteer`() = runTest {
        val t = RollingTranscript()
        val a = Asked()
        val d = attentive(t, this, a)
        assertFalse(d.enabled)
        t.add("the deadline moved to Thursday")
        advanceUntilIdle()
        t.add("Operator, when is it")
        advanceUntilIdle()
        assertTrue("room talk is left alone", a.ambient.isEmpty())
        assertEquals(1, a.questions.size)
        d.attend(false)
    }

    @Test
    fun `the name, then a pause, then the question`() = runTest {
        val t = RollingTranscript()
        val a = Asked()
        val d = attentive(t, this, a)
        val now = System.currentTimeMillis()
        t.add("Hey Operator.", atMillis = now, startedAtMillis = now - 800)
        runCurrent()
        assertEquals(listOf<Turn>(Turn.Attention), a.turns)
        t.add("who do the Chiefs play next", atMillis = now + 4_000, startedAtMillis = now + 2_000)
        runCurrent()
        assertEquals(listOf("who do the Chiefs play next"), a.questions.map { it.text })
        d.attend(false)
    }

    @Test
    fun `lines that arrive together are each heard`() = runTest {
        // The window is a StateFlow, which only ever shows its latest value: reading just the last
        // line lost the question whenever somebody else's line landed with it.
        val t = RollingTranscript()
        val a = Asked()
        val d = attentive(t, this, a)
        runCurrent()
        t.add("Operator, what time is it")
        t.add("pass the salt", atMillis = System.currentTimeMillis() + 9_000)
        advanceUntilIdle()
        assertEquals(listOf("what time is it"), a.questions.map { it.text })
        d.attend(false)
    }

    @Test
    fun `what was said before it was listening is not acted on`() = runTest {
        val t = RollingTranscript()
        val a = Asked()
        t.add("Operator, what time is it")
        val d = attentive(t, this, a)
        advanceUntilIdle()
        assertTrue(a.questions.isEmpty())
        d.attend(false)
    }

    @Test
    fun `muted, its name means nothing`() = runTest {
        val t = RollingTranscript()
        val a = Asked()
        val d = attentive(t, this, a, audioAllowed = { false })
        t.add("Operator, what time is it")
        advanceUntilIdle()
        assertTrue(a.questions.isEmpty() && a.turns.isEmpty())
        d.attend(false)
    }

    @Test
    fun `being asked cancels the comment it was about to consider`() = runTest {
        val t = RollingTranscript()
        val a = Asked()
        val d = attentive(t, this, a)
        d.setEnabled(true)
        t.add("the deadline moved to Thursday")
        advanceTimeBy(1_000)
        t.add("Operator, when is it")
        advanceUntilIdle()
        assertTrue(a.ambient.isEmpty())
        assertEquals(1, a.questions.size)
        d.setEnabled(false)
        d.attend(false)
    }
}
