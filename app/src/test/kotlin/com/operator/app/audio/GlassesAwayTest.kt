package com.operator.app.audio

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GlassesAwayTest {
    private val g = GlassesAway()
    private fun after(inSession: Boolean, worn: Boolean): Boolean { g.update(inSession, "glasses".takeIf { worn }); return g.away.value }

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

    @Test
    fun `choosing something else is not losing them`() {
        g.update(true, "earbuds")
        g.update(true, null, present = setOf("earbuds"))
        assertEquals("the earbuds are still there", false, g.away.value)
        g.update(true, "glasses")
        g.update(true, null, otherChosen = true)
        assertEquals("the phone was picked", false, g.away.value)
        g.update(true, "earbuds")
        g.update(true, null)
        assertEquals("these went away", true, g.away.value)
    }

    @Test
    fun `the answer stops at once, and the conversation is kept if the glasses come straight back`() = runTest {
        val did = mutableListOf<String>()
        var talking = false
        val pausing = Pausing(backgroundScope, quiet = { did += if (it) "hold" else "quiet" }, forget = { did += "forget" }, resume = { did += if (it) "resume, cut" else "resume" }, talking = { talking })
        pausing.stop(onlyGlasses = true)
        assertTrue("an answer that lands now waits", pausing.holding.value)
        advanceTimeBy(600); pausing.go(); advanceTimeBy(5_000)
        assertFalse(pausing.holding.value)
        assertEquals(listOf("hold", "resume"), did)
        did.clear()
        talking = true
        pausing.stop(onlyGlasses = true); talking = false
        advanceTimeBy(100); pausing.stop(onlyGlasses = true); pausing.go()
        pausing.stop(onlyGlasses = true); pausing.go()
        assertEquals("said once that it was cut", listOf("hold", "hold", "resume, cut", "hold", "resume"), did)
        did.clear()
        pausing.stop(onlyGlasses = true); advanceTimeBy(701); runCurrent()
        assertFalse("they are gone, and nothing waits for them", pausing.holding.value)
        pausing.go()
        assertEquals(listOf("hold", "forget", "resume"), did)
        assertFalse(pausing.holding.value)
        did.clear()
        pausing.stop(onlyGlasses = false)
        assertEquals("mute forgets at once", listOf("quiet", "forget"), did)
    }

    @Test
    fun `a timer waits for a call, for mute and for the glasses, and is never said to the room`() {
        fun of(onCall: Boolean = false, muted: Boolean = false, away: Boolean = false, worn: Boolean = false) = Telling.of(onCall, muted, away, worn)
        assertEquals(
            listOf(Telling.LATER, Telling.TONE_NOW, Telling.LATER, Telling.SAY, Telling.SHOW),
            listOf(of(onCall = true, muted = true, worn = true), of(muted = true, away = true), of(away = true), of(worn = true), of()),
        )
    }
}
