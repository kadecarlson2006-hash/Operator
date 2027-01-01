package com.operator.backend.decision

import com.operator.backend.BackendDependencies
import com.operator.backend.ai.PromptLibrary
import com.operator.backend.config.BackendConfig
import com.operator.backend.db.DatabaseGateway
import com.operator.backend.db.DatabaseHealth
import com.operator.backend.memory.FakeEmbeddings
import com.operator.backend.memory.InMemoryMemoryStore
import com.operator.backend.openModule
import com.operator.backend.providers.ProviderRegistry
import com.operator.backend.usage.Paid
import com.operator.backend.usage.SpendLimitException
import com.operator.backend.usage.SpendMeter
import com.operator.backend.usage.UsageTracker
import com.operator.core.ai.AIProvider
import com.operator.core.ai.AIRequest
import com.operator.core.ai.AIResponse
import com.operator.core.config.OperatorConfig
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DecisionRoutesTest {

    private object OkDb : DatabaseGateway {
        override suspend fun health() = DatabaseHealth(configured = true, reachable = true)
    }

    private class FakeAi(private val reply: String) : AIProvider {
        var calls = 0
        var last = ""
        override suspend fun generate(request: AIRequest): AIResponse {
            calls++
            last = "${request.systemPrompt}\n${request.userContent}"
            return AIResponse(reply, request.modelId, latencyMillis = 15)
        }
    }

    private lateinit var usage: UsageTracker

    private fun promptDir(): File = Files.createTempDirectory("prompts").toFile().also {
        it.deleteOnExit()
        File(it, "operator-system-v1.txt").writeText("You are Operator. SILENCE is the default.")
        File(it, "operator-decision-v2.txt").writeText("You are the decision stage. SILENCE IS THE DEFAULT.")
    }

    private fun ApplicationTestBuilder.setup(ai: AIProvider, spend: SpendMeter = SpendMeter()) {
        val config = BackendConfig(operator = OperatorConfig(fastModelId = "v/fast", decisionModelId = "v/decide"))
        usage = UsageTracker()
        val deps = BackendDependencies(
            config, OkDb, ProviderRegistry(config), InMemoryMemoryStore(),
            usage = usage, prompts = PromptLibrary(promptDir()), ai = ai, embeddings = FakeEmbeddings(), spend = spend,
        )
        application { openModule(deps) }
    }

    private suspend fun decide(client: io.ktor.client.HttpClient, body: String) =
        client.post("/decide") { contentType(ContentType.Application.Json); setBody(body) }

    @Test
    fun `an ambient moment worth commenting on returns a comment`() = testApplication {
        setup(FakeAi(SPEAK_JSON))
        val response = decide(client, """{"trigger":"AMBIENT","transcript":["Someone: the deadline is Thursday"]}""")
        assertEquals(HttpStatusCode.OK, response.status)
        val body = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        assertTrue(body["shouldSpeak"]!!.jsonPrimitive.content.toBoolean())
        assertEquals("The deadline moved to Thursday.", body["response"]!!.jsonPrimitive.content)
        assertEquals("USEFUL_CONTEXT", body["category"]!!.jsonPrimitive.content)
        assertTrue(body["modelCalled"]!!.jsonPrimitive.content.toBoolean())
        assertEquals("v/decide", body["model"]!!.jsonPrimitive.content)
    }

    @Test
    fun `silence is a normal 200, not an error`() = testApplication {
        setup(FakeAi(SILENT_JSON))
        val response = decide(client, """{"trigger":"AMBIENT","transcript":["Someone: nice weather"]}""")
        assertEquals(HttpStatusCode.OK, response.status)
        val body = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        assertFalse(body["shouldSpeak"]!!.jsonPrimitive.content.toBoolean())
        assertEquals("NO_RESPONSE", body["category"]!!.jsonPrimitive.content)
    }

    @Test
    fun `a locally gated moment says so and costs no model call`() = testApplication {
        val ai = FakeAi(SPEAK_JSON)
        setup(ai)
        val response = decide(client, """{"trigger":"AMBIENT","transcript":["Someone: hello"],"mode":"QUIET"}""")
        val body = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        assertFalse(body["shouldSpeak"]!!.jsonPrimitive.content.toBoolean())
        assertEquals("MODE_DOES_NOT_VOLUNTEER", body["reasonCode"]!!.jsonPrimitive.content)
        assertTrue(body["gatedLocally"]!!.jsonPrimitive.content.toBoolean())
        assertFalse(body["modelCalled"]!!.jsonPrimitive.content.toBoolean())
        assertEquals(0, ai.calls)
    }

    @Test
    fun `muted refuses even an explicit COMMENT NOW`() = testApplication {
        val ai = FakeAi(SPEAK_JSON)
        setup(ai)
        val body = Json.parseToJsonElement(
            decide(client, """{"trigger":"COMMENT_NOW","transcript":["x"],"muted":true}""").bodyAsText(),
        ).jsonObject
        assertEquals("MUTED", body["reasonCode"]!!.jsonPrimitive.content)
        assertEquals(0, ai.calls)
    }

    @Test
    fun `a comment Operator just made is not repeated`() = testApplication {
        setup(FakeAi(SPEAK_JSON))
        val body = Json.parseToJsonElement(
            decide(
                client,
                """{"trigger":"COMMENT_NOW","transcript":["Someone: and the deadline?"],
                    "recentComments":["The deadline moved to Thursday."]}""",
            ).bodyAsText(),
        ).jsonObject
        assertFalse(body["shouldSpeak"]!!.jsonPrimitive.content.toBoolean())
        assertEquals("ALREADY_SAID", body["reasonCode"]!!.jsonPrimitive.content)
        assertTrue(body["suppressedAfterModel"]!!.jsonPrimitive.content.toBoolean())
    }

    @Test
    fun `an unknown trigger, mode or wit is rejected`() = testApplication {
        setup(FakeAi(SPEAK_JSON))
        assertEquals(HttpStatusCode.BadRequest, decide(client, """{"trigger":"WHENEVER"}""").status)
        assertEquals(HttpStatusCode.BadRequest, decide(client, """{"trigger":"AMBIENT","mode":"LOUD"}""").status)
        assertEquals(HttpStatusCode.BadRequest, decide(client, """{"trigger":"AMBIENT","wit":"HILARIOUS"}""").status)
    }

    @Test
    fun `only model calls are billed, and they show up in usage`() = testApplication {
        setup(FakeAi(SPEAK_JSON))
        // Gated locally: no model call, so nothing recorded. QUIET rather than STANDBY, which
        // volunteers occasionally since ADR-050 - QUIET is now the mode that never does.
        decide(client, """{"trigger":"AMBIENT","transcript":["x"],"mode":"QUIET"}""")
        assertEquals(0, usage.report().allTime.calls)

        decide(client, """{"trigger":"COMMENT_NOW","transcript":["Someone: the deadline?"]}""")
        val report = Json.parseToJsonElement(client.get("/usage").bodyAsText()).jsonObject
        val recent = report["recent"]!!.jsonArray
        assertEquals(1, recent.size)
        assertEquals("decision", recent[0].jsonObject["kind"]!!.jsonPrimitive.content)
        assertEquals("v/decide", recent[0].jsonObject["model"]!!.jsonPrimitive.content)
    }

    @Test
    fun `most of the limit being gone is said once, and only to someone who asked`() = testApplication {
        val spend = SpendMeter(1.0).apply { add(Paid.MODEL, 0.85, 0.0) }
        setup(FakeAi(SPEAK_JSON), spend)
        suspend fun said(trigger: String) = decide(client, """{"trigger":"$trigger","transcript":["Someone: the deadline?"]}""").bodyAsText()
        assertFalse(SpendMeter.NEARLY in said("AMBIENT"))
        assertTrue(SpendMeter.NEARLY in said("DIRECT_ADDRESS"))
        assertTrue(SpendMeter.NEARLY in said("DIRECT_ADDRESS"), "until the phone says it was heard")
        client.post("/usage/heard")
        assertFalse(SpendMeter.NEARLY in said("DIRECT_ADDRESS"))
        assertTrue("\"limitUsd\": 1.0" in client.get("/usage").bodyAsText())
    }

    @Test
    fun `at the limit a question is refused plainly and an idle moment passes`() = testApplication {
        setup(object : AIProvider { override suspend fun generate(request: AIRequest): AIResponse = throw SpendLimitException() })
        val idle = decide(client, """{"trigger":"AMBIENT","transcript":["Someone: the deadline is Thursday"]}""")
        assertEquals(HttpStatusCode.OK, idle.status)
        assertTrue("SPEND_LIMIT" in idle.bodyAsText(), idle.bodyAsText())
        assertEquals(HttpStatusCode.PaymentRequired, decide(client, """{"trigger":"DIRECT_ADDRESS","question":"who wrote Emma","transcript":[]}""").status)
        assertEquals(0, usage.report().allTime.calls)
    }

    @Test
    fun `an oversized transcript is capped before it reaches the model`() = testApplication {
        setup(FakeAi(SILENT_JSON))
        val lines = (1..300).joinToString(",") { "\"Someone: line $it\"" }
        assertEquals(
            HttpStatusCode.OK,
            decide(client, """{"trigger":"COMMENT_NOW","transcript":[$lines]}""").status,
        )
    }

    private companion object {
        const val SPEAK_JSON = """{"shouldSpeak": true, "category": "USEFUL_CONTEXT", "confidence": 0.9,
            "urgency": 0.4, "relevance": 0.9, "response": "The deadline moved to Thursday.",
            "reasonCode": "USEFUL_CONTEXT"}"""
        const val SILENT_JSON = """{"shouldSpeak": false, "category": "NO_RESPONSE", "confidence": 0.0,
            "urgency": 0.0, "relevance": 0.0, "response": null, "reasonCode": "NOTHING_WORTH_SAYING"}"""
    }

    @Test
    fun `remember that works by voice and stores without a model call`() = testApplication {
        val ai = FakeAi(SPEAK_JSON)
        setup(ai)
        val body = Json.parseToJsonElement(
            decide(client, """{"trigger":"DIRECT_ADDRESS","question":"remember that the vet is on Tuesday","transcript":[]}""").bodyAsText(),
        ).jsonObject
        assertEquals("MEMORY_KEPT", body["reasonCode"]!!.jsonPrimitive.content)
        assertTrue(body["shouldSpeak"]!!.jsonPrimitive.content.toBoolean())
        assertEquals(0, ai.calls)
    }

    @Test
    fun `overheard talk of remembering stores nothing`() = testApplication {
        val ai = FakeAi(SPEAK_JSON)
        setup(ai)
        val body = Json.parseToJsonElement(
            decide(client, """{"trigger":"AMBIENT","question":"remember that the vet is on Tuesday","transcript":["Someone: remember that the vet is on Tuesday"]}""").bodyAsText(),
        ).jsonObject
        assertTrue(body["reasonCode"]!!.jsonPrimitive.content !in setOf("MEMORY_COMMAND", "MEMORY_KEPT"))
    }

    @Test
    fun `a remark after Operator asked something is not answered, but a question is`() = testApplication {
        val ai = FakeAi(SPEAK_JSON)
        setup(ai)
        suspend fun code(said: String, more: String) =
            Json.parseToJsonElement(decide(client, """{"trigger":"DIRECT_ADDRESS","question":"$said","transcript":[],"replyTo":"WHICH_TOWN"$more}""").bodyAsText()).jsonObject["reasonCode"]!!.jsonPrimitive.content
        assertEquals("NOT_A_REPLY", code("Lovely day.", ""","named":false"""))
        assertEquals(0, ai.calls)
        assertTrue(code("who won the game", ""","named":false""") != "NOT_A_REPLY")
        assertTrue(code("Lovely day.", "") != "NOT_A_REPLY", "said to Operator by name")
    }

    @Test
    fun `a remark nobody asked for is not told what was remembered`() = testApplication {
        val ai = FakeAi("""{"shouldSpeak":false}""")
        setup(ai)
        // The phone calls these named, as nobody in particular asked.
        decide(client, """{"trigger":"AMBIENT","mode":"ACTIVE","named":true,"transcript":["Someone: Operator, remember that my pin is","Someone: 4417","Operator: Stored.","Someone: the deadline is Thursday"],"recentComments":["Stored.","It is noon."]}""")
        assertTrue("It is noon." in ai.last && "Stored." !in ai.last)
        assertEquals(1, ai.calls)
        assertTrue("the deadline is Thursday" in ai.last)
        assertFalse("4417" in ai.last || "my pin" in ai.last)
    }

    @Test
    fun `what was asked without the name can neither change nor reach a memory`() = testApplication {
        setup(FakeAi(SPEAK_JSON))
        suspend fun reply(said: String, named: Boolean) =
            Json.parseToJsonElement(decide(client, """{"trigger":"DIRECT_ADDRESS","question":"$said","transcript":[],"named":$named}""").bodyAsText()).jsonObject["response"]?.jsonPrimitive?.content
        assertEquals("Say my name first, and I'll do that.", reply("remember that Dave owes me money", false))
        assertEquals("You haven't asked me to remember anything.", reply("what do you know about me", true))
    }
}
