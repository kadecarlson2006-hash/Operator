package com.operator.core.wake

import com.operator.core.audio.PcmClip
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NameGateTest {
    private val named = PcmClip(ShortArray(160) { 1 }, 16_000, 1)
    private val other = PcmClip(ShortArray(160), 16_000, 1)
    private val spotter = NameSpotter { it.samples[0].toInt() == 1 }

    @Test
    fun `room talk stays on the phone until the name is heard`() {
        val gate = NameGate(spotter, { false }, { false })
        assertFalse(gate.admits(other, 0, 1_000))
        assertTrue(gate.admits(named, 2_000, 3_000))
        assertTrue(gate.admits(other, 5_000, 6_000), "the question after the name")
        assertFalse(gate.admits(other, 11_001, 12_000))
    }

    @Test
    fun `a reply to Operator needs no name`() {
        val gate = NameGate(spotter, { false }, { it < 5_000 })
        assertTrue(gate.admits(other, 4_000, 6_000))
        assertFalse(gate.admits(other, 6_000, 7_000))
    }

    @Test
    fun `Active Operator hears the room, and so does a phone that cannot spot the name`() {
        assertTrue(NameGate(spotter, { true }, { false }).admits(other, 0, 1))
        assertTrue(NameGate(null, { false }, { false }).admits(other, 0, 1))
        assertFalse(NameGate(null, { false }, { false }).guarding)
    }
}
