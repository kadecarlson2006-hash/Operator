package com.operator.backend

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.LoggerContext
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.classic.spi.ThrowableProxyUtil
import ch.qos.logback.core.read.ListAppender
import com.operator.backend.ai.OpenRouterEmbeddingProvider
import com.operator.backend.ai.OpenRouterProvider
import com.operator.backend.ai.ProviderError
import com.operator.backend.camera.OpenRouterVisionProvider
import com.operator.backend.config.BackendConfig
import com.operator.backend.db.DatabaseGateway
import com.operator.backend.db.DatabaseHealth
import com.operator.backend.memory.InMemoryMemoryStore
import com.operator.backend.memory.MemoryStore
import com.operator.backend.providers.ProviderRegistry
import com.operator.backend.security.AccessPolicy
import com.operator.backend.transcription.OpenAiCompatibleTranscriptionProvider
import com.operator.backend.tts.ElevenLabsTTSProvider
import com.operator.backend.weather.Places
import com.operator.backend.weather.WeatherService
import com.operator.core.config.OperatorConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.slf4j.LoggerFactory

/** Every route of a running server, with providers that answer, and with ones that fail and quote what they were sent (F-242). */
class NothingSaidIsLoggedByTheServerTest {
    private val asked = "zanzibar"
    private val answered = "quokka"
    private val key = "wombat0123456789"
    private val token = "numbat9876543210"
    private val id = "00000000-0000-0000-0000-000000000000"

    private val json = headersOf("Content-Type", "application/json")
    private val good = MockEngine { request ->
        val path = request.url.encodedPath
        val said = """{"shouldSpeak":true,"category":"DIRECT_REQUEST","confidence":0.9,"relevance":0.9,"response":"$answered"}"""
        when {
            "embeddings" in path -> respond("""{"data":[{"index":0,"embedding":[0.1,0.2]}],"model":"v/embed"}""", HttpStatusCode.OK, json)
            "transcriptions" in path -> respond("""{"text":"$answered"}""", HttpStatusCode.OK, json)
            "text-to-speech" in path -> respond(ByteArray(64), HttpStatusCode.OK)
            else -> respond("""{"model":"m","choices":[{"message":{"role":"assistant","content":${JsonPrimitive(said)}}}]}""", HttpStatusCode.OK, json)
        }
    }

    /** As unhelpful as a provider can be: the whole request comes back inside the reason. */
    private val quoting = MockEngine { request ->
        val sent = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString().orEmpty()
        respond("""{"error":{"message":${JsonPrimitive("Rate limit exceeded: $asked $answered $key $sent")}}}""", HttpStatusCode.BadRequest, json)
    }

    /** All is well, it says, and then sends something that cannot be read. */
    private val garbled = MockEngine { request ->
        check("weather" !in request.url.host) { "$asked $answered" }
        respond("<p>$asked $answered $key</p>", HttpStatusCode.OK, json)
    }

    /** A database that quotes the row it would not take. */
    private val refusing: MemoryStore = object : MemoryStore by InMemoryMemoryStore() {
        private fun refuse(): Nothing = throw IllegalStateException("ERROR: new row violates check constraint. Detail: Failing row contains ($asked likes tea, $answered).")
        override suspend fun create(userId: java.util.UUID, memory: com.operator.backend.memory.NewMemory): com.operator.backend.memory.Memory = refuse()
        override suspend fun search(userId: java.util.UUID, query: com.operator.backend.memory.MemorySearch): List<com.operator.backend.memory.Memory> = refuse()
    }

    private fun dependencies(engine: MockEngine, memories: MemoryStore): BackendDependencies {
        val operator = OperatorConfig(decisionModelId = "v/decide", decisionFallbackModelIds = listOf("v/second"), fastModelId = "v/fast", visionModelId = "v/see", embeddingModelId = "v/embed", elevenLabsVoiceId = "voice", elevenLabsModelId = "speech", webSearchEnabled = true)
        val config = BackendConfig(accessToken = token, openRouterApiKey = key, operator = operator)
        val database = object : DatabaseGateway { override suspend fun health() = DatabaseHealth(configured = true, reachable = true) }
        return BackendDependencies(
            config, database, ProviderRegistry(config), memories,
            ai = OpenRouterProvider(key, engine), embeddings = OpenRouterEmbeddingProvider(key, "v/embed", engine), transcription = OpenAiCompatibleTranscriptionProvider(key, "v/hear", engine = engine),
            tts = ElevenLabsTTSProvider(key, engine), vision = OpenRouterVisionProvider(key, "v/see", engine), weather = WeatherService(home = Places.town("Salina, Kansas"), engine = engine),
        )
    }

