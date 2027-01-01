package com.operator.app

import com.operator.app.backend.AskResponse
import com.operator.app.backend.BackendException
import com.operator.app.backend.DecideResponse
import com.operator.app.backend.FeedbackResponse
import com.operator.app.backend.OperatorBackend
import com.operator.app.backend.TranscribeResponse
import com.operator.app.decision.DecisionController
import com.operator.app.tools.CalendarEvent
import com.operator.app.tools.CalendarReader
import com.operator.app.tools.LocalTools
import com.operator.app.tools.Reminders
import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel
import com.operator.core.transcription.RollingTranscript
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

/** The phone's own log, when the computer answers and when it fails and quotes what was said (F-242). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class NothingSaidIsLoggedOnThePhoneTest {
    private val marker = "zanzibar"

    private inner class Computer(private val fails: Boolean) : OperatorBackend {
        override val configured = true
        private fun refuse(): Nothing = throw BackendException("Deciding failed: $marker")
        override suspend fun ask(prompt: String, tier: String?, sessionId: String?, mode: String?, wit: String?, transcript: List<String>): AskResponse = refuse()
        override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse = refuse()
        override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse =
            if (fails) refuse() else DecideResponse(shouldSpeak = true, response = "About $marker.", notice = marker)
        override suspend fun noticeHeard(): Unit = refuse()
        override suspend fun sendFeedback(comment: String, verdict: String, trigger: String, confidence: Float, relevance: Float, category: String?, sessionId: String?): FeedbackResponse = refuse()
    }

    private val calendar = object : CalendarReader {
        override val allowed = true
        override suspend fun between(fromMillis: Long, toMillis: Long) = listOf(CalendarEvent(marker, fromMillis + 60_000, fromMillis + 120_000))
    }

    @Test
    fun `nothing said reaches the log`() = runTest {
        ShadowLog.clear()
        for (fails in listOf(false, true)) {
            val tools = LocalTools(Reminders(this, clock = { currentTime }, load = { null }, save = {}, announce = { true }), clock = { currentTime }, calendar = calendar)
            val c = DecisionController(
                Computer(fails), RollingTranscript(), this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) },
                onPhone = tools::respond, sayOnPhone = { true },
            )
            for (question in listOf("tell me about $marker", "what's on my calendar today", "remind me to call $marker tomorrow at five", "cancel the reminder")) {
                c.ask(question)
                advanceUntilIdle()
                c.sendFeedback("WRONG")
                advanceUntilIdle()
            }
        }
        val log = ShadowLog.getLogs().map { "${it.tag}: ${it.msg} ${it.throwable?.stackTraceToString().orEmpty()}" }
        assertTrue("the test has to see the log: $log", log.any { "Decision failed" in it } && log.any { "Feedback not recorded" in it })
        assertEquals(emptyList<String>(), log.filter { marker in it })
    }
}
