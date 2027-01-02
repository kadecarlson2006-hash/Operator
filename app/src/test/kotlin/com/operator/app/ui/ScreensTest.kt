package com.operator.app.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.operator.app.backend.Connection
import com.operator.app.backend.Reach
import com.operator.app.backend.SavedMemory
import com.operator.app.decision.DecisionState
import com.operator.app.front.Now
import com.operator.app.front.Talk
import com.operator.app.ui.theme.OperatorColors
import com.operator.app.ui.theme.OperatorTheme
import com.operator.core.voice.Teaching
import com.operator.core.voice.VoicePrints
import com.operator.core.voice.VoiceTeacher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * What the screens look like and what touching them does, without a phone.
 *
 * Pictures are compared only with -Poperator.screens=verify, and made again with =record; CI prints
 * the new ones when they differ. Sdk 35 is the newest Robolectric draws on Java 17.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val on = Now(inSession = true, glasses = "Ray-Ban Meta")
    private val said = DecisionState(spoken = "In Salina, 79 and partly cloudy.", asked = "What's the weather?", decisions = 1, spokenAt = System.currentTimeMillis())

    private fun show(fontScale: Float = 1f, content: @Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) { OperatorTheme { content() } }
    }

    private fun picture(name: String) = compose.onRoot().captureRoboImage("src/test/snapshots/$name.png")

    private fun home(name: String, now: Now, level: Float = 0f, last: DecisionState = DecisionState(), fontScale: Float = 1f) {
        show(fontScale) { HomeScreen(now, { level }, last, still = true, actions = HomeActions()) }
        picture(name)
    }

    @Test fun asleep() = home("home-asleep", Now())
    @Test fun listening() = home("home-listening", on, level = 0.5f)
    @Test fun heard() = home("home-heard", on.copy(attentive = true))
    @Test fun thinking() = home("home-thinking", on.copy(answering = true))
    @Test fun speaking() = home("home-speaking", on.copy(speaking = true), last = said)
    @Test fun muted() = home("home-muted", on.copy(muted = true))
    @Test fun trouble() = home("home-trouble", on.copy(reach = Reach.NOT_FOUND))
    @Test fun glassesAway() = home("home-glasses-away", on.copy(glasses = null, glassesAway = true))
    @Test fun onThePhone() = home("home-phone", on.copy(glasses = null))
    @Test fun noMicrophone() = home("home-no-microphone", on.copy(microphoneTrouble = true))
    @Test fun notPaired() = home("home-not-paired", on.copy(reach = Reach.NOT_PAIRED))
    @Test fun throughACar() = home("home-other-speaker", on.copy(glasses = null, playsThrough = "My Car"))
    @Test @Config(qualifiers = "w320dp-h568dp-mdpi") fun smallPhone() = home("home-small", on, last = said)
    @Test fun onACall() = home("home-call", on.copy(onCall = true))
    @Test fun largeText() = home("home-large-text", on.copy(glasses = null), last = said, fontScale = 2f)

    private fun step(name: String, step: Step, now: Now, answered: Boolean = false, fontScale: Float = 1f) {
        show(fontScale) { FirstRun(step, now, { 0f }, still = true, answered = answered, spotsName = true, home = HomeActions(), actions = FirstRunActions()) }
        picture(name)
    }

    @Test fun firstMicrophone() = step("first-1-microphone", Step.MICROPHONE, Now(microphoneAllowed = false))
    @Test fun firstBlocked() = step("first-1-blocked", Step.MICROPHONE, Now(microphoneAllowed = false, microphoneBlocked = true), fontScale = 2f)
    @Test fun firstGlasses() = step("first-2-glasses", Step.GLASSES, Now())
    @Test fun firstGlassesOn() = step("first-2-connected", Step.GLASSES, Now(glasses = "Ray-Ban Meta"))
    @Test fun firstSayIt() = step("first-3-say-it", Step.SAY_IT, on)
    @Test fun firstNotHeard() = step("first-3-not-heard", Step.SAY_IT, on.copy(reconnecting = true))
    @Test fun firstSayItLarge() = step("first-3-large-text", Step.SAY_IT, on, fontScale = 2f)
    @Test fun firstLost() = step("first-3-lost", Step.SAY_IT, on.copy(reach = Reach.NOT_FOUND))
    @Test fun firstSettling() = step("first-3-settling", Step.SAY_IT, on.copy(settling = true))
    @Test fun firstSayItBlocked() = step("first-3-blocked", Step.SAY_IT, Now(microphoneBlocked = true))
    @Test fun firstLarge() = step("first-2-large-text", Step.GLASSES, Now(), fontScale = 2f)
    @Test fun firstAnswered() = step("first-3-answered", Step.SAY_IT, on, answered = true)

    private fun settings(name: String, open: String?, state: SettingsState = SettingsState(glasses = "Ray-Ban Meta", connection = Connection("http://192.168.1.20:8080", Reach.CONNECTED), version = "1.0"), fontScale: Float = 1f) {
        show(fontScale) { Box(Modifier.background(OperatorColors.Surface)) { SettingsContent(state, SettingsActions(), still = true, openFirst = open) } }
        picture(name)
    }

    @Test fun settingsClosed() = settings("settings", null)
    @Test fun settingsTalk() = settings("settings-talk", "How talkative")
    @Test fun settingsPrivacy() = settings("settings-privacy", "Privacy")
    @Test fun settingsVoice() = settings("settings-voice", "Voice")
    @Test fun settingsMemory() = settings("settings-memory", "Memory", SettingsState(memories = MemoryList(listOf(SavedMemory("1", "The spare key is under the blue pot.")))))
    @Test fun settingsNoMemories() = settings("settings-memory-empty", "Memory", SettingsState(memories = MemoryList(emptyList())))
    @Test fun settingsMemoryLost() = settings("settings-memory-failed", "Memory", SettingsState(memories = MemoryList(error = "Can't reach your computer.")))
    @Test fun settingsPersonality() = settings("settings-personality", "Personality")
    @Test fun settingsNotConnected() = settings("settings-not-connected", "Connection", SettingsState(connection = Connection(null, Reach.NOT_FOUND)))
    @Test fun settingsConnection() = settings("settings-connection", "Connection")
    @Test fun settingsLargeText() = settings("settings-large-text", "How talkative", fontScale = 2f)
    @Test fun settingsVoicesLesson() = settings("settings-voices-lesson", "Voice", SettingsState(voices = VoicesState(teaching = Teaching.Hearing(VoicePrints.OWNER, 1, 3))))
    @Test fun settingsVoicesKnown() = settings("settings-voices-known", "Voice", SettingsState(voices = VoicesState(known = listOf(VoicePrints.OWNER), teaching = Teaching.Learned(VoicePrints.OWNER))))
    @Test fun settingsVoicesNotListening() = settings("settings-voices-not-listening", "Voice", SettingsState(voices = VoicesState(listening = false, teaching = Teaching.Failed(VoiceTeacher.NOT_ONE_VOICE))))

    @Test
    fun `a tap starts, asks, stops or unmutes, and a long press stops listening`() {
        val did = mutableListOf<String>()
        val now = androidx.compose.runtime.mutableStateOf(Now())
        val actions = HomeActions(
            onStart = { did += "start" }, onAsk = { did += "ask" }, onStopSpeaking = { did += "quiet" }, onStopListening = { did += "stop" },
            onToggleMute = { did += "mute" }, onPhoneSettings = { did += "phone" }, onRetry = { did += "retry" }, onUsePhone = { did += "carry on" }, onCancel = { did += "never mind" },
        )
        show { HomeScreen(now.value, { 0f }, DecisionState(), still = true, actions = actions) }
        listOf(Now(), on, on.copy(speaking = true), on.copy(muted = true), on.copy(answering = true), Now(microphoneBlocked = true), on.copy(reconnecting = true), on.copy(glassesAway = true)).forEach {
            now.value = it
            compose.onNodeWithTag("orb").performClick()
        }
        now.value = on
        compose.onNodeWithTag("orb").performTouchInput { longClick() }
        compose.onNodeWithTag("mute").performClick()
        compose.onNodeWithTag("stop").performClick()
        assertEquals(listOf("start", "ask", "quiet", "mute", "never mind", "phone", "retry", "carry on", "stop", "mute", "stop"), did)
    }

    @Test
    fun `a verdict is asked for only where one can be kept`() {
        var verdict: String? = null
        val last = androidx.compose.runtime.mutableStateOf(said)
        show { HomeScreen(on, { 0f }, last.value, still = true, actions = HomeActions(onVerdict = { verdict = it })) }
        compose.onNodeWithTag("bad").performScrollTo().performClick()
        assertEquals("WRONG", verdict)
        last.value = said.copy(reasonCode = com.operator.app.decision.Looker.LOOKED, decisions = 2)
        compose.onNodeWithTag("bad").assertDoesNotExist()
    }

    @Test
    fun `during a call there is nothing to mute`() {
        show { HomeScreen(on.copy(onCall = true), { 0f }, DecisionState(), still = true, actions = HomeActions()) }
        compose.onNodeWithTag("mute").assertDoesNotExist()
        compose.onNodeWithTag("stop").assertExists()
    }

    @Test fun homeRefused() {
        show { HomeScreen(on, { 0f }, DecisionState(), still = true, actions = HomeActions(), refused = true) }
        picture("home-refused")
    }

    @Test
    fun `the home screen says when the phone has refused something, and only then`() {
        var opened = 0
        val refused = androidx.compose.runtime.mutableStateOf(true)
        show { HomeScreen(on, { 0f }, DecisionState(), still = true, actions = HomeActions(onOpenSettings = { opened++ }), refused = refused.value) }
        compose.onNodeWithText("Settings · needs a permission").performClick()
        assertEquals(1, opened)
        refused.value = false
        compose.onNodeWithText("Settings").assertExists()
        compose.onNodeWithText("needs a permission", substring = true).assertDoesNotExist()
    }

    @Test
    fun `what the phone refused is said, with the way to allow it`() {
        var opened = false
        show { SettingsContent(SettingsState(refused = com.operator.app.front.refused(notifications = false, bluetooth = false)), SettingsActions(onPhoneSettings = { opened = true })) }
        compose.onNodeWithText("Notifications are off", substring = true).assertExists()
        compose.onNodeWithText("nearby devices", substring = true).assertExists()
        compose.onNodeWithTag("allow-refused").performClick()
        assertEquals(true, opened)
    }

    @Test
    fun `a voice is taught, a lesson stopped and a voice forgotten only when asked`() {
        var taught = 0
        var stopped = 0
        var forgotten: String? = null
        val actions = SettingsActions(onTeachVoice = { taught++ }, onStopTeaching = { stopped++ }, onForgetVoice = { forgotten = it })
        val state = androidx.compose.runtime.mutableStateOf(SettingsState())
        show { SettingsContent(state.value, actions, openFirst = "Voice") }
        compose.onNodeWithTag("voice-forget").assertDoesNotExist()
        compose.onNodeWithTag("voice-teach").performScrollTo().performClick()
        assertEquals(1, taught)
        state.value = SettingsState(voices = VoicesState(teaching = Teaching.Hearing(VoicePrints.OWNER, 0, 3)))
        compose.onNodeWithText("Nothing you say now is sent", substring = true).assertExists()
        compose.onNodeWithTag("voice-teach").assertDoesNotExist()
        compose.onNodeWithTag("voice-stop").performScrollTo().performClick()
        assertEquals(1, stopped)
        state.value = SettingsState(voices = VoicesState(known = listOf(VoicePrints.OWNER)))
        compose.onNodeWithTag("voice-forget").performScrollTo().performClick()
        assertEquals("not before being asked twice", null, forgotten)
        compose.onNodeWithTag("voice-forget-yes").performClick()
        assertEquals(VoicePrints.OWNER, forgotten)
        state.value = SettingsState(voices = VoicesState(listening = false))
        compose.onNodeWithTag("voice-teach").assertDoesNotExist()
    }

    @Test
    fun `choosing how talkative, and forgetting only after being asked twice`() {
        var talk: Talk? = null
        var forgotten: SavedMemory? = null
        val key = SavedMemory("1", "The spare key is under the blue pot.")
        show { SettingsContent(SettingsState(memories = MemoryList(listOf(key))), SettingsActions(onTalk = { talk = it }, onForget = { forgotten = it })) }
        compose.onNodeWithTag("row-How talkative").performClick()
        compose.onNodeWithTag("choice-Only when asked").assertIsSelected()
        compose.onNodeWithTag("choice-Talkative").performClick()
        assertEquals(Talk.TALKATIVE, talk)
        compose.onNodeWithTag("row-Memory").performScrollTo().performClick()
        compose.onNodeWithText("Forget").performScrollTo().performClick()
        assertEquals(null, forgotten)
        compose.onNodeWithText("Keep").assertExists()
        compose.onNodeWithText("Keep").performClick()
        assertEquals(null, forgotten)
    }
}
