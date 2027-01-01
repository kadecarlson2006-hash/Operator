package com.operator.backend.decision

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.LoggerContext
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.classic.spi.ThrowableProxyUtil
import ch.qos.logback.core.read.ListAppender
import com.operator.backend.ai.OpenRouterProvider
import com.operator.backend.ai.PromptLibrary
import com.operator.backend.ai.WebSearchOptions
import com.operator.core.config.OperatorConfig
import com.operator.core.decision.ConversationPolicy
import com.operator.core.decision.DecisionRequest
import com.operator.core.decision.DecisionTrigger
import com.operator.core.model.OperatorMode
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory

/** Neither what was said, nor the answer, nor the key reaches the log at any level (R-52). */
class NothingSaidIsLoggedTest {
    private val asked = "zanzibar"
    private val answered = "quokka"
    private val key = "sk-or-v1-wombat0123456789"

    private fun chat(content: String) = """{"model":"m","choices":[{"message":{"role":"assistant","content":"$content"}}]}"""

    private val replies = mapOf(
        "an answer" to (HttpStatusCode.OK to chat("""{\"shouldSpeak\":true,\"category\":\"DIRECT_REQUEST\",\"confidence\":0.9,\"relevance\":0.9,\"response\":\"$answered\"}""")),
        "half an answer" to (HttpStatusCode.OK to chat("""{\"shouldSpeak\":true,\"response\":\"$answered""")),
        "plain words" to (HttpStatusCode.OK to chat(answered)),
        "a failure quoting the question" to (HttpStatusCode.BadRequest to """{"error":{"message":"bad request for $key"},"input":"$asked $answered"}"""),
        "a page that is not JSON" to (HttpStatusCode.BadGateway to "<html>$asked $answered</html>"),
        "garbage" to (HttpStatusCode.OK to "$asked $answered"),
    )

    @Test
    fun `whatever comes back, nothing said is logged`(): Unit = runBlocking {
        val root = (LoggerFactory.getILoggerFactory() as LoggerContext).getLogger(Logger.ROOT_LOGGER_NAME)
        val level = root.level
        val seen = ListAppender<ILoggingEvent>().apply { start() }
        root.level = Level.TRACE
        root.addAppender(seen)
        try {
            for ((what, reply) in replies) {
                seen.list.clear()
                val dir = Files.createTempDirectory("prompts").toFile()
                File(dir, "operator-decision-v2.txt").writeText("decision stage")
                val provider = OpenRouterProvider(apiKey = key, engine = MockEngine { respond(reply.second, reply.first, headersOf("Content-Type", "application/json")) })
                ModelDecisionEngine(
                    provider = provider, policy = ConversationPolicy(0, 100, 0, 1_000), prompts = PromptLibrary(dir),
                    config = OperatorConfig(decisionModelId = "v/decide"), webSearch = WebSearchOptions(maxResults = 3),
                ).decide(DecisionRequest(trigger = DecisionTrigger.DIRECT_ADDRESS, recentTranscript = "Someone: operator did you see the news about $asked", mode = OperatorMode.ACTIVE))
                val log = seen.list.toList().joinToString("\n") { it.formattedMessage + (it.throwableProxy?.let(ThrowableProxyUtil::asString) ?: "") }
                assertTrue(log.isNotBlank(), "$what: the test has to see the log")
                listOf(asked, answered, key).forEach { assertEquals(-1, log.indexOf(it, ignoreCase = true), "$what put \"$it\" in the log:\n$log") }
                dir.deleteRecursively()
            }
        } finally {
            root.detachAppender(seen)
            root.level = level
        }
    }
}
