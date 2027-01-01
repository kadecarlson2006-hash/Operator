package com.operator.app.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class GlassesAwayTest {
    private val g = GlassesAway()
    private fun after(inSession: Boolean, worn: Boolean): Boolean { g.update(inSession, worn); return g.away.value }

    @Test
    fun `it waits for glasses that were in use, until they are back`() {
        assertEquals(listOf(false, true, true, false, true), listOf(after(true, true), after(true, false), after(true, false), after(true, true), after(true, false)))
    }

    @Test
    fun `starting on the phone is not waiting, nor is carrying on with it or stopping`() {
        assertEquals(false, after(true, false))
        after(true, true); after(true, false); g.carryOn()
        assertEquals(listOf(false, false), listOf(g.away.value, after(true, false)))
        after(true, true); after(true, false)
        assertEquals(listOf(false, false), listOf(after(false, false), after(true, false)))
    }
}
