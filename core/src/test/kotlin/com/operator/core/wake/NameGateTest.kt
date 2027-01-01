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
    fun `a sound is spared the noise filter when it has the name in it or is expected`() {
        val gate = NameGate(spotter, { false }, { it < 5_000 })
        assertTrue(gate.spares(other, 4_000))
        assertTrue(gate.spares(named, 9_000))
        assertFalse(gate.spares(other, 9_000))
    }
}
