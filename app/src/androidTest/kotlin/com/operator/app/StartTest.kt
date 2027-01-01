package com.operator.app

import android.Manifest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.operator.app.backend.Reach
import com.operator.app.backend.SpeechPhase
import com.operator.core.model.OperatorMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A new phone, from the first screen to listening, settings and stopping. */
@RunWith(AndroidJUnit4::class)
class StartTest {
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.RECORD_AUDIO, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS,
    )

    @get:Rule(order = 1)
    val app = createAndroidComposeRule<MainActivity>()

    private val container get() = (app.activity.application as OperatorApplication).container

    private fun tap(tag: String) {
        app.waitUntil(10_000) { app.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        // Buttons that stay put are in nothing that scrolls.
        val node = app.onNodeWithTag(tag)
        if (app.onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) node.performScrollTo()
        node.performClick()
    }

    @Test
    fun theFirstRunLeadsToListeningAndTheChoicesAreRemembered() {
        // The permissions are given, so the first step passes by itself. No glasses on an emulator.
        tap("second")
        app.waitUntil(15_000) { container.glassesAudio.session.value }
        assertFalse("speaking up unasked, which sends the room, is never on by itself", container.ambient.enabled)

        // From a question to an answer, with everything real but the microphone and the computer.
        FakeComputer("Herman Melville wrote it.", seconds = 20).use { computer ->
            assertTrue(container.useAddress(computer.address))
            app.waitUntil(15_000) { container.locator.state.value.reach == Reach.CONNECTED }
            container.transcript.add("Hey Operator, who wrote Moby Dick?")
            app.waitUntil(20_000) { container.decision.state.value.spoken == "Herman Melville wrote it." }
            assertTrue("${computer.asked}", computer.asked.any { it.first == "/decide" && "\"question\":\"who wrote Moby Dick?\"" in it.second })
            app.waitUntil(15_000) { container.speech.state.value.phase == SpeechPhase.PLAYING }
            app.waitUntil(5_000) { app.onAllNodesWithText("Done").fetchSemanticsNodes().isNotEmpty() }
            tap("main")
            app.waitUntil(10_000) { app.onAllNodesWithText("Herman Melville wrote it.").fetchSemanticsNodes().isNotEmpty() }
            app.waitUntil(5_000) { app.onAllNodesWithText("Tap to stop").fetchSemanticsNodes().isNotEmpty() }
            tap("orb")
            app.waitUntil(5_000) { !container.speech.state.value.busy }
            assertTrue("stopping the answer does not stop listening", container.glassesAudio.session.value)
        }

        // Stop, from the notification, in the middle of an answer: nothing may go on talking, in either voice.
        fun press(action: String) = app.activity.startService(android.content.Intent(app.activity, com.operator.app.transcription.TranscriptionService::class.java).setAction(action))
        FakeComputer("Herman Melville wrote it.", seconds = 20).use { computer ->
            assertTrue(container.useAddress(computer.address))
            app.waitUntil(15_000) { container.locator.state.value.reach == Reach.CONNECTED }
            container.transcript.add("Hey Operator, who wrote Moby Dick?")
            app.waitUntil(20_000) { container.speech.state.value.phase == SpeechPhase.PLAYING }
            press(com.operator.app.transcription.TranscriptionService.ACTION_STOP)
            app.waitUntil(15_000) { !container.glassesAudio.session.value }
            app.waitUntil(2_000) { !container.voice.value.busy && !container.decision.state.value.answering }
        }
        tap("orb")
        app.waitUntil(15_000) { container.glassesAudio.session.value }

        tap("settings")
        tap("row-How talkative")
        tap("choice-Talkative")
        app.waitUntil(5_000) { container.ambient.enabled }
        tap("row-Connection")
        app.waitUntil(5_000) { app.onAllNodes(hasTestTag("address-box")).fetchSemanticsNodes().isNotEmpty() }
        app.onNodeWithTag("address-box").performScrollTo().performTextReplacement("10.0.2.2")
        tap("address-save")
        tap("diagnostics")
        tap("back")

        app.activityRule.scenario.recreate()
        app.waitUntil(10_000) { app.onAllNodesWithTag("orb").fetchSemanticsNodes().isNotEmpty() }
        assertTrue("still listening after the screen is made again", container.glassesAudio.session.value)
        // The computer typed in is not there, so the orb would look for it again rather than ask.
        tap("mute")
        app.waitUntil(5_000) { container.stateManager.current.muted }
        tap("mute")
        app.waitUntil(5_000) { !container.stateManager.current.muted }
        app.onNodeWithTag("orb").performTouchInput { longClick() }
        app.waitUntil(15_000) { !container.glassesAudio.session.value }
        app.activityRule.scenario.recreate()
        app.waitForIdle()
        assertFalse("opening the app does not open the microphone", container.glassesAudio.session.value)
        tap("orb")
        app.waitUntil(15_000) { container.glassesAudio.session.value }
        app.onNodeWithTag("stop").performClick()
        app.waitUntil(15_000) { !container.glassesAudio.session.value }

        app.waitUntil(5_000) { !container.settings.listening }

        // The shortcut, the tile and the widget all come through this door.
        app.activity.startActivity(com.operator.app.reach.Ask.intent(app.activity))
        app.waitUntil(20_000) { container.attentive.value }
        press(com.operator.app.transcription.TranscriptionService.ACTION_MUTE)
        app.waitUntil(5_000) { container.stateManager.current.muted && !container.attentive.value }
        assertTrue("muting does not end the session", container.glassesAudio.session.value)
        press(com.operator.app.transcription.TranscriptionService.ACTION_UNMUTE)
        app.waitUntil(5_000) { container.listen.state.value.listening }
        press(com.operator.app.transcription.TranscriptionService.ACTION_ASK)
        app.waitUntil(5_000) { container.attentive.value }
        press(com.operator.app.transcription.TranscriptionService.ACTION_STOP)
        app.waitUntil(15_000) { !container.glassesAudio.session.value }

        // What a new process would read.
        val saved = com.operator.app.config.SavedOperatorSettings(app.activity)
        assertEquals("http://10.0.2.2:8080", saved.backendAddress)
        assertEquals(OperatorMode.ACTIVE, saved.mode)
        assertEquals(true, saved.volunteers)
        assertTrue(saved.setUp)
    }
}
