package com.operator.app.remote

import com.operator.core.remote.RemoteAction
import com.operator.core.remote.RemoteButtonMapper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * NOTE: `:app` uses JUnit 4, where an assertion's message is the FIRST argument. `:core` and
 * `:backend` use kotlin.test, where it is last.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RemoteControlCoordinatorTest {

    private class Clock(var now: Long = 1_000L) : () -> Long {
        override fun invoke(): Long = now
    }

    private fun coordinator(
        scope: kotlinx.coroutines.CoroutineScope,
        clock: Clock,
        speaking: () -> Boolean = { false },
        actions: MutableList<RemoteAction>,
    ) = RemoteControlCoordinator(
        scope = scope,
        mapper = RemoteButtonMapper(),
        speaking = speaking,
        onAction = { actions += it },
        clock = clock,
    )

    @Test
    fun `Diagnostics is told the last button and what came of it`() = runTest {
        val clock = Clock()
        val actions = mutableListOf<RemoteAction>()
        val c = coordinator(this, clock, actions = actions)
        assertEquals(null, c.state.value.lastButton)

        c.onKeyDown(79)
        clock.now += 900
        c.onKeyUp(79)
        assertEquals("79 HEADSETHOOK, PUSH_TO_TALK", c.state.value.lastButton)

        c.onKeyUp(126)
        assertTrue(c.state.value.lastButton, c.state.value.lastButton!!.startsWith("126 PLAY, end only"))
        assertEquals("200 key", keyName(200))
    }

    @Test
    fun `a beginning whose end was lost does not make a long press of a later end`() = runTest {
        for (gap in listOf(600_000L, RemoteControlCoordinator.MAX_PRESS_MILLIS + 1)) {
            val clock = Clock()
            val actions = mutableListOf<RemoteAction>()
            val c = RemoteControlCoordinator(this, silenced = { true }, onAction = { actions += it }, clock = clock)
            c.onKeyDown(79)
            clock.now += gap
            c.onKeyUp(79)
            advanceUntilIdle()
            assertTrue("muted stays muted after $gap ms: $actions", actions.isEmpty())
            assertTrue(c.state.value.lastButton, c.state.value.lastButton!!.startsWith("79 HEADSETHOOK, end only"))
        }
        val clock = Clock()
        val actions = mutableListOf<RemoteAction>()
        val c = RemoteControlCoordinator(this, silenced = { true }, onAction = { actions += it }, clock = clock)
        c.onKeyDown(79)
        clock.now += RemoteControlCoordinator.MAX_PRESS_MILLIS
        c.onKeyUp(79)
        advanceUntilIdle()
        assertEquals("a press of five seconds is still a press", 1, actions.size)
    }

    @Test
    fun `a press refused while muted is shown as refused, not as no press`() = runTest {
        val clock = Clock()
        val actions = mutableListOf<RemoteAction>()
        val c = RemoteControlCoordinator(this, silenced = { true }, onAction = { actions += it }, clock = clock)
        c.onKeyDown(126)
        clock.now += 900
        c.onKeyUp(126)
        advanceUntilIdle()
        assertTrue(actions.toString(), actions.isEmpty())
        val shown = c.state.value.lastButton!!
        assertTrue(shown, shown.startsWith("126 PLAY") && shown.endsWith("ignored (muted)"))
    }

    @Test
    fun `a hold fires push to talk without waiting`() = runTest {
        val clock = Clock()
        val actions = mutableListOf<RemoteAction>()
        val c = coordinator(this, clock, actions = actions)

        c.onKeyDown(79)
        clock.now += 900
        c.onKeyUp(79)

        assertEquals("a hold should not wait on the double-press window", listOf(RemoteAction.PUSH_TO_TALK), actions)
    }

    @Test
    fun `a lone tap becomes a comment request after the window`() = runTest {
        val clock = Clock()
        val actions = mutableListOf<RemoteAction>()
        val c = coordinator(this, clock, actions = actions)

        c.onKeyDown(79)
        clock.now += 40
        c.onKeyUp(79)
        assertTrue("nothing should fire yet", actions.isEmpty())

        clock.now += 400
        advanceUntilIdle()
        assertEquals(listOf(RemoteAction.COMMENT_NOW), actions)
    }

    @Test
    fun `a lone tap stops Operator when it is talking`() = runTest {
        val clock = Clock()
        val actions = mutableListOf<RemoteAction>()
        val c = coordinator(this, clock, speaking = { true }, actions = actions)

        c.onKeyDown(79)
        clock.now += 40
        c.onKeyUp(79)
        clock.now += 400
        advanceUntilIdle()

        assertEquals(listOf(RemoteAction.STOP_SPEAKING), actions)
    }

    @Test
    fun `two quick taps mute and the first never fires`() = runTest {
        val clock = Clock()
        val actions = mutableListOf<RemoteAction>()
        val c = coordinator(this, clock, actions = actions)

        c.onKeyDown(79); clock.now += 40; c.onKeyUp(79)
        clock.now += 100
        c.onKeyDown(79); clock.now += 40; c.onKeyUp(79)
        clock.now += 500
        advanceUntilIdle()

        assertEquals("the pending tap must be cancelled, not fired alongside the mute", listOf(RemoteAction.MUTE), actions)
    }

    @Test
    fun `reset drops a half finished gesture`() = runTest {
        val clock = Clock()
        val actions = mutableListOf<RemoteAction>()
        val c = coordinator(this, clock, actions = actions)

        c.onKeyDown(79); clock.now += 40; c.onKeyUp(79)
        c.reset()
        clock.now += 500
        advanceUntilIdle()

        assertTrue("a reset gesture must not fire later", actions.isEmpty())
        assertFalse(c.state.value.awaitingSecondPress)
    }

    @Test
    fun `the state reports that a remote has been seen`() = runTest {
        val clock = Clock()
        val actions = mutableListOf<RemoteAction>()
        val c = coordinator(this, clock, actions = actions)

        assertFalse("nothing has been pressed yet", c.state.value.seen)
        c.onKeyDown(79); clock.now += 900; c.onKeyUp(79)
        advanceUntilIdle()

        assertTrue(c.state.value.seen)
        assertEquals(79, c.state.value.lastKeyCode)
        assertEquals("PUSH_TO_TALK", c.state.value.lastAction)
        assertEquals(1, c.state.value.presses)
    }

    @Test
    fun `a key up without a key down is still classified`() = runTest {
        // Bluetooth remotes drop events. A missing down should produce a tap, not a crash.
        val clock = Clock()
        val actions = mutableListOf<RemoteAction>()
        val c = coordinator(this, clock, actions = actions)

        c.onKeyUp(79)
        clock.now += 500
        advanceUntilIdle()

        assertEquals(listOf(RemoteAction.COMMENT_NOW), actions)
    }

    /** What a run of events does while Operator is muted. */
    private fun whileMuted(events: RemoteControlCoordinator.(Clock) -> Unit): List<RemoteAction> {
        val actions = mutableListOf<RemoteAction>()
        runTest {
            val clock = Clock()
            RemoteControlCoordinator(this, silenced = { true }, onAction = { actions += it }, clock = clock).events(clock)
            clock.now += 500
            advanceUntilIdle()
        }
        return actions
    }

    private fun RemoteControlCoordinator.tap(clock: Clock, key: Int = 79) { onKeyDown(key); clock.now += 40; onKeyUp(key) }

    @Test
    fun `only a whole press ends a mute`() {
        assertEquals(listOf(RemoteAction.COMMENT_NOW), whileMuted { tap(it) })
        assertEquals(listOf(RemoteAction.PUSH_TO_TALK), whileMuted { onKeyDown(79); it.now += 900; onKeyUp(79) })
        assertEquals("the end of one", emptyList<RemoteAction>(), whileMuted { onKeyUp(79) })
        assertEquals("the end of another", emptyList<RemoteAction>(), whileMuted { onKeyDown(85); onKeyUp(79) })
        assertEquals("taken back", emptyList<RemoteAction>(), whileMuted { onKeyDown(79); onKeyCancelled(); onKeyUp(79) })
        assertEquals("two ends", emptyList<RemoteAction>(), whileMuted { onKeyUp(79); it.now += 100; onKeyUp(79) })
    }

    @Test
    fun `what a car or earbuds send by themselves does not end a mute, and two presses do`() {
        for (key in listOf(126, 127)) {
            assertEquals(emptyList<RemoteAction>(), whileMuted { tap(it, key) })
            assertEquals(emptyList<RemoteAction>(), whileMuted { onKeyDown(key); it.now += 900; onKeyUp(key) })
            assertEquals(listOf(RemoteAction.MUTE), whileMuted { tap(it, key); it.now += 100; tap(it, key) })
        }
    }

    @Test
    fun `a press whose end was lost does not make a hold of the next`() {
        assertEquals(listOf(RemoteAction.MUTE), whileMuted { onKeyDown(79); it.now += 60_000; tap(it); it.now += 100; tap(it) })
    }
}
