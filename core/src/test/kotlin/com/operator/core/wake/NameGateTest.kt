package com.operator.core.wake

import com.operator.core.audio.PcmClip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NameGateTest {
    private val named = PcmClip(ShortArray(160) { 1 }, 16_000, 1)
    private val other = PcmClip(ShortArray(160), 16_000, 1)
    private fun NameGate.sends(clip: PcmClip, from: Long, to: Long) = admit(clip, from, to).sent
    private val spotter = NameSpotter { it.samples[0].toInt() == 1 }

    @Test
    fun `room talk stays on the phone until the name is heard`() {
        val gate = NameGate(spotter, { false }, { false })
        assertFalse(gate.sends(other, 0, 1_000))
        assertTrue(gate.sends(named, 2_000, 3_000))
        assertTrue(gate.sends(other, 5_000, 6_000), "the question after the name")
        assertFalse(gate.sends(other, 11_001, 12_000))
    }

    @Test
    fun `what leaves the phone is what begins within eight seconds of the end of the name`() {
        val gate = NameGate(spotter, { false }, { false })
        gate.sends(named, 2_000, 3_000)
        assertTrue(gate.sends(other, 10_900, 11_500))
        assertFalse(gate.sends(other, 11_100, 11_500))
    }

    @Test
    fun `a question in a loud room goes however long its clip became`() {
        val gate = NameGate(spotter, { false }, { false })
        gate.sends(named, 2_000, 3_000)
        assertTrue(gate.sends(PcmClip(ShortArray(16_000 * 20), 16_000, 1), 4_000, 24_000))
        assertTrue(gate.sends(PcmClip(ShortArray(16_000 * 12), 16_000, 1), 4_000, 16_000))
    }

    @Test
    fun `a name heard as it was said is not listened for again`() {
        assertEquals(Admission.SEND_NAMED, NameGate(NameSpotter { error("asked again") }, { false }, { false }).admit(other, 0, 1, named = true))
    }

    /** Frames as said: "n" the name becoming known, "l" a loud frame, "." a quiet one. Returns when it chimes. */
    private fun chimesAt(said: String): Int {
        val chime = NameChime(pauseFrames = 3, wordFrames = 2)
        var heard = false
        return said.indexOfFirst { if (it == 'n') heard = true; chime.due(heard, loud = it != '.') }
    }

    @Test
    fun `a pause after the name is answered at once, and a question run on from it is not talked over`() {
        assertEquals(5, chimesAt("lln..." + "..."))
        assertEquals(6, chimesAt("llnl..."))
        assertEquals(-1, chimesAt("llnllll......"), "the pause belongs to the question")
        assertEquals(-1, chimesAt("llll......"), "no name")
        val last = NameChime(3, 2, leadFrames = 4)
        repeat(5) { last.due(false, loud = true) }
        repeat(9) { assertFalse(last.due(true, loud = false), "the name came last") }
        // The model is late, and the quiet has already begun.
        val late = NameChime(3, 2)
        repeat(5) { assertFalse(late.due(false, loud = false)) }
        assertTrue(late.due(true, loud = false))
        assertFalse(late.due(true, loud = false), "once")
    }

    @Test
    fun `a reply to Operator needs no name`() {
        val gate = NameGate(spotter, { false }, { it < 5_000 })
        assertTrue(gate.sends(other, 4_000, 6_000))
        assertFalse(gate.sends(other, 6_000, 7_000))
    }

    @Test
    fun `Active Operator hears the room, and so does a phone that cannot spot the name`() {
        assertTrue(NameGate(spotter, { true }, { false }).sends(other, 0, 1))
        assertTrue(NameGate(null, { false }, { false }).sends(other, 0, 1))
        assertFalse(NameGate(null, { false }, { false }).guarding)
    }

    @Test
    fun `the phone hearing the name travels with the utterance, even when the room is sent`() {
        assertEquals(Admission.SEND_NAMED, NameGate(spotter, { true }, { false }).admit(named, 0, 1))
        assertEquals(Admission.OVERHEARD, NameGate(spotter, { true }, { false }).admit(other, 0, 1))
        assertEquals(Admission.SEND, NameGate(spotter, { true }, { true }).admit(other, 0, 1), "a reply is for Operator, whatever else it hears")
    }

    @Test
    fun `with no money for the room it stays on the phone, but a missed name still has a chance`() {
        val gate = NameGate(spotter, { true }, { false })
        val long = PcmClip(ShortArray(16_000 * 5), 16_000, 1)
        gate.roomRefused(1_000)
        assertEquals(Admission.KEEP, gate.admit(long, 1_000, 6_000))
        assertEquals(10, (1..30).count { gate.admit(other, 2_000, 3_000) == Admission.NAME_CHECK })
        gate.roomRefused(3_000)
        assertEquals(Admission.KEEP, gate.admit(other, 3_000, 4_000), "one refused late does not hand out more")
        assertEquals(Admission.SEND_NAMED, gate.admit(named, 4_000, 5_000))
        assertEquals(Admission.OVERHEARD, gate.admit(long, 3_601_000, 3_606_000), "and it is tried again")
    }

    @Test
    fun `a sound is spared the noise filter when it has the name in it or is expected`() {
        val gate = NameGate(spotter, { false }, { it < 5_000 })
        assertTrue(gate.spares(other, 4_000))
        assertTrue(gate.spares(named, 9_000))
        assertFalse(gate.spares(other, 9_000))
    }
}
