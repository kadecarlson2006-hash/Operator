package com.operator.app

import android.Manifest
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.operator.app.audio.AudioRoutes
import com.operator.app.backend.Reach
import com.operator.app.tools.Reminder
import com.operator.core.audio.AudioRoute
import com.operator.core.audio.AudioRouteKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What the whole app does when the glasses come and go. They are pretended; everything that decides is real. */
@RunWith(AndroidJUnit4::class)
class GlassesPauseTest {
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.RECORD_AUDIO, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS,
    )

    @get:Rule(order = 1)
    val app = createAndroidComposeRule<MainActivity>()

    private val container get() = (app.activity.application as OperatorApplication).container
    private val glasses = AudioRoute(900, "Ray-Ban Meta", AudioRouteKind.BLUETOOTH_SCO, isSource = true, isSink = true, address = "00:11")

    private fun wear(on: Boolean) = app.runOnUiThread { listOfNotNull(glasses.takeIf { on }).let { container.audioRouteMonitor.pretend(AudioRoutes(inputs = it, outputs = it)) } }
    private fun wait(millis: Long = 10_000, until: () -> Boolean) = app.waitUntil(millis) { until() }

    @Test
    fun aRemarkBeingConsideredWhenStopIsPressedIsNotMade() = FakeComputer("By the way, it starts at eight.", seconds = 1).use { computer ->
        try {
            wear(true)
            app.runOnUiThread { container.useAddress(computer.address); container.prepareToStart(); assertTrue(container.glassesAudio.startListening()) }
            wait { container.locator.state.value.reach == Reach.CONNECTED }
            app.runOnUiThread { container.ambient.setEnabled(true); container.transcript.add("I wonder when the opera starts tonight.") }
            wait(2_000) { container.ambient.state.value.waiting }
            app.runOnUiThread { container.glassesAudio.stopListening() }
            Thread.sleep(5_000)
            assertEquals(0, computer.asked.count { it.first == "/decide" || it.first == "/tts/synthesize" })
        } finally {
            app.runOnUiThread {
                container.ambient.setEnabled(false)
                container.glassesAudio.stopListening()
                container.transcript.clear()
                container.audioRouteMonitor.pretend(null)
            }
        }
    }

    @Test
    fun neverMindAboutAnAnswerDoesNotCancelAReminder() = FakeComputer("Herman Melville wrote it.", seconds = 1).use { computer ->
        fun idle() = !container.voice.value.busy && !container.decision.state.value.answering
        try {
            // Nothing can really be heard through pretended glasses, and this is about what was said last.
            wear(false)
            app.runOnUiThread { container.useAddress(computer.address); container.prepareToStart(); assertTrue(container.glassesAudio.startListening()) }
            wait { container.locator.state.value.reach == Reach.CONNECTED }
            app.runOnUiThread { container.transcript.add("Hey Operator, remind me in an hour to call Dana.") }
            // Said, and a pause after it: what follows at once may be the rest of the same request.
            wait(20_000) { container.reminders.all().size == 1 && container.decision.state.value.spoken?.startsWith("I'll remind you") == true && idle() }
            Thread.sleep(3_000)
            app.runOnUiThread { container.transcript.add("Who wrote Moby Dick?") }
            wait(20_000) { container.decision.state.value.spoken == "Herman Melville wrote it." && idle() }
            Thread.sleep(1_000)
            app.runOnUiThread { container.transcript.add("Operator, no.") }
            Thread.sleep(3_000)
            assertEquals("not what the no was to", 1, container.reminders.all().size)
            wait(20_000) { idle() }
            app.runOnUiThread { container.transcript.add("Operator, remind me in an hour to eat.") }
            wait(20_000) { container.reminders.all().size == 2 && container.decision.state.value.spoken?.startsWith("I'll remind you") == true && idle() }
            Thread.sleep(2_000)
            app.runOnUiThread { container.transcript.add("Operator, no.") }
            wait(20_000) { container.reminders.all().size == 1 }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("${container.decision.state.value.let { listOf(it.spoken, it.error, it.answering, it.asked) }} ${container.voice.value.phase} ${container.voice.value.error} ${container.transcript.entries()} ${container.reminders.all()} ${container.listen.state.value} ${computer.asked.map { it.first }}", e)
        } finally {
            app.runOnUiThread {
                container.reminders.all().forEach { container.reminders.remove(it) }
                container.glassesAudio.stopListening()
                container.transcript.clear()
                container.audioRouteMonitor.pretend(null)
            }
        }
    }

    @Test
    fun nothingUnaskedOnThePhoneAndNothingAtAllWhileTheGlassesAreAway() = FakeComputer("It starts at seven.", seconds = 1).use { computer ->
        fun decisions() = computer.asked.count { it.first == "/decide" }
        try {
            wear(false)
            app.runOnUiThread { container.useAddress(computer.address); container.prepareToStart(); assertTrue(container.glassesAudio.startListening()) }
            wait { container.locator.state.value.reach == Reach.CONNECTED }

            app.runOnUiThread { container.ambient.setEnabled(true); container.transcript.add("I wonder when the game starts tonight.") }
            Thread.sleep(6_000)
            assertEquals("nothing unasked while it would come out of the phone", 0, decisions())

            wear(true)
            app.runOnUiThread { container.transcript.add("Somebody must know when it starts.") }
            wait(15_000) { decisions() == 1 }

            // Gone for a moment, as when Android moves the voice link.
            app.runOnUiThread { container.transcript.add("My cousin moved to Tulsa.") }
            wear(false)
            wait(2_000) { container.glassesAway.value }
            wear(true)
            wait(2_000) { !container.glassesAway.value }
            Thread.sleep(1_500)
            assertTrue("kept over a short gap", container.transcript.entries().any { "Tulsa" in it.text })

            // A question being answered when that happens still gets its answer.
            val asked = decisions()
            val thinking = java.util.concurrent.CountDownLatch(1).also { computer.thinking = it }
            app.runOnUiThread { container.transcript.add("Hey Operator, who painted the Mona Lisa?") }
            wait(15_000) { decisions() > asked }
            wear(false)
            wait(2_000) { container.glassesAway.value }
            // Counted only now, with the answer still to come, so that nothing said before can pass for it.
            val spoken = computer.asked.count { it.first == "/tts/synthesize" }
            computer.thinking = null
            thinking.countDown()
            wear(true)
            wait(15_000) { computer.asked.count { it.first == "/tts/synthesize" } > spoken }

            wear(false)
            wait(2_000) { container.glassesAway.value }
            wait(5_000) { container.transcript.entries().isEmpty() }
            assertFalse("the microphone is closed", container.listen.state.value.listening)
            assertTrue("the session is not over", container.glassesAudio.session.value)
            val before = decisions()
            app.runOnUiThread { container.transcript.add("Hey Operator, who wrote Moby Dick?") }

            // A timer waits for them too, and then is only shown, because the phone is not private.
            val timer = Reminder(System.currentTimeMillis() - 1, "Your test timer is done.")
            app.runOnUiThread { container.reminders.add(timer); container.reminders.check() }
            wait { container.reminders.all().contains(timer) }
            Thread.sleep(2_000)
            assertEquals("nothing is asked while waiting", before, decisions())
            assertTrue("still to be said", container.reminders.all().contains(timer))

            app.runOnUiThread { container.carryOnWithPhone() }
            val until = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < until) { assertFalse("said to the room", container.cues.speaking.value); Thread.sleep(50) }
            assertFalse("shown, and so done with", container.reminders.all().contains(timer))
        } finally {
            app.runOnUiThread {
                container.ambient.setEnabled(false)
                container.glassesAudio.stopListening()
                container.transcript.clear()
                container.audioRouteMonitor.pretend(null)
            }
        }
    }
}
