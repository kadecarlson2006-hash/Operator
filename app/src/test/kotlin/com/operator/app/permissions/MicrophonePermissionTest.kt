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
}
