package com.operator.backend.decision

import com.operator.backend.ai.OpenRouterProvider
import com.operator.backend.ai.PromptLibrary
import com.operator.backend.ai.WebSearchOptions
import com.operator.backend.memory.FakeEmbeddings
import com.operator.backend.memory.InMemoryMemoryStore
import com.operator.backend.memory.MemorySearch
import com.operator.backend.memory.DEFAULT_USER_ID
import com.operator.backend.memory.MemoryRetrievalEngine
import com.operator.backend.memory.MemoryVoice
import com.operator.backend.memory.MemoryWriteEngine
import com.operator.backend.usage.UsageTracker
import com.operator.backend.weather.Places
import com.operator.backend.weather.WeatherService
import com.operator.core.conversation.Turns
import com.operator.core.config.OperatorConfig
import com.operator.core.conversation.ConversationTracker
import com.operator.core.conversation.Turn
import com.operator.core.decision.AsksForMore
import com.operator.core.decision.ConversationPolicy
import com.operator.core.tools.CalendarQuestion
import com.operator.core.tools.LocalRequests
import com.operator.core.wake.WakeWord
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import java.io.File
import java.nio.file.Files
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * The computer's half of every scripted exchange, through the real route, with a recorded model and
 * forecast. What a live model would say is not judged here: nothing recorded can show that.
 */
class ExchangesTest {
    private val json = headersOf("Content-Type", "application/json")

    /** As bad as a model gets: marked up, and far too long. */
    private val rambling = """{"shouldSpeak":true,"category":"DIRECT_REQUEST","confidence":0.9,"relevance":1,"response":"**First** thing [1]. Second *thing*. Third thing. Fourth thing. Fifth thing. Sixth thing. Seventh thing."}"""

