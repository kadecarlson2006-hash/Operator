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
        on.copy(glasses = null) to Triple(Face.LISTENING, "Using the phone. Answers are out loud.", Tap.ASK),
        on.copy(glasses = null, outLoud = false) to Triple(Face.LISTENING, "Using the phone.", Tap.ASK),
        on.copy(glasses = null, playsThrough = "Kitchen") to Triple(Face.LISTENING, "Using the phone. Answers play through Kitchen.", Tap.ASK),
        on.copy(attentive = true) to Triple(Face.HEARD, "Listening…", Tap.CANCEL),
        on.copy(attentive = true, answering = true) to Triple(Face.THINKING, "Thinking…", Tap.CANCEL),
        on.copy(answering = true, speaking = true) to Triple(Face.SPEAKING, "Tap to stop", Tap.STOP),
        on.copy(muted = true, speaking = true) to Triple(Face.MUTED, "Muted", Tap.UNMUTE),
        on.copy(onCall = true) to Triple(Face.ON_CALL, "On a call. I'll be back after it.", Tap.NOTHING),
        on.copy(reach = Reach.NOT_FOUND) to Triple(Face.TROUBLE, "Can't reach your computer. Is Operator running on it? Tap to try again.", Tap.RETRY),
        on.copy(reach = Reach.NOT_FOUND, tunnelOff = true) to Triple(Face.TROUBLE, "Can't reach your computer. Tailscale may be off on this phone. Tap to try again.", Tap.RETRY),
        on.copy(microphoneTrouble = true) to Triple(Face.TROUBLE, "I can't hear anything. Another app may be using the microphone. Tap to try again.", Tap.RETRY),
        on.copy(reconnecting = true) to Triple(Face.TROUBLE, "I can't hear you. Reconnecting… Tap to try now.", Tap.RETRY),
        on.copy(micTaken = true) to Triple(Face.TROUBLE, "Another app is using the microphone. I'll listen again when it's done.", Tap.RETRY),
        on.copy(settling = true) to Triple(Face.LISTENING, "One moment…", Tap.ASK),
        on.copy(reach = Reach.LOOKING) to Triple(Face.LISTENING, "Looking for your computer…", Tap.ASK),
        on.copy(glasses = null, glassesAway = true, answering = true) to Triple(Face.TROUBLE, "Glasses disconnected. Tap to carry on with the phone.", Tap.USE_PHONE),
        on.copy(glasses = null, glassesAway = true, muted = true) to Triple(Face.MUTED, "Muted", Tap.UNMUTE),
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
        val page = privacy(Talk.WHEN_ASKED, spotsName = true).joinToString(" ") { it.second }
        listOf("OpenRouter", "ElevenLabs", "National Weather Service", "not the sound").forEach { assertTrue(it, it in page) }
    }

    @Test
    fun `it is never said that nothing leaves the phone when something does`() {
        assertTrue("Nothing said near you leaves" in privacy(Talk.WHEN_ASKED, spotsName = true)[0].second)
        listOf(privacy(Talk.WHEN_ASKED, false), privacy(Talk.SOMETIMES, true), privacy(Talk.TALKATIVE, true)).forEach { assertTrue("everything said near you is sent" in it[0].second) }
    }
}
