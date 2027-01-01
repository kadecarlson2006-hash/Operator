package com.operator.app.permissions

import org.junit.Assert.assertEquals
import org.junit.Test

class MicrophonePermissionTest {
    @Test
    fun `only a question that was never shown is refused for good`() {
        fun of(given: Boolean, mayExplain: Boolean, took: Long) = MicrophonePermission.refusedForGood(given, mayExplain, took)
        assertEquals("never shown", true, of(false, false, 60))
        assertEquals("closed without an answer, however often", false, of(false, false, 2_000))
        assertEquals("refused once", false, of(false, true, 2_000))
        assertEquals("already allowed comes straight back too", false, of(true, false, 20))
    }

    @Test
    fun `the second refusal is known at once, however long it took, and a slow phone is not a dead end`() {
        assertEquals("refused a second time", true, MicrophonePermission.refusedForGood(false, mayExplain = false, tookMillis = 4_000, couldExplain = true))
        assertEquals("still only once", false, MicrophonePermission.refusedForGood(false, mayExplain = true, tookMillis = 4_000, couldExplain = true))
        assertEquals("given in the end", false, MicrophonePermission.refusedForGood(true, mayExplain = false, tookMillis = 4_000, couldExplain = true))
        assertEquals(listOf(false, false, true), (0..2).map { MicrophonePermission.refusedForGood(false, mayExplain = false, tookMillis = 600, unanswered = it) })
    }
}
