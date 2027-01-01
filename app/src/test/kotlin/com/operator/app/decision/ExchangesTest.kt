package com.operator.app.decision

import com.operator.app.audio.Cues
import com.operator.app.backend.AskResponse
import com.operator.app.backend.DecideResponse
import com.operator.app.backend.LookResponse
import com.operator.app.backend.OperatorBackend
import com.operator.app.backend.TranscribeResponse
import com.operator.app.tools.CalendarEvent
import com.operator.app.tools.CalendarReader
import com.operator.app.tools.LocalTools
import com.operator.app.tools.Reminders
import com.operator.core.conversation.ConversationTracker
import com.operator.core.conversation.Turn
import com.operator.core.glasses.GlassesProvider
import com.operator.core.glasses.NoGlassesProvider
import com.operator.core.glasses.PhotoResult
import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel
import com.operator.core.transcription.RollingTranscript
import java.io.File
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The phone's half of every scripted exchange: who, if anyone, each line is for. The other half is in the backend. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExchangesTest {
    @Test
    fun `every scripted exchange goes where it should`() {
        val all = Exchange.all()
        assertTrue("${all.size}", all.size >= 60)
        val wrong = all.mapNotNull { e ->
            var got = ""
            runTest { got = play(e) }
            if (got == e.phone) null else "${e.script}: wanted ${e.phone}, got $got"
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    private suspend fun TestScope.play(e: Exchange): String {
        val start = Instant.parse("2026-09-24T19:10:00Z").toEpochMilli()
        val now = { start + currentTime }
        var did = "SILENT"
        val backend = object : OperatorBackend {
            override val configured = true
            override suspend fun ask(prompt: String, tier: String?, sessionId: String?, mode: String?, wit: String?, transcript: List<String>): AskResponse = error("not asked")
            override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse = error("not asked")
            override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse {
                did = "ASK"
                return DecideResponse(shouldSpeak = true, response = "An answer.")
            }
            override suspend fun canLook() = true
            override suspend fun look(question: String, image: ByteArray, mimeType: String) = LookResponse("A red barn.")
        }
        val cues = object : Cues {
            override fun attention() { did = "CHIME" }
            override fun working() = Unit
            override fun failed() { did = "FAILED" }
        }
        val transcript = RollingTranscript(clock = now)
        val conversation = ConversationTracker()
        val reminders = Reminders(this, clock = now, load = { null }, save = {}, wake = {}, release = {}, announce = { true })
        val calendar = object : CalendarReader {
            override val allowed = true
            override suspend fun between(fromMillis: Long, toMillis: Long) = emptyList<CalendarEvent>()
        }
        val tools = LocalTools(reminders, clock = now, zone = { ZoneId.of("America/Chicago") }, quietFor = { true }, calendar = calendar)
        val glasses = object : GlassesProvider by NoGlassesProvider() { override suspend fun takePhoto() = PhotoResult.Taken(byteArrayOf(1)) }
        val looker = Looker(glasses, backend, this)
        fun finished() { conversation.onAnswering(); conversation.onOperatorFinished(now()) }
        val decision = DecisionController(
            backend, transcript, this, speak = { finished(); true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) },
            onAsked = conversation::expectReply, cues = cues, toKeep = tools::toKeep, changes = tools::changes,
            onPhone = { q, more, named -> tools.answer(q, more, named)?.also { did = "PHONE" } },
            look = { q, mode, muted, more -> looker.answer(q, mode, muted, more)?.also { did = "CAMERA" } }, onDropped = looker::stop,
        )
        val decider = AmbientDecider(transcript, this, { decision.request(it) }, { true }, conversation = conversation, ask = { decision.ask(it) }, onAddressed = { turn ->
            when (turn) {
                Turn.Attention -> cues.attention()
                Turn.Dismissed -> { did = "STOP"; decision.cancelQuestion(); if (conversation.tookBack) tools.undo() }
                else -> Unit
            }
        })
        decider.attend()
        runCurrent()
        e.lines.forEachIndexed { i, (wait, said) ->
            if (i > 0) advanceTimeBy(wait)
            did = "SILENT"
            val began = now()
            advanceTimeBy(700)
            transcript.add(said, atMillis = now(), startedAtMillis = began)
            runCurrent()
        }
        decider.attend(false)
        reminders.all().forEach { reminders.remove(it) }
        runCurrent()
        return did
    }
}

/** docs/eval/exchanges.txt, for the half of it that runs here. */
internal class Exchange(val area: String, val phone: String, val computer: String, val script: String) {
    /** How long after what came before, and what is said. */
    val lines: List<Pair<Long, String>> = script.split(" / ").map { raw ->
        val wait = Regex("""^\((?:(\d+)s|quick)\) """).find(raw)
        (wait?.let { it.groupValues[1].toLongOrNull()?.times(1_000) ?: 500L } ?: 2_000L) to raw.removePrefix(wait?.value.orEmpty())
    }

    companion object {
        fun all(): List<Exchange> {
            val folder = generateSequence(File(System.getenv("OPERATOR_REPO") ?: ".").absoluteFile) { it.parentFile }.map { File(it, "docs/eval/exchanges.txt") }.first { it.isFile }
            return folder.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { l -> l.split(" | ", limit = 4).map(String::trim).let { Exchange(it[0], it[1], it[2], it[3]) } }
        }
    }
}
