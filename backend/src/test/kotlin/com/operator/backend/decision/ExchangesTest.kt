package com.operator.backend.decision

import com.operator.backend.ai.OpenRouterProvider
import com.operator.backend.ai.PromptLibrary
import com.operator.backend.ai.WebSearchOptions
import com.operator.backend.memory.FakeEmbeddings
import com.operator.backend.memory.InMemoryMemoryStore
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
        val wrong = Exchange.all().filter { it.phone == "ASK" }.mapNotNull { e ->
            val (got, said) = play(e)
            val question = WakeWord.stripAddress(e.lines.last().second, WakeWord.DEFAULT_NAME)
            val limit = if (AsksForMore.judge(question)) AsksForMore.SENTENCES_WHEN_ASKED else AsksForMore.SENTENCES
            when {
                got != e.computer -> "${e.script}: wanted ${e.computer}, got $got ($said)"
                got in setOf("MODEL", "SEARCH", "WEATHER") && (said.removePrefix("I've kept that memory. ").count { it == '.' } != limit || said.any { it in "*[]" }) -> "${e.script}: not fit to be said: $said"
                else -> null
            }
        }
        assertEquals(0, wrong.size, wrong.joinToString("\n"))
    }

    private fun play(e: Exchange): Pair<String, String> {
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
            for ((wait, line) in e.lines) {
                now += wait
                val ear = line.startsWith(EAR)
                if (ear) tracker.nameHeard(now + 500)
                val turn = tracker.onHeard(line.removePrefix(EAR), now, now + 700, named = ear)
                now += 700
                if (turn !is Turn.Question) { got = "NOTHING" to ""; continue }
                val named = !turn.unnamed && !turn.byEar
                if (named) turns++
                // What the phone does by itself never gets here.
                if (LocalRequests.parse(turn.text, today) == null && CalendarQuestion.parse(turn.text, today.toLocalDate()) == null) {
                    val reply = client.post("/decide") {
                        contentType(ContentType.Application.Json)
                        setBody(buildJsonObject {
                            put("trigger", "DIRECT_ADDRESS"); put("mode", "STANDBY"); put("question", turn.text); put("named", named); put("turn", turns); put("timeZone", "America/Chicago")
                            put("transcript", JsonArray(listOf(JsonPrimitive("Someone: $line")))); put("conversation", JsonArray(conversation.map(::JsonPrimitive)))
                        }.toString())
                    }.bodyAsText().let { Json.parseToJsonElement(it).jsonObject }
                    fun text(key: String) = reply[key]?.jsonPrimitive?.contentOrNull
                    val said = text("response").orEmpty()
                    val reason = text("reasonCode").orEmpty()
                    got = when {
                        said == MemoryVoice.NAME_FIRST -> "NAME"
                        reason.startsWith("MEMORY_") -> "MEMORY"
                        reason == ModelDecisionEngine.WHICH_TOWN -> "TOWN"
                        text("liveSource") != null -> "WEATHER"
                        reply["searched"]?.jsonPrimitive?.booleanOrNull == true -> "SEARCH"
                        reply["modelCalled"]?.jsonPrimitive?.booleanOrNull == true -> "MODEL"
                        else -> "SILENT"
                    } to said
                    conversation += listOf("Someone: ${turn.text}", "Operator: $said")
                }
                tracker.onAnswering()
                tracker.onOperatorFinished(now)
            }
        }
        return got
    }
}

private const val EAR = "[ear] "

/** docs/eval/exchanges.txt, for the half of it that runs here. */
internal class Exchange(val area: String, val phone: String, val computer: String, val state: String, val script: String) {
    /** How long after what came before, and what is said. */
    val lines: List<Pair<Long, String>> = script.split(" / ").map { raw ->
        val wait = Regex("""^\((?:(\d+)s|quick)\) """).find(raw)
        (wait?.let { it.groupValues[1].toLongOrNull()?.times(1_000) ?: 500L } ?: 2_000L) to raw.removePrefix(wait?.value.orEmpty())
    }

    companion object {
        fun all(): List<Exchange> {
            val folder = generateSequence(File(System.getenv("OPERATOR_REPO") ?: ".").absoluteFile) { it.parentFile }.map { File(it, "docs/eval/exchanges.txt") }.first { it.isFile }
            return folder.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { l -> l.split(" | ", limit = 5).map(String::trim).let { Exchange(it[0], it[1], it[2], it[3], it[4]) } }
        }
    }
}
