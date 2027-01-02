package com.operator.core.voice

import com.operator.core.audio.PcmClip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VoiceTeacherTest {
    /** A clip whose first sample says whose voice it is, and a zero says it was too short to tell. */
    private fun clip(voice: Int) = PcmClip(ShortArray(160) { voice.toShort() }, 16_000, 1)
    private val embedder = VoiceEmbedder { c ->
        when (c.samples[0].toInt()) {
            0 -> null
            1 -> floatArrayOf(1f, 0.1f, 0f)
            else -> floatArrayOf(0f, 1f, 0f)
        }
    }
    private var now = 0L
    private var saves = 0
    private val prints = VoicePrints()
    private val teacher = VoiceTeacher({ embedder }, prints, changed = { saves++ }, clock = { now })

    @Test
    fun `nothing is learned unless a lesson was begun`() {
        assertFalse(teacher.take(clip(1)))
        assertFalse(teacher.take(clip(1)))
        assertFalse(teacher.take(clip(1)))
        assertTrue(prints.names().isEmpty())
        assertEquals(Teaching.Idle, teacher.state.value)
    }

    @Test
    fun `three things said teach the owner's voice, and it is kept once`() {
        assertTrue(teacher.begin())
        assertEquals(Teaching.Hearing("You", 0, 3), teacher.state.value)
        assertTrue(teacher.take(clip(1)), "what is said in a lesson stays on the phone")
        assertEquals(Teaching.Hearing("You", 1, 3), teacher.state.value)
        assertTrue(teacher.take(clip(1)))
        assertTrue(teacher.take(clip(1)))
        assertEquals(Teaching.Learned("You"), teacher.state.value)
        assertEquals(listOf("You"), prints.names())
        assertEquals(1, saves)
        assertFalse(teacher.take(clip(1)), "the lesson is over, so the next thing said is not part of it")
    }

    @Test
    fun `a clip too short to tell a voice by is not counted but still stays on the phone`() {
        teacher.begin()
        assertTrue(teacher.take(clip(0)))
        assertEquals(Teaching.Hearing("You", 0, 3), teacher.state.value)
    }

    @Test
    fun `two people in one lesson teach nothing`() {
        teacher.begin()
        teacher.take(clip(1)); teacher.take(clip(2)); teacher.take(clip(1))
        assertEquals(Teaching.Failed(VoiceTeacher.NOT_ONE_VOICE), teacher.state.value)
        assertTrue(prints.names().isEmpty())
        assertEquals(0, saves)
    }

    @Test
    fun `stopping a lesson keeps nothing of it`() {
        teacher.begin()
        teacher.take(clip(1)); teacher.take(clip(1))
        teacher.cancel()
        assertFalse(teacher.take(clip(1)))
        assertTrue(prints.names().isEmpty())
        teacher.begin()
        teacher.take(clip(1))
        assertEquals(Teaching.Hearing("You", 1, 3), teacher.state.value, "a new lesson starts from nothing")
    }

    @Test
    fun `a lesson left open is over after two minutes`() {
        teacher.begin()
        teacher.take(clip(1))
        now = VoiceTeacher.GIVE_UP_MILLIS + 1
        assertFalse(teacher.take(clip(1)), "and so this is judged as anything else said is")
        assertEquals(Teaching.Idle, teacher.state.value)
        assertTrue(prints.names().isEmpty())
    }

    @Test
    fun `a phone that cannot tell voices apart says so and hears no lesson`() {
        val none = VoiceTeacher({ null }, prints)
        assertFalse(none.begin())
        assertEquals(Teaching.Failed(VoiceTeacher.CANNOT), none.state.value)
        assertFalse(none.take(clip(1)))
    }

    @Test
    fun `forgetting is kept too, and forgetting nothing is not`() {
        teacher.begin()
        repeat(3) { teacher.take(clip(1)) }
        assertTrue(teacher.forget("you"))
        assertEquals(2, saves)
        assertFalse(teacher.forget("you"))
        teacher.forgetAll()
        assertEquals(2, saves)
        assertNull(prints.match(floatArrayOf(1f, 0f, 0f)))
    }

    @Test
    fun `the sentences to read are long enough and do not say the name`() {
        assertEquals(VoiceTeacher.NEEDED, VoiceTeacher.SENTENCES.size)
        VoiceTeacher.SENTENCES.forEach {
            assertTrue(it.split(' ').size >= 10, it)
            assertFalse(it.contains("operator", ignoreCase = true), it)
        }
    }

    @Test
    fun `somebody named is taught under their name, and never as You or as Operator`() {
        assertFalse(teacher.begin("Operator"))
        assertEquals(Teaching.Failed(VoiceTeacher.BAD_NAME), teacher.state.value)
        assertFalse(teacher.begin("you"))
        assertFalse(teacher.take(clip(1)))
        assertTrue(teacher.begin(" Dana "))
        repeat(3) { teacher.take(clip(2)) }
        assertEquals(Teaching.Learned("Dana"), teacher.state.value)
        teacher.begin()
        repeat(3) { teacher.take(clip(2)) }
        assertEquals(Teaching.Failed("That sounds like Dana, whose voice is already known."), teacher.state.value)
        assertEquals(listOf("Dana"), prints.names())
    }
}
