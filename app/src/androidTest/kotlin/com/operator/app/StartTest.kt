package com.operator.app

import android.Manifest
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.operator.core.model.OperatorMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartTest {
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.RECORD_AUDIO, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS,
    )

    @get:Rule(order = 1)
    val app = createAndroidComposeRule<MainActivity>()

    private val container get() = (app.activity.application as OperatorApplication).container

    @Test
    fun oneButtonStartsAndStopsAndTheAddressIsRemembered() {
        app.onNodeWithTag("address").performClick()
        app.onNodeWithTag("address-box").performTextReplacement("10.0.2.2")
        app.onNodeWithTag("address-save").performClick()
        app.onNodeWithTag("address").assertTextContains("10.0.2.2:8080", substring = true)

        app.onNodeWithTag("start").performClick()
        app.waitUntil(15_000) { container.glassesAudio.session.value }
        app.onNodeWithTag("start").assertTextContains("STOP")
        assertEquals(OperatorMode.STANDBY, container.stateManager.current.mode)
        assertFalse("speaking up unasked, which sends the room, is never on by itself", container.ambient.enabled)
        app.onNodeWithTag("readiness").assertTextContains("Nothing you say leaves the phone", substring = true)
        container.stateManager.activate()
        app.waitForIdle()

        app.onNodeWithTag("start").performClick()
        app.waitUntil(15_000) { !container.glassesAudio.session.value }
        app.onNodeWithTag("start").assertTextContains("START")

        // What a new process would read.
        val saved = com.operator.app.config.SavedOperatorSettings(app.activity)
        assertEquals("http://10.0.2.2:8080", saved.backendAddress)
        assertEquals(OperatorMode.ACTIVE, saved.mode)
    }
}