    private fun decide(question: String) =
        """{"trigger":"DIRECT_ADDRESS","mode":"ACTIVE","question":"$question","named":true,"turn":1,"transcript":["Someone: $question"],"conversation":["Someone: $asked","Operator: $answered"],"recentComments":["$answered"]}"""

    private fun requests(at: String): List<Pair<String, HttpRequest>> {
        fun to(path: String) = HttpRequest.newBuilder(URI("$at$path")).header("Authorization", "Bearer $token")
        fun post(path: String, body: String, type: String = "application/json") = path to to(path).header("Content-Type", type).POST(HttpRequest.BodyPublishers.ofString(body)).build()
        fun get(path: String) = path to to(path).GET().build()
        return listOf(
            post("/decide", decide("tell me about $asked")), post("/decide", decide("did you see the news about $asked")), post("/decide", decide("what's the weather in $asked today")), post("/decide", decide("what's the weather today")),
            post("/decide", decide("remember that $asked likes tea")), post("/decide", decide("what do you know about $asked")), post("/decide", decide("forget about $asked")),
            post("/decide", """{"trigger":"AMBIENT","mode":"ACTIVE","transcript":["Someone: $asked"]}"""), post("/decide", """{"trigger":"$asked","mode":{"$answered":"""),
            post("/ai/respond", """{"prompt":"tell me about $asked","transcript":["Someone: $asked"]}"""), post("/ai/respond", """{"prompt":"remember that $asked likes tea"}"""),
            post("/tts/synthesize", """{"text":"$answered"}"""), post("/transcribe?sampleRateHz=16000&channels=1&sessionId=$asked", "0".repeat(3_200), "application/octet-stream"),
            "/look" to to("/look").header("Content-Type", "image/jpeg").header("X-Operator-Question", "what+is+$asked").POST(HttpRequest.BodyPublishers.ofString(asked)).build(), post("/feedback", """{"comment":"$answered","verdict":"UNWANTED","note":"$asked"}"""),
            post("/memory", """{"content":"$asked likes tea","memoryType":"FACT"}"""), post("/memory/search/similar", """{"vector":"$asked"}"""), post("/memory/$id/mark-incorrect", """{"reason":"$asked"}"""),
            get("/memory/search?text=$asked"), get("/memory/$id"), get("/feedback/recent"), get("/health"), get("/usage"),
            "no token" to HttpRequest.newBuilder(URI("$at/decide")).header("Authorization", "Bearer $asked").POST(HttpRequest.BodyPublishers.ofString(asked)).build(),
        )
    }

    private fun logOf(engine: MockEngine, memories: MemoryStore = InMemoryMemoryStore(), serve: suspend (String) -> Unit): String {
        val root = (LoggerFactory.getILoggerFactory() as LoggerContext).getLogger(Logger.ROOT_LOGGER_NAME)
        val level = root.level
        val seen = ListAppender<ILoggingEvent>().apply { start() }
        val deps = dependencies(engine, memories)
        root.level = Level.DEBUG
        root.addAppender(seen)
        val server = embeddedServer(Netty, port = 0, host = "127.0.0.1") { operatorModule(deps, AccessPolicy(token)) }
        try {
            server.start(wait = false)
            runBlocking { serve("http://127.0.0.1:${server.engine.resolvedConnectors().first().port}") }
        } finally {
            server.stop(0, 1_000)
            root.detachAppender(seen)
            root.level = level
            deps.close()
        }
        return seen.list.toList().joinToString("\n") { it.formattedMessage + (it.throwableProxy?.let(ThrowableProxyUtil::asString) ?: "") }
    }

    private fun check(engine: MockEngine, atLeast: Int, memories: MemoryStore = InMemoryMemoryStore()): String {
        val http = HttpClient.newHttpClient()
        val statuses = mutableListOf<String>()
        val log = logOf(engine, memories) { at ->
            for ((what, request) in requests(at)) statuses += "$what ${http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode()}"
        }
        assertTrue(statuses.count { it.endsWith(" 200") || it.endsWith(" 201") } >= atLeast, "too little of it was reached: $statuses")
        assertTrue("/decide" in log && "Decided in" in log || engine !== good, "the test has to see the log")
        for (secret in listOf(asked, answered, key, token)) assertEquals(emptyList(), log.lines().filter { it.contains(secret, ignoreCase = true) }, "\"$secret\" was logged")
        return log
    }

