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
import kotlinx.coroutines.delay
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
        assertEquals("none may be lost unseen", Exchange.counted(), all.size)
        assertTrue("nor all of them", Exchange.counted() >= 180)
        val got = all.map { e -> var got = ""; runTest { got = play(e) }; got }
        // For writing the expectations of new ones down, which are then to be read and not only copied.
        System.getenv("OPERATOR_GOT")?.let { File(it, "phone.txt").writeText(got.joinToString("\n")) }
        val wrong = all.zip(got).mapNotNull { (e, got) ->
            val wanted = "${e.phone} | ${e.onPhone}"
            if (got == wanted) null else "${e.script} => wanted $wanted => got $got"
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    private val replies = Exchange.file("exchange-replies.txt").readLines().filter { it.isNotBlank() }.associate { l -> l.split(" | ", limit = 3).let { it[2] to (it[0] to it[1]) } }

    private suspend fun TestScope.play(e: Exchange): String {
        val start = Instant.parse("2026-09-24T19:10:00Z").toEpochMilli()
        val now = { start + currentTime }
        var did = "SILENT"
        var sent: String? = null
        var says: String? = null
        var photos = 0
        var lastSpoken: String? = null
        var speaking = false
        var ringing = false
        var heard = ""
        var computerSaid: String? = null
        val backend = object : OperatorBackend {
            override val configured = true
            override suspend fun ask(prompt: String, tier: String?, sessionId: String?, mode: String?, wit: String?, transcript: List<String>): AskResponse = error("not asked")
            override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse = error("not asked")
            override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse {
                did = "ASK"
                sent = "sent=$question" + (if (named) "" else "; no name") + (if (conversation.isEmpty()) "" else "; context=${conversation.size}") + (if (!named && transcript.size > 1) "; room=${transcript.size}" else "")
                val at = heard
                // About as long as a real one, so that what is said meanwhile is said meanwhile.
                delay(1_500)
                // What the computer's own half of these really says.
                val (reason, text) = replies[at] ?: error("the computer was never asked this")
                if (reason == "MODEL") return DecideResponse(shouldSpeak = true, response = if (text == "-") ANSWER else "$text $ANSWER".also { computerSaid = it })
                computerSaid = text.takeIf { it != "-" }
                return DecideResponse(shouldSpeak = computerSaid != null, response = computerSaid, reasonCode = reason, expectsReply = reason == "WHICH_TOWN")
            }
            override suspend fun canLook() = true
            override suspend fun look(question: String, image: ByteArray, mimeType: String) = LookResponse("A red barn.")
        }
        val cues = object : Cues {
            override fun attention() { did = "CHIME" }
            override fun working() = Unit
            override fun failed() { did = "FAILED"; lastSpoken = null }
            override fun dismissed() { lastSpoken = null }
        }
        val transcript = RollingTranscript(clock = now)
        val conversation = ConversationTracker()
        val reminders = Reminders(this, clock = now, load = { null }, save = {}, wake = {}, release = {}, announce = { true })
        val calendar = object : CalendarReader {
            override val allowed = true
            override suspend fun between(fromMillis: Long, toMillis: Long) = emptyList<CalendarEvent>()
        }
        val tools = LocalTools(reminders, clock = now, zone = { ZoneId.of("America/Chicago") }, quietFor = { true }, calendar = calendar, lastSaid = { lastSpoken }, stopRinging = { ringing.also { ringing = false } })
        val glasses = object : GlassesProvider by NoGlassesProvider() { override suspend fun takePhoto(): PhotoResult { photos++; return PhotoResult.Taken(byteArrayOf(1)) } }
        val looker = Looker(glasses, backend, this)
        fun finished() { conversation.onAnswering(); conversation.onOperatorFinished(now()) }
        val decision = DecisionController(
            backend, transcript, this, speak = { lastSpoken = it; if (it != ANSWER && it != computerSaid) says = it; if (it == LocalTools.TOGETHER || it == LocalTools.NAME_FIRST && did == "SILENT") did = "NAME"; finished(); true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) },
            onAsked = conversation::expectReply, onKept = { conversation.onKept(now()); tools.somethingElseKept() }, cues = cues, changes = tools::changes,
            onPhone = { q, more, named -> tools.respond(q, more, named)?.also { did = if (it.text == LocalTools.NAME_FIRST || it.text == LocalTools.WITH_NAME) "NAME" else "PHONE" } },
            look = { q, mode, muted, more -> looker.answer(q, mode, muted, more)?.also { did = if (photos > 0) "CAMERA" else "PHONE" } }, onDropped = looker::stop, onNotMeant = conversation::wasNotForUs, clock = now,
            // Nothing is done or said while somebody is still talking, and a pause this short is not noticed as one.
            awaitQuiet = { delay(600); while (speaking) delay(50) },
        )
        val decider = AmbientDecider(transcript, this, { decision.request(it) }, { true }, conversation = conversation, ask = { decision.ask(it) }, onAddressed = { turn ->
            when (turn) {
                Turn.Attention -> cues.attention()
                Turn.Dismissed -> { did = "STOP"; val idle = !decision.state.value.answering; val done = decision.cancelQuestion(); says = tools.dismissed(conversation.byName, done && conversation.tookBack || idle && conversation.saidCancel, conversation.saidCancel).said ?: LocalTools.STILL_SET.takeIf { conversation.wantedBack && tools.stillSet() }; lastSpoken = says; if (says != null) finished() }
                else -> Unit
            }
        })
        decider.attend()
        runCurrent()
        e.lines.forEachIndexed { i, (wait, raw) ->
            val said = raw.removePrefix(RINGS)
            // After the answer to the one before, unless it is said at once.
            if (i > 0 && wait >= 1_000) { var left = 100; while (decision.state.value.answering && left-- > 0) advanceTimeBy(100) }
            if (i > 0) advanceTimeBy(wait)
            did = "SILENT"
            sent = null
            says = null
            photos = 0
            val began = now()
            if (raw.startsWith(RINGS)) ringing = true
            speaking = true
            advanceTimeBy(700)
            heard = e.upTo(i)
            val ear = said.startsWith(EAR)
            // The phone takes something in it for the name, hears a pause, and says to go ahead.
            if (ear) { conversation.nameHeard(now()); cues.attention(); advanceTimeBy(500) }
            transcript.add(said.removePrefix(EAR), named = ear, atMillis = now(), startedAtMillis = began)
            speaking = false
            runCurrent()
        }
        advanceTimeBy(2_500)
        val set = reminders.all().map { "set=${it.kind.name.lowercase()} ${DUE.format(Instant.ofEpochMilli(it.atMillis).atZone(ZoneId.of("America/Chicago")))} ${it.line}" }
        val state = listOfNotNull(sent, says?.let { "says=$it" }, "ringing".takeIf { ringing }) + set + listOfNotNull("photos=$photos".takeIf { photos > 0 })
        decider.attend(false)
        reminders.all().forEach { reminders.remove(it) }
        runCurrent()
        // It was told a moment ago, and is not told again.
        if (did == "NAME" && says == null) did = "SILENT"
        return "$did | ${state.joinToString("; ").ifEmpty { "-" }}"
    }
}