    private fun engine(memories: InMemoryMemoryStore, clock: () -> Long, given: (String) -> Unit) = ModelDecisionEngine(
        provider = OpenRouterProvider("k", MockEngine { request -> given((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()); respond("""{"model":"m","choices":[{"message":{"role":"assistant","content":${JsonPrimitive(rambling)}}}]}""", HttpStatusCode.OK, json) }),
        policy = ConversationPolicy(0, 100, 0, 1_000),
        prompts = PromptLibrary(Files.createTempDirectory("prompts").toFile().also { File(it, "operator-decision-v2.txt").writeText("decision stage") }),
        config = OperatorConfig(decisionModelId = "v/decide", searchQueryRewrite = false),
        retrieval = MemoryRetrievalEngine(memories, FakeEmbeddings()),
        webSearch = WebSearchOptions(maxResults = 3),
        clock = clock,
        zone = ZoneId.of("America/Chicago"),
        weather = WeatherService(home = Places.town("Salina, Kansas"), engine = MockEngine { request ->
            val url = request.url.toString()
            respond(
                when {
                    "/alerts/" in url -> """{"features":[]}"""
                    "/points/" in url -> """{"properties":{"gridId":"ICT","gridX":1,"gridY":2,"timeZone":"America/Chicago"}}"""
                    else -> """{"properties":{"periods":[{"startTime":"2020-01-01T00:00:00Z","endTime":"2099-01-01T00:00:00Z","temperature":79,"shortForecast":"Showers"}]}}"""
                },
                HttpStatusCode.OK, json,
            )
        }),
    )

    @Test
    fun `every scripted exchange is answered from where it should be`() {
        assertEquals(Exchange.counted(), Exchange.all().size, "none may be lost unseen")
        assertTrue(Exchange.counted() >= 180, "nor all of them")
        val replies = sortedMapOf<String, String>()
        val everything = Exchange.all().map { it to play(it, replies) }
        val (all, played) = everything.filter { (e, _) -> e.phone == "ASK" }.unzip()
        System.getenv("OPERATOR_GOT")?.let { File(it, "replies.txt").writeText(replies.entries.joinToString("\n", postfix = "\n") { (said, reply) -> "$reply | $said" }) }
        System.getenv("OPERATOR_GOT")?.let { File(it, "computer.txt").writeText(played.joinToString("\n") { "${it.got} | ${it.left}" }) }
        val wrong = all.zip(played).mapNotNull { (e, result) ->
            val (got, said, left, sent) = result
            val question = WakeWord.stripAddress(e.lines.last().second, WakeWord.DEFAULT_NAME)
            val limit = if (AsksForMore.judge(question)) 6 else 2
            when {
                got != e.computer -> "${e.script}: wanted ${e.computer}, got $got ($said)"
                "sent=$sent" !in e.state.split("; ") -> "${e.script}: the phone sends something else than $sent"
                left != e.onComputer -> "${e.script}: wanted ${e.onComputer}, got $left"
                got in setOf("MODEL", "SEARCH", "WEATHER") && (said.removePrefix("$KEPT ").removePrefix("$DROPPED ").count { it == '.' } != limit || said.any { it in "*[]" }) -> "${e.script}: not fit to be said: $said"
                else -> null
            }
        }
        assertEquals(0, wrong.size, wrong.joinToString("\n"))
        // What the phone's half answers itself with, so that it cannot be tested against replies that are never given.
        assertEquals(replies.map { (said, reply) -> "$reply | $said" }.joinToString("\n"), Exchange.file("exchange-replies.txt").readText().replace("\r\n", "\n").trimEnd(), "docs/eval/exchange-replies.txt is out of date")
    }

    /** What it did, what it said, and what it left behind. What a model said is not in the last, for that is made up. */
    private fun play(e: Exchange, replies: MutableMap<String, String>): Played {
        var left = "-"
        // Said in one of several ways, chosen by chance.
        var stored = false
        var got = "NOTHING" to ""
        var given: String? = null
        var sent = ""
        testApplication {
            var now = 0L
            val memories = InMemoryMemoryStore(object : Clock() {
                override fun getZone(): ZoneId = ZoneId.of("UTC")
                override fun withZone(zone: ZoneId) = this
                override fun instant(): Instant = Instant.ofEpochMilli(now)
            })
            val today = Instant.parse("2026-09-24T19:10:00Z").atZone(ZoneId.of("America/Chicago"))
            now = today.toInstant().toEpochMilli()
            application {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                routing { decisionRoutes(engine(memories, { now }) { given = it }, UsageTracker(), MemoryWriteEngine(memories, FakeEmbeddings()), clock = { now }) }
            }
            val tracker = ConversationTracker()
            val conversation = mutableListOf<String>()
            // As the phone counts them: what it answers by itself is missing from what the computer hears.
            var turns = 0L
            var wants: String? = null
            for ((i, said) in e.lines.withIndex()) {
                val wait = said.first
                val line = said.second.removePrefix(RINGS)
                now += wait
                val ear = line.startsWith(EAR)
                if (ear) tracker.nameHeard(now + 500)
                val turn = tracker.onHeard(line.removePrefix(EAR), now, now + 700, named = ear)
                now += 700
                if (turn !is Turn.Question) { got = "NOTHING" to ""; continue }
                val named = !turn.unnamed && !turn.byEar
                // The phone drops these before they are sent, and goes on listening.
                if (!named && ConversationTracker.onlyForThePhone(turn.text)) { tracker.wasNotForUs(); got = "NOTHING" to ""; continue }
                // To this the phone says that it did not catch the name, which counts as something said.
                if (turn.byEar && !ConversationTracker.soundsLikeARequest(turn.text)) { turns++; got = "NOTHING" to ""; continue }
                // Gone on with before an answer could start, and then asked again whole.
                if (e.lines.getOrNull(i + 1)?.first?.let { it < 1_000 } == true) continue
                given = null
                sent = turn.text
                if (named) turns += Turns.TONE
                var kept = false
                val replyTo = wants.takeIf { turn.reply }
                wants = null
                // What the phone does by itself never gets here, and it stops what is ringing by itself.
                if (!(named && said.second.startsWith(RINGS)) && LocalRequests.parse(turn.text, today) == null && CalendarQuestion.parse(turn.text, today.toLocalDate()) == null) {
                    val reply = client.post("/decide") {
                        contentType(ContentType.Application.Json)
                        setBody(buildJsonObject {
                            put("trigger", "DIRECT_ADDRESS"); put("mode", "STANDBY"); put("question", turn.text); put("named", named); put("turn", turns); put("replyTo", replyTo); put("timeZone", "America/Chicago")
                            put("transcript", JsonArray(listOf(JsonPrimitive("Someone: $line")))); put("conversation", JsonArray(conversation.map(::JsonPrimitive)))
                        }.toString())
                    }.bodyAsText().let { Json.parseToJsonElement(it).jsonObject }
                    fun text(key: String) = reply[key]?.jsonPrimitive?.contentOrNull
                    val said = text("response").orEmpty()
                    val reason = text("reasonCode").orEmpty()
                    if (reason == "NAME_FIRST" || reason == "NOT_A_REPLY" || reason == ModelDecisionEngine.WHICH_TOWN || reason.startsWith("MEMORY_")) {
                        // Which of the four it is goes by chance.
                        replies[e.upTo(i)] = "$reason | ${MemoryWriteEngine.CONFIRMATIONS.firstOrNull(said::startsWith)?.let { "Stored." + said.removePrefix(it) } ?: said.ifEmpty { "-" }}"
                    } else replies[e.upTo(i)] = "MODEL | ${listOf(KEPT, DROPPED).firstOrNull(said::startsWith) ?: "-"}"
                    check(!reason.startsWith("MEMORY_") || reply["forUser"]?.jsonPrimitive?.booleanOrNull == true) { "${e.script}: not marked as the user's" }
                    stored = said in MemoryWriteEngine.CONFIRMATIONS
                    wants = reason.takeIf { reply["expectsReply"]?.jsonPrimitive?.booleanOrNull == true }
                    got = when {
                        said == MemoryVoice.NAME_FIRST -> "NAME"
                        reason.startsWith("MEMORY_") -> "MEMORY"
                        reason == ModelDecisionEngine.WHICH_TOWN -> "TOWN"
                        text("liveSource") != null -> "WEATHER"
                        reply["searched"]?.jsonPrimitive?.booleanOrNull == true -> "SEARCH"
                        reply["modelCalled"]?.jsonPrimitive?.booleanOrNull == true -> "MODEL"
                        else -> "SILENT"
                    } to said
                    kept = reason == "MEMORY_KEPT"
                    conversation += listOf("Someone: ${turn.text}", "Operator: $said")
                } else turns += Turns.SPOKE
                // In this order, as the phone does.
                tracker.onAnswering()
                if (kept) tracker.onKept(now)
                if (wants != null) tracker.expectReply()
                tracker.onOperatorFinished(now)
            }
            val told = "told=${got.second}".takeIf { got.first in setOf("MEMORY", "TOWN", "NAME") && !stored } ?: listOf(KEPT, DROPPED).firstOrNull { got.second.startsWith(it) }?.let { "told=$it" }
            val seen = given?.let { Json.parseToJsonElement(it).jsonObject["messages"]!!.jsonArray.map { m -> m.jsonObject["content"]!!.jsonPrimitive.content } }
            val asked = seen?.last()?.let { if (HEADING in it) it.substringAfter(HEADING).lineSequence().first() else it.trim() }
            val town = seen?.first()?.let { Regex("""forecast for (.+?)\. It is""").find(it)?.groupValues?.get(1) }
            // With its own question the model gets only what it needs.
            val given = listOfNotNull(asked?.takeIf { it != sent }?.let { "asked=$it" }, town?.let { "for=$it" }) +
                memories.search(DEFAULT_USER_ID, MemorySearch()).filter { it.content.trimEnd('.').lowercase() in seen.orEmpty().joinToString("\n").lowercase() }.map { "shown=${it.content}" }
            left = (given + listOfNotNull(told) + memories.search(DEFAULT_USER_ID, MemorySearch()).map { "kept=${it.content}" }).joinToString("; ").ifEmpty { "-" }
        }
        return Played(got.first, got.second, left, sent)
    }
}

private const val EAR = "[ear] "
/** An alarm starts ringing just before this is said. */
private const val RINGS = "[rings] "
private const val KEPT = "I've kept that memory."
private const val DROPPED = "I've dropped that memory."
private const val HEADING = "What was said to you:\n"

private data class Played(val got: String, val said: String, val left: String, val sent: String)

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
