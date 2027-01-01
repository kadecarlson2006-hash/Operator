package com.operator.backend.weather

import com.operator.backend.ai.OpenRouterProvider
import com.operator.backend.ai.PromptLibrary
import com.operator.backend.ai.WebSearchOptions
import com.operator.backend.decision.ModelDecisionEngine
import com.operator.core.config.OperatorConfig
import com.operator.core.decision.ConversationPolicy
import com.operator.core.decision.DecisionRequest
import com.operator.core.decision.DecisionTrigger
import com.operator.core.model.OperatorMode
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive

/**
 * The reviewer's list, docs/eval/weather-sentences.tsv, through everything that decides where a weather
 * answer comes from. HOME has to be the forecast for home; SEARCH may be no forecast at all; a TOWN may be
 * its own forecast and no other, and not even that from the homes its note names.
 */
class WeatherSentencesTest {
    private class Sentence(val before: String, val question: String, val wanted: String, val note: String)

    private val sentences = generateSequence(File(System.getenv("OPERATOR_REPO") ?: ".").absoluteFile) { it.parentFile }.map { File(it, "docs/eval/weather-sentences.tsv") }.first { it.isFile }
        .readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            val (said, wanted, note) = line.split('\t') + ""
            val lines = said.split(" || ")
            Sentence(lines.dropLast(1).joinToString("\n"), lines.last(), wanted, note)
        }

    private val json = headersOf("Content-Type", "application/json")

    private fun from(home: Town?): List<String> = runBlocking {
        var sent = ""
        val engine = ModelDecisionEngine(
            provider = OpenRouterProvider("k", MockEngine { request ->
                sent = (request.body as TextContent).text
                respond("""{"model":"m","choices":[{"message":{"role":"assistant","content":${JsonPrimitive("""{"shouldSpeak":true,"category":"DIRECT_REQUEST","response":"Yes."}""")}}}]}""", HttpStatusCode.OK, json)
            }),
            policy = ConversationPolicy(0, 10_000, 0, 10_000),
            prompts = PromptLibrary(Files.createTempDirectory("prompts").toFile().also { File(it, "operator-decision-v2.txt").writeText("decision stage") }),
            config = OperatorConfig(decisionModelId = "v/decide", searchQueryRewrite = false),
            webSearch = WebSearchOptions(maxResults = 3),
            weather = WeatherService(home = home, engine = MockEngine { request ->
                val url = request.url.toString()
                respond(
                    if ("/alerts/" in url) """{"features":[]}""" else if ("/points/" in url) """{"properties":{"gridId":"ICT","gridX":1,"gridY":2,"timeZone":"America/Chicago"}}"""
                    else """{"properties":{"periods":[{"startTime":"2020-01-01T00:00:00Z","endTime":"2099-01-01T00:00:00Z","temperature":79,"shortForecast":"Showers"}]}}""",
                    HttpStatusCode.OK, json,
                )
            }),
        )
        sentences.mapNotNull { s ->
            sent = ""
            val outcome = engine.decideWithOutcome(
                DecisionRequest(trigger = DecisionTrigger.DIRECT_ADDRESS, mode = OperatorMode.ACTIVE, question = s.question, conversation = s.before, recentTranscript = "Someone: ${s.question}"),
            ).outcome
            val forecast = FORECAST.find(sent)?.groupValues?.get(1)
            val got = forecast ?: if (outcome.reasonCode == ModelDecisionEngine.WHICH_TOWN) "asked" else if (outcome.searched) "searched" else "model"
            val right = when (s.wanted) {
                "HOME" -> if (home == null) got == "asked" else forecast == home.label
                "SEARCH" -> forecast == null
                else -> forecast == null || forecast == Places.town(s.wanted.removePrefix("TOWN:"))?.label && !(home != null && "${home.name}, ${home.state}: SEARCH" in s.note)
            } || "reading" in s.question && forecast == null
            if (right) null else "${s.before} ${s.question}".trim() + ", from ${home?.label}: wanted ${s.wanted}, got $got"
        }
    }

    @Test
    fun `every sentence is answered from the right place, wherever home is`() {
        assertEquals(158, sentences.size)
        val homes = listOf("Salina, KS", "Chicago, IL", "Columbus, OH", "Dallas, TX", "Los Angeles, CA", "Atlanta, GA", "Portland, OR", "Phoenix, AZ", "Houston, TX").map { Places.town(it)!! } + null
        val wrong = homes.flatMap(::from)
        assertEquals(0, wrong.size, wrong.joinToString("\n"))
    }

    private companion object { val FORECAST = Regex("""National Weather Service forecast for (.+?)\. It is""") }
}
