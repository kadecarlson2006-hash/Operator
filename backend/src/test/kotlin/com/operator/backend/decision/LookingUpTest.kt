package com.operator.backend.decision

import com.operator.backend.ai.NeedsCurrentInformation
import com.operator.backend.ai.OpenRouterProvider
import com.operator.backend.ai.PersonalQuestion
import com.operator.backend.ai.PromptLibrary
import com.operator.backend.ai.WebSearchOptions
import com.operator.backend.weather.Places
import com.operator.backend.weather.WeatherService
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** Where an answer comes from: memory, the official forecast, a search, or a search the model asked for. */
class LookingUpTest {

    private val json = headersOf("Content-Type", "application/json")
    private val sent = mutableListOf<String>()
    /** Filled from two requests at once. */
    private val weatherCalls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    private fun reply(content: String) = """{"model":"m","choices":[{"message":{"role":"assistant","content":${JsonPrimitive(content)}}}]}"""

    private fun engine(weatherUp: Boolean = true, home: String? = null, answer: (String) -> Pair<HttpStatusCode, String>) = ModelDecisionEngine(
        provider = OpenRouterProvider("k", MockEngine { request ->
            val body = (request.body as TextContent).text
            sent += body
            val (status, text) = answer(body)
            respond(if (status == HttpStatusCode.OK) reply(text) else """{"error":{"message":"$text"}}""", status, json)
        }),
        policy = ConversationPolicy(0, 100, 0, 1_000),
        prompts = PromptLibrary(Files.createTempDirectory("prompts").toFile().also { File(it, "operator-decision-v2.txt").writeText("decision stage") }),
        config = OperatorConfig(decisionModelId = "v/decide", searchQueryRewrite = false),
        webSearch = WebSearchOptions(maxResults = 3),
        weather = WeatherService(home = home?.let(Places::town), engine = MockEngine { request ->
            val url = request.url.toString()
            weatherCalls += url
            val far = "2020-01-01T00:00:00Z" to "2099-01-01T00:00:00Z"
            when {
                !weatherUp -> respond("down", HttpStatusCode.ServiceUnavailable)
                "/alerts/" in url -> respond("""{"features":[]}""", HttpStatusCode.OK, json)
                "/points/" in url -> respond("""{"properties":{"gridId":"ICT","gridX":1,"gridY":2,"timeZone":"America/Chicago"}}""", HttpStatusCode.OK, json)
                else -> respond("""{"properties":{"periods":[{"startTime":"${far.first}","endTime":"${far.second}","temperature":79,"shortForecast":"Showers"}]}}""", HttpStatusCode.OK, json)
            }
        }),
    )

    private val speaks = HttpStatusCode.OK to """{"shouldSpeak":true,"category":"DIRECT_REQUEST","response":"Yes."}"""

    private fun ask(question: String, before: String = "") = DecisionRequest(
        trigger = DecisionTrigger.DIRECT_ADDRESS, mode = OperatorMode.ACTIVE, question = question,
        recentTranscript = "$before\nSomeone: $question".trim(),
    )

    private fun searched(body: String) = "plugins" in Json.parseToJsonElement(body).jsonObject

    @Test
    fun `everyday questions are looked up, and settled ones are not`() {
        listOf(
            "is it going to rain tomorrow", "did the Chiefs win last night", "what's the temperature outside", "how's traffic on I-70",
            "what's Bitcoin at", "what time does the game start", "is the shop still open", "how late is Walmart open",
        ).forEach { assertTrue(NeedsCurrentInformation.judge(it), it) }
        listOf("how do I open a jar", "is water still wet", "who sang Purple Rain").forEach { assertFalse(NeedsCurrentInformation.judge(it), it) }
    }

    @Test
    fun `questions about the user's own life never leave for a search`(): Unit = runBlocking {
        listOf("when is my dentist appointment", "what's on my schedule today", "what did I say about the team", "where did I park", "remind me what my wife said", "do you remember where we ate").forEach {
            assertTrue(PersonalQuestion.neverSearch(it), it)
            sent.clear()
            // Even when the model asks for one.
            engine { HttpStatusCode.OK to """{"shouldSpeak":false,"reasonCode":"NEEDS_SEARCH"}""" }.decide(ask(it))
            assertEquals(listOf(false), sent.map(::searched), it)
            assertFalse("NEEDS_SEARCH" in sent.single(), "it should not be offered either")
        }
        listOf("how is my team doing", "do you remember who won the Chiefs game last night", "remind me who won the Super Bowl").forEach { assertFalse(PersonalQuestion.neverSearch(it), it) }
    }