    @Test
    fun `nothing said is logged when all is well`() { check(good, atLeast = 14) }

    @Test
    fun `nor when a provider quotes it back`() {
        val log = check(quoting, atLeast = 5)
        assertTrue("Rate limit exceeded" in log, "the reason itself is still there to be read:\n$log")
        assertTrue("asking v/second" in log, "the second model has to be reached")
    }

    @Test
    fun `nor when the answer cannot be read`() {
        val log = check(garbled, atLeast = 5)
        listOf("Unparseable OpenRouter response", "Unparseable vision response", "fficial forecast").forEach { assertTrue(it in log, "$it has to be reached") }
    }

    @Test
    fun `nor when the database does`() {
        val log = check(good, atLeast = 8, memories = refusing)
        listOf("Unhandled", "Memory command failed").forEach { assertTrue(it in log, "$it has to be reached") }
    }

    @Test
    fun `more than anybody says is refused before it is read`() {
        logOf(good) { at ->
            fun status(length: Int) = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI("$at/decide")).header("Authorization", "Bearer $token").header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(decide("a".repeat(length)))).build(),
                HttpResponse.BodyHandlers.ofString(),
            ).statusCode()
            assertEquals(listOf(200, 413), listOf(status(1_000), status(200_000)))
            fun send(type: String, body: HttpRequest.BodyPublisher) = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI("$at/decide")).version(HttpClient.Version.HTTP_1_1).header("Authorization", "Bearer $token").header("Content-Type", type).POST(body).build(),
                HttpResponse.BodyHandlers.ofString(),
            ).statusCode()
            val words = decide("a")
            assertEquals(411, send("application/json", HttpRequest.BodyPublishers.ofInputStream { words.byteInputStream() }), "of no stated length")
            val sound = HttpRequest.newBuilder(URI("$at/transcribe?sampleRateHz=16000&channels=1")).version(HttpClient.Version.HTTP_1_1).header("Authorization", "Bearer $token").header("Content-Type", "application/octet-stream")
                .POST(HttpRequest.BodyPublishers.ofInputStream { ByteArray(32_000).inputStream() }).build()
            assertFalse(HttpClient.newHttpClient().send(sound, HttpResponse.BodyHandlers.ofString()).statusCode() == 411, "a tunnel may pass sound on in pieces")
            assertEquals(415, send("text/plain", HttpRequest.BodyPublishers.ofString(words)))
        }
    }

    @Test
    fun `the reason is kept and the rest is not`() {
        assertEquals("OpenRouter 404: No endpoints found matching your data policy", ProviderError.forLog("OpenRouter 404: No endpoints found matching your data policy."))
        assertEquals("OpenRouter 400: google/gemini-3.5-flash is not a valid model", ProviderError.forLog("OpenRouter 400: google/gemini-3.5-flash is not a valid model"))
        assertEquals("OpenRouter 400: … input …", ProviderError.forLog("OpenRouter 400: Dana's garage input 4417"))
        assertEquals("OpenRouter 400: … quota_exceeded", ProviderError.forLog("OpenRouter 400: dana/biopsy2 quota_exceeded"))
        assertEquals("ElevenLabs 404: … voice_not_found", ProviderError.forLog("ElevenLabs 404: openai/dana-biopsy2 voice_not_found"))
        assertEquals("model …", ProviderError.forLog("model openai/4417-9911"))
        assertFalse("4417" in ProviderError.forLog("model openai/gpt-4417").orEmpty())
        listOf("openai/gpt-5.6-luna", "google/gemini-3.5-flash-lite", "openai/whisper-large-v3-turbo", "openai/text-embedding-3-small", "deepseek/deepseek-v4-flash", "openai/gpt-4o", "x-ai/grok-4-fast", "moonshotai/kimi-k2", "perplexity/sonar-pro", "google/gemma-3-27b-it", "openai/gpt-4o-2024-08-06", "openai/o1-2024-12-17", "mistralai/mistral-large-2411", "deepseek/deepseek-r1-0528").forEach { assertEquals("model $it", ProviderError.forLog("model $it")) }
        assertEquals("no reason given", ProviderError.forLog(null))
    }
}
