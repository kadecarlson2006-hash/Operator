package com.operator.app.front

import com.operator.app.backend.Reach
import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrontTest {
    private val on = Now(inSession = true, glasses = "Ray-Ban Meta")

    @Test
    fun `each state has its face, its words and its tap`() = listOf(
        Now() to Triple(Face.ASLEEP, "Tap to start", Tap.START),
        on to Triple(Face.LISTENING, "Say “Hey Operator”", Tap.ASK),
        on.copy(glasses = null) to Triple(Face.LISTENING, "Glasses not connected. Using the phone.", Tap.ASK),
        on.copy(attentive = true) to Triple(Face.HEARD, "Listening…", Tap.NOTHING),
        on.copy(attentive = true, answering = true) to Triple(Face.THINKING, "Thinking…", Tap.NOTHING),
        on.copy(answering = true, speaking = true) to Triple(Face.SPEAKING, "Tap to stop", Tap.STOP),
        on.copy(muted = true, speaking = true) to Triple(Face.MUTED, "Muted", Tap.UNMUTE),
        on.copy(onCall = true) to Triple(Face.MUTED, "On a call. I'll be back after it.", Tap.NOTHING),
        on.copy(reach = Reach.NOT_FOUND) to Triple(Face.TROUBLE, "Can't reach home base. Is Operator running on your computer?", Tap.ASK),
        Now(microphoneBlocked = true) to Triple(Face.ASLEEP, "Operator can't use the microphone. Allow it in your phone's settings.", Tap.START),
    ).forEach { (now, want) -> assertEquals(want, Triple(now.face, now.words, now.tap)) }

    @Test
    fun `three choices stand in for every mode and wit there was`() {
        Talk.entries.forEach { assertEquals(it, Talk.of(it.volunteers, it.mode)) }
        OperatorMode.entries.forEach { assertEquals(Talk.WHEN_ASKED, Talk.of(false, it)) }
        Personality.entries.forEach { assertEquals(it, Personality.of(it.wit)) }
        assertEquals(Personality.DRY, Personality.of(WitLevel.NORMAL))
    }

    @Test
    fun `the privacy page names everyone who is sent something`() {
        val page = privacy(Talk.WHEN_ASKED, spotsName = true).joinToString(" ")
        listOf("OpenRouter", "ElevenLabs", "National Weather Service", "not the sound").forEach { assertTrue(it, it in page) }
    }

    @Test
    fun `it is never said that nothing leaves the phone when something does`() {
        assertTrue("Nothing said near you leaves" in privacy(Talk.WHEN_ASKED, spotsName = true)[0])
        listOf(privacy(Talk.WHEN_ASKED, false), privacy(Talk.SOMETIMES, true), privacy(Talk.TALKATIVE, true)).forEach { assertTrue("everything said near you is sent" in it[0]) }
    }
}