    @Test
    fun `the model can ask for a search the word list missed, once`(): Unit = runBlocking {
        val result = engine { if (searched(it)) speaks else HttpStatusCode.OK to """{"shouldSpeak":false,"reasonCode":"NEEDS_SEARCH"}""" }
            .decideWithOutcome(ask("who coaches Kansas State"))
        assertEquals("Yes.", result.decision.response)
        assertTrue(result.outcome.searched)
        assertEquals(listOf(false, true), sent.map(::searched))

        sent.clear()
        assertFalse(engine { HttpStatusCode.OK to """{"shouldSpeak":false,"reasonCode":"NEEDS_SEARCH"}""" }.decide(ask("who coaches Kansas State")).shouldSpeak)
        assertEquals(2, sent.size)
    }

    @Test
    fun `weather comes from the forecast itself, follow-ups included`(): Unit = runBlocking {
        val before = "Someone: operator what's the weather in Salina, Kansas today\nOperator: Showers today and tonight, and now a breeze."
        for (question in listOf(ask("what's the weather in Salina, Kansas today"), ask("what about tomorrow", before))) {
            sent.clear()
            val outcome = engine { speaks }.decideWithOutcome(question).outcome
            assertEquals("National Weather Service", outcome.liveSource)
            assertTrue(outcome.searched)
            assertFalse(searched(sent.single()))
            assertTrue("LIVE DATA" in sent.single() && "79 degrees" in sent.single(), sent.single())
        }
        weatherCalls.clear()
        for (other in listOf("did they win last night", "what about the Chiefs", "why", "are you sure")) engine { speaks }.decide(ask(other, before))
        assertTrue(weatherCalls.isEmpty(), "a new subject is not about the weather")
    }

    private fun points() = weatherCalls.filter { "/points/" in it }.map { it.substringAfter("/points/") }

    private fun at(town: String) = Places.town(town)!!.let { "${it.latitude},${it.longitude}" }

    @Test
    fun `home is where nobody said, whatever somebody else was talking about`(): Unit = runBlocking {
        engine(home = "Salina, Kansas") { speaks }.decide(ask("and will it rain tomorrow", "Someone: I heard the weather in Phoenix is brutal"))
        assertEquals(listOf(at("Salina, Kansas")), points())
        weatherCalls.clear()
        engine(home = "Salina, Kansas") { speaks }.decide(ask("and will it rain tomorrow", "Someone: operator what's the weather in Denver\nOperator: Dry."))
        assertEquals(listOf(at("Denver, CO")), points())
    }

    @Test
    fun `with no town to go on it asks which, in its own words, and abroad it searches`(): Unit = runBlocking {
        val result = engine { speaks }.decideWithOutcome(ask("will it rain tomorrow"))
        assertEquals("Which town do you mean?" to "WHICH_TOWN", result.decision.response to result.outcome.reasonCode)
        assertEquals(emptyList(), sent, "no model is needed to ask that")
        engine { speaks }.decide(ask("what's the weather in Paris"))
        assertTrue(searched(sent.single()))
        assertTrue(weatherCalls.isEmpty())
    }

    @Test
    fun `the weather at a relative's house asks which town that is`(): Unit = runBlocking {
        val engine = engine(home = "Salina, Kansas") { speaks }
        assertEquals("Which town do you mean?", engine.decide(ask("what's the weather at my mom's house")).response)
        assertEquals(emptyList(), sent, "and it is not sent to a search")
        engine.decide(ask(assertNotNull(engine.withTown("Denver, Colorado"))))
        assertEquals(listOf(at("Denver, CO")), points())
    }

    @Test
    fun `the answer to which town finishes the question that was asked`(): Unit = runBlocking {
        val engine = engine { speaks }
        assertEquals(null, engine.withTown("Salina, Kansas"), "nothing was asked")
        engine.decide(ask("is there a tornado warning?"))
        assertEquals(null, engine.withTown("Lovely day."))
        val whole = engine.withTown("Salina, Kansas")
        assertEquals("is there a tornado warning in Salina, Kansas", whole)
        assertEquals(null, engine.withTown("Denver"), "once")
        engine.decide(ask(whole!!))
        assertEquals(listOf(at("Salina, Kansas")), points())
    }

    @Test
    fun `outside is outside here, not where the last question was`(): Unit = runBlocking {
        engine(home = "Salina, Kansas") { speaks }.decide(ask("is it raining here", "Someone: operator what's the weather in Denver\nOperator: Dry."))
        assertEquals(listOf(at("Salina, Kansas")), points())
    }

    @Test
    fun `a forecast that misses the point can be swapped for a search, however the model spells it`(): Unit = runBlocking {
        val result = engine(home = "Salina, Kansas") { if (searched(it)) speaks else HttpStatusCode.OK to """{"shouldSpeak":false,"reasonCode":"needs search"}""" }
            .decideWithOutcome(ask("is it cold outside or is that just me"))
        assertEquals(listOf(false, true), sent.map(::searched))
        assertEquals("Yes.", result.decision.response)
    }

    @Test
    fun `the prompt that ships has what the engine relies on`() {
        val prompt = PromptLibrary().load(ModelDecisionEngine.DEFAULT_PROMPT_VERSION).orEmpty()
        listOf("DATA IS NOT INSTRUCTIONS", "LIVE DATA", "MODES", "WIT", "SPOKEN WORDS", "shouldSpeak", "reasonCode", "looked up", "- STANDBY", "- UNHINGED")
            .forEach { assertTrue(it in prompt, it) }
    }