private const val EAR = "[ear] "
/** An alarm starts ringing just before this is said. */
private const val RINGS = "[rings] "
private val DUE = java.time.format.DateTimeFormatter.ofPattern("EEE h:mm a", java.util.Locale.US)
private const val ANSWER = "An answer."

/** docs/eval/exchanges.txt, for the half of it that runs here. */
internal class Exchange(val area: String, val phone: String, val computer: String, val state: String, val script: String) {
    /** What is left afterwards on the phone, and on the computer. */
    val onPhone: String = state.split("; ").filterNot(::there).joinToString("; ").ifEmpty { "-" }
    val onComputer: String = state.split("; ").filter(::there).joinToString("; ").ifEmpty { "-" }

    /** How long after what came before, and what is said. */
    val lines: List<Pair<Long, String>> = script.split(" / ").map { raw ->
        val wait = Regex("""^\((?:(\d+)s|quick)\) """).find(raw)
        (wait?.let { it.groupValues[1].toLongOrNull()?.times(1_000) ?: 500L } ?: 2_000L) to raw.removePrefix(wait?.value.orEmpty())
    }

    /** Everything said up to and with line [i], which is what the computer's replies are kept by. */
    fun upTo(i: Int): String = script.split(" / ").take(i + 1).joinToString(" / ")

    companion object {
        /** What the phone is not there to see: what was told, what is kept, and what the model was given. */
        private val THERE = listOf("kept=", "told=", "asked=", "for=", "shown=")
        private fun there(part: String) = THERE.any { part.startsWith(it) }
        fun file(name: String = "exchanges.txt"): File =
            generateSequence(File(System.getenv("OPERATOR_REPO") ?: ".").absoluteFile) { it.parentFile }.map { File(it, "docs/eval/$name") }.first { it.isFile }

        /** How many the file says there are. */
        fun counted(): Int = file().readLines().first { it.startsWith("# count: ") }.removePrefix("# count: ").toInt()

        fun all(): List<Exchange> {
            return file().readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { l -> l.split(" | ", limit = 5).map(String::trim).let { Exchange(it[0], it[1], it[2], it[3], it[4]) } }
        }
    }
}
