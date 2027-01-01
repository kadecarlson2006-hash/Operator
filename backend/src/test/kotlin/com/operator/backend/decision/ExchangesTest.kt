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
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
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

    private fun engine(memories: InMemoryMemoryStore) = ModelDecisionEngine(
        provider = OpenRouterProvider("k", MockEngine { respond("""{"model":"m","choices":[{"message":{"role":"assistant","content":${JsonPrimitive(rambling)}}}]}""", HttpStatusCode.OK, json) }),
        policy = ConversationPolicy(0, 100, 0, 1_000),
        prompts = PromptLibrary(Files.createTempDirectory("prompts").toFile().also { File(it, "operator-decision-v2.txt").writeText("decision stage") }),
        config = OperatorConfig(decisionModelId = "v/decide", searchQueryRewrite = false),
        retrieval = MemoryRetrievalEngine(memories, FakeEmbeddings()),
        webSearch = WebSearchOptions(maxResults = 3),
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
        val all = Exchange.all().filter { it.phone == "ASK" }
        val played = all.map { play(it) }
        System.getenv("OPERATOR_GOT")?.let { File(it, "computer.txt").writeText(played.joinToString("\n") { (got, _, left) -> "$got | $left" }) }
        val wrong = all.zip(played).mapNotNull { (e, result) ->
            val (got, said, left) = result
            val question = WakeWord.stripAddress(e.lines.last().second, WakeWord.DEFAULT_NAME)
            val limit = if (AsksForMore.judge(question)) 6 else 2
            when {
                got != e.computer -> "${e.script}: wanted ${e.computer}, got $got ($said)"
                left != e.onComputer -> "${e.script}: wanted ${e.onComputer}, got $left"
                got in setOf("MODEL", "SEARCH", "WEATHER") && (said.removePrefix("I've kept that memory. ").count { it == '.' } != limit || said.any { it in "*[]" }) -> "${e.script}: not fit to be said: $said"
                else -> null
            }
        }
        assertEquals(0, wrong.size, wrong.joinToString("\n"))
    }

    /** What it did, what it said, and what it left behind. What a model said is not in the last, for that is made up. */
    private fun play(e: Exchange): Triple<String, String, String> {
        var left = "-"
        // Said in one of several ways, chosen by chance.
        var stored = false
        var got = "NOTHING" to ""
        testApplication {
            val memories = InMemoryMemoryStore()
            application {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                routing { decisionRoutes(engine(memories), UsageTracker(), MemoryWriteEngine(memories, FakeEmbeddings())) }
            }
            val tracker = ConversationTracker()
            val conversation = mutableListOf<String>()
            val today = Instant.parse("2026-09-24T19:10:00Z").atZone(ZoneId.of("America/Chicago"))
            var now = today.toInstant().toEpochMilli()
            // As the phone counts them: what it answers by itself is missing from what the computer hears.
            var turns = 0L
            var wants: String? = null
            for ((wait, line) in e.lines) {
                now += wait
                val ear = line.startsWith(EAR)
                if (ear) tracker.nameHeard(now + 500)
                val turn = tracker.onHeard(line.removePrefix(EAR), now, now + 700, named = ear)
                now += 700
                if (turn !is Turn.Question) { got = "NOTHING" to ""; continue }
                val named = !turn.unnamed && !turn.byEar
                if (named) turns++
                val replyTo = wants.takeIf { turn.reply }
                wants = null
                // What the phone does by itself never gets here.
                if (LocalRequests.parse(turn.text, today) == null && CalendarQuestion.parse(turn.text, today.toLocalDate()) == null) {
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
                    if (reason == "MEMORY_KEPT") tracker.onKept(now)
                    conversation += listOf("Someone: ${turn.text}", "Operator: $said")
                }
                tracker.onAnswering()
                if (wants != null) tracker.expectReply()
                tracker.onOperatorFinished(now)
            }
            val told = "told=${got.second}".takeIf { got.first in setOf("MEMORY", "TOWN", "NAME") && !stored }
            left = (listOfNotNull(told) + memories.search(DEFAULT_USER_ID, MemorySearch()).map { "kept=${it.content}" }).joinToString("; ").ifEmpty { "-" }
        }
        return Triple(got.first, got.second, left)
    }
}

private const val EAR = "[ear] "

/** docs/eval/exchanges.txt, for the half of it that runs here. */
internal class Exchange(val area: String, val phone: String, val computer: String, val state: String, val script: String) {
    /** What is left afterwards on the phone, and on the computer. */
    val onPhone: String = state.split("; ").filterNot { it.startsWith("kept=") || it.startsWith("told=") }.joinToString("; ").ifEmpty { "-" }
    val onComputer: String = state.split("; ").filter { it.startsWith("kept=") || it.startsWith("told=") }.joinToString("; ").ifEmpty { "-" }

    /** How long after what came before, and what is said. */
    val lines: List<Pair<Long, String>> = script.split(" / ").map { raw ->
        val wait = Regex("""^\((?:(\d+)s|quick)\) """).find(raw)
        (wait?.let { it.groupValues[1].toLongOrNull()?.times(1_000) ?: 500L } ?: 2_000L) to raw.removePrefix(wait?.value.orEmpty())
    }

    companion object {
        private fun file(): File =
            generateSequence(File(System.getenv("OPERATOR_REPO") ?: ".").absoluteFile) { it.parentFile }.map { File(it, "docs/eval/exchanges.txt") }.first { it.isFile }

        /** How many the file says there are. */
        fun counted(): Int = file().readLines().first { it.startsWith("# count: ") }.removePrefix("# count: ").toInt()

        fun all(): List<Exchange> {
            return file().readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { l -> l.split(" | ", limit = 5).map(String::trim).let { Exchange(it[0], it[1], it[2], it[3], it[4]) } }
        }
    }
}