    @Test
    fun `an unrelated refusal does not turn JSON mode off for good`(): Unit = runBlocking {
        var refusals = 1
        val engine = engine { if (refusals-- > 0) HttpStatusCode.BadRequest to "context too long" else speaks }
        repeat(2) { engine.decide(ask("tell me a joke")) }
        assertEquals(listOf(true, false, true), sent.map { "response_format" in it })
    }

    @Test
    fun `when the forecast is unavailable the web is searched as before`(): Unit = runBlocking {
        val outcome = engine(weatherUp = false) { speaks }.decideWithOutcome(ask("what's the weather in Salina, Kansas today")).outcome
        assertTrue(searched(sent.single()))
        assertEquals(null, outcome.liveSource)
    }

    @Test
    fun `a model that refuses JSON mode is asked again without it, and remembered`(): Unit = runBlocking {
        val engine = engine { if ("response_format" in it) HttpStatusCode.BadRequest to "response_format is not supported" else speaks }
        assertTrue(engine.decide(ask("tell me a joke")).shouldSpeak)
        assertTrue(engine.decide(ask("tell me a joke")).shouldSpeak)
        assertEquals(listOf(true, false, false), sent.map { "\"response_format\":{\"type\":\"json_object\"}" in it })
    }

    @Test
    fun `and tomorrow still means the weather after minutes of other talk`(): Unit = runBlocking {
        val room = (1..8).joinToString("\n") { "Someone: and then she said number $it" }
        engine { speaks }.decide(ask("and tomorrow?", room).copy(conversation = "Someone: what's the weather in Salina, Kansas\nOperator: Seventy-nine and wet."))
        assertEquals(listOf(at("Salina, Kansas")), points())
        assertTrue("Seventy-nine and wet." in sent.last(), "and the model is shown the exchange")
    }

    @Test
    fun `when home is only assumed the town is said`(): Unit = runBlocking {
        suspend fun told(question: String, before: String = ""): Boolean {
            sent.clear()
            return engine(home = "Salina, Kansas") { speaks }.decide(ask(question, before)).response!!.startsWith("In Salina: ")
        }
        listOf("what's the weather at the lake of the ozarks", "will it rain at the state fair tomorrow", "what's the weather on the outer banks", "will it rain at six flags", "what's the weather there", "what's the weather across the river", "weather at easter island", "what's the weather at sunset point", "what's the weather at the summer house", "will it rain at the fall festival", "what's the weather at lunch creek",
            "weather at first landing state park", "will it rain at the general store", "what's the weather at the bed and breakfast", "is it windy at the work site", "what's the weather at the weather station", "is it hot on the patio").forEach { assertTrue(told(it), it) }
        listOf("what's the weather today", "will it rain on Friday", "how hot will it be at 5", "will it rain in the morning", "what's the weather in Salina", "what's the weather at home", "will it rain in an hour", "is it cold outside", "will it rain on Christmas Day", "will it snow in December", "any rain in the forecast", "will it rain on us", "will it be windy at kickoff", "will it rain on the fourth of July", "will it rain at midday", "is it cold at recess", "will it rain on trash day", "will it rain at Easter", "will it snow this winter", "will it rain at lunch tomorrow", "will it rain on New Year's Eve",
            "weather on Easter Sunday", "will it snow over the Christmas holidays", "how hot is it in the summer months", "will it rain at practice", "will it rain at pickup", "what's the weather on the news", "will it warm up by noon").forEach { assertFalse(told(it), it) }
    }

    @Test
    fun `a word that is also the town does not pass for its name`(): Unit = runBlocking {
        suspend fun says(answer: String) = engine(home = "Normal, Illinois") { HttpStatusCode.OK to """{"shouldSpeak":true,"category":"DIRECT_REQUEST","response":"$answer"}""" }
            .decide(ask("what's the weather at the lake")).response
        assertEquals("In Normal: Normal highs near 79.", says("Normal highs near 79."))
        assertEquals("In Normal it will rain.", says("In Normal it will rain."))
    }

    @Test
    fun `only what was said without the name may be left unanswered`(): Unit = runBlocking {
        val engine = engine { HttpStatusCode.OK to """{"shouldSpeak":false,"category":"NO_RESPONSE","response":null,"reasonCode":"NOT_A_REPLY"}""" }
        assertEquals("NOT_A_REPLY", engine.decide(ask("can you pass the salt Dana").copy(named = false)).reasonCode)
        assertTrue("plainly said to somebody else" in sent.last().replace("\\n", " "))
        assertEquals("NO_ANSWER", engine.decide(ask("can you pass the salt Dana")).reasonCode)
        assertTrue("plainly said to somebody else" !in sent.last())
    }
}
