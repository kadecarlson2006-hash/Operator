package com.operator.backend.usage

import com.operator.backend.ai.ModelRouter
import com.operator.backend.ai.OpenRouterProvider
import com.operator.backend.ai.PromptLibrary
import com.operator.backend.ai.WebSearchOptions
import com.operator.backend.ai.aiRoutes
import com.operator.backend.tts.ElevenLabsTTSProvider
import com.operator.backend.tts.ttsRoutes
import com.operator.core.config.OperatorConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the day's limit does to a request, seen from the phone and from what is sent on. */
class SpendRoutesTest {
    private val sent = mutableListOf<String>()
    private val upstream = MockEngine { request ->
        sent += (request.body as? TextContent)?.text.orEmpty()
        respond("""{"choices":[{"message":{"content":"Yes."}}]}""", HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
    }

    private fun post(path: String, body: String, spend: SpendMeter): HttpStatusCode {
        lateinit var status: HttpStatusCode
        testApplication {
            application {
                install(ContentNegotiation) { json() }
                routing {
                    aiRoutes(
                        OpenRouterProvider("k", upstream, spend = spend), ModelRouter(OperatorConfig(fastModelId = "v/fast")),
                        PromptLibrary(Files.createTempDirectory("p").toFile()), UsageTracker(), "none", webSearch = WebSearchOptions(maxResults = 3), spend = spend,
                    )
                    ttsRoutes(ElevenLabsTTSProvider("k", upstream, spend = spend), UsageTracker(), "voice", "model")
                }
            }
            status = client.post(path) { contentType(ContentType.Application.Json); setBody(body) }.status
        }
        return status
    }

    private fun spent(usd: Double) = SpendMeter(1.0).apply { add(Paid.MODEL, usd, 0.0) }

    @Test
    fun `a typed answer always has a largest size`() {
        assertEquals(HttpStatusCode.OK, post("/ai/respond", """{"prompt":"hello there"}""", spent(0.0)))
        assertTrue("\"max_tokens\":4000" in sent.single(), sent.single())
    }

    @Test
    fun `when searching is over for today a typed question is still answered, and told why`() {
        val news = """{"prompt":"who won the Chiefs game today"}"""
        post("/ai/respond", news, spent(0.0))
        assertFalse("Searching the web is off" in sent.last())
        assertEquals(HttpStatusCode.OK, post("/ai/respond", news, spent(0.9)))
        assertTrue("Searching the web is off" in sent.last(), sent.last())
    }

    @Test
    fun `speech there is no money for says that it is the money`() {
        assertEquals(HttpStatusCode.PaymentRequired, post("/tts/synthesize", """{"text":"Hello."}""", spent(1.25)))
        assertEquals(emptyList(), sent)
    }
}
