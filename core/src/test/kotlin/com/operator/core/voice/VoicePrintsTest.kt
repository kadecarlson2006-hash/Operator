package com.operator.core.voice

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VoicePrintsTest {
    /** A voice as a direction in a plane: the angle in degrees stands for how unlike two voices are. */
    private fun voice(degrees: Double, loudness: Float = 1f): FloatArray {
        val r = Math.toRadians(degrees)
        return floatArrayOf(cos(r).toFloat() * loudness, sin(r).toFloat() * loudness, 0f)
    }

    private val dana = listOf(voice(0.0), voice(6.0), voice(-5.0))
    private val sam = listOf(voice(90.0), voice(95.0), voice(86.0))

    @Test
    fun `a taught voice is known again, and a stranger is nobody`() {
        val prints = VoicePrints()
        assertTrue(prints.enrol("Dana", dana))
        assertEquals("Dana", prints.match(voice(3.0))?.name)
        assertNull(prints.match(voice(90.0)), "a stranger must not be taken for somebody known")
    }

    @Test
    fun `how loudly it was said does not matter`() {
        val prints = VoicePrints().apply { enrol("Dana", dana) }
        assertEquals("Dana", prints.match(voice(2.0, loudness = 40f))?.name)
        assertEquals("Dana", prints.match(voice(2.0, loudness = 0.01f))?.name)
    }

    @Test
    fun `two known people are told apart`() {
        val prints = VoicePrints().apply { enrol("Dana", dana); enrol("Sam", sam) }
        assertEquals("Dana", prints.match(voice(4.0))?.name)
        assertEquals("Sam", prints.match(voice(88.0))?.name)
    }

    @Test
    fun `a voice that could be either of two is nobody`() {
        val prints = VoicePrints(threshold = 0.5f, margin = 0.05f)
        prints.enrol("Dana", listOf(voice(0.0), voice(2.0)))
        prints.enrol("Sam", listOf(voice(40.0), voice(42.0)))
        assertNull(prints.match(voice(21.0)), "halfway between two is a coin toss, so it is Someone")
        assertEquals("Dana", prints.match(voice(5.0))?.name)
    }

    @Test
    fun `one clip is too little to keep a voice by`() {
        val prints = VoicePrints()
        assertFalse(prints.enrol("Dana", listOf(voice(0.0))))
        assertTrue(prints.names().isEmpty())
    }

    @Test
    fun `clips of two different people are not kept as one voice`() {
        val prints = VoicePrints()
        assertFalse(prints.enrol("Dana", listOf(voice(0.0), voice(90.0))))
        assertFalse(prints.knows("Dana"))
    }

    @Test
    fun `silence and broken numbers are nobody and teach nothing`() {
        val prints = VoicePrints().apply { enrol("Dana", dana) }
        assertNull(prints.match(FloatArray(3)))
        assertNull(prints.match(floatArrayOf(Float.NaN, 1f, 0f)))
        assertFalse(prints.enrol("Sam", listOf(FloatArray(3), voice(90.0))))
        assertFalse(prints.enrol("Sam", listOf(voice(90.0), floatArrayOf(1f, 0f))), "sizes that differ")
        assertFalse(prints.enrol("  ", sam))
    }

    @Test
    fun `forgetting one leaves the others, and forgetting all leaves none`() {
        val prints = VoicePrints().apply { enrol("Dana", dana); enrol("Sam", sam) }
        assertTrue(prints.forget("dana"), "by name, whatever the capitals")
        assertFalse(prints.forget("Dana"))
        assertNull(prints.match(voice(0.0)))
        assertEquals(listOf("Sam"), prints.names())
        prints.forgetAll()
        assertNull(prints.match(voice(90.0)))
        assertTrue(prints.names().isEmpty())
    }

    @Test
    fun `teaching a name again replaces the voice kept under it`() {
        val prints = VoicePrints().apply { enrol("Dana", dana) }
        assertTrue(prints.enrol("DANA", sam))
        assertEquals(listOf("DANA"), prints.names())
        assertNull(prints.match(voice(0.0)))
        assertEquals("DANA", prints.match(voice(90.0))?.name)
    }

    @Test
    fun `what is stored comes back as it was`() {
        val prints = VoicePrints().apply { enrol("Dana", dana); enrol("Zoë O'Brien\tJr", sam) }
        val again = VoicePrints().apply { decode(prints.encode()) }
        assertEquals(listOf("Dana", "Zoë O'Brien\tJr"), again.names())
        assertEquals("Dana", again.match(voice(1.0))?.name)
        assertEquals("Zoë O'Brien\tJr", again.match(voice(91.0))?.name)
    }

    @Test
    fun `a damaged store is read as far as it can be and never invents a voice`() {
        val good = VoicePrints().apply { enrol("Dana", dana) }.encode()
        val prints = VoicePrints().apply { decode("not a line\n$good\nRGFuYQ==\t!!!\n\tAAAA") }
        assertEquals(listOf("Dana"), prints.names())
        VoicePrints().apply { decode("") }.let { assertTrue(it.names().isEmpty()) }
    }

    @Test
    fun `nothing of a voice is in what gets printed`() {
        val prints = VoicePrints().apply { enrol("Dana", dana) }
        assertEquals("VoicePrints(1 known)", prints.toString())
        assertEquals("VoiceMatch(name=Dana, score=", prints.match(voice(0.0)).toString().take(28))
    }
}
