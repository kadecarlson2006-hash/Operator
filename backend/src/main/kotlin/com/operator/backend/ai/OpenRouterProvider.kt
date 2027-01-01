package com.operator.backend.ai

import com.operator.backend.usage.SpendMeter
import com.operator.backend.usage.SpendLimitException
import com.operator.backend.usage.Paid
import com.operator.core.ai.AIProvider
import com.operator.core.ai.AIRequest
import com.operator.core.ai.AIResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import java.io.Closeable

/** A provider call that failed in a way worth reporting verbatim to the caller. */
open class AIProviderException(message: String, val status: Int? = null, val retryable: Boolean = false) : RuntimeException(message)

/**
 * What one call asks of OpenRouter beyond the prompt. Passed with the call rather than set on the
 * provider: the provider is shared, and two overlapping questions - which is what interrupting one
 * to ask another produces - would otherwise swap each other's web search on and off.
 */
data class OpenRouterCall(
    val fallbacks: List<String> = emptyList(),
    val webSearch: WebSearchOptions? = null,
    /** Ask for a JSON object. Dropped for a model that refuses it. */
    val json: Boolean = false,
)

/**
 * OpenRouter implementation of [AIProvider] (ADR-001). Wire format documented and verified in
 * [OpenRouterApi]. The API key never leaves the backend and is never logged.
 */
class OpenRouterProvider(
    private val apiKey: String,
    engine: HttpClientEngine? = null,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val appTitle: String = "Operator",
    private val appUrl: String? = null,
    private val requestTimeoutMillis: Long = 60_000,
    private val spend: SpendMeter = SpendMeter(),
) : AIProvider, Closeable {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    private val client: HttpClient = (engine?.let { HttpClient(it) } ?: HttpClient(CIO) {
        engine { requestTimeout = requestTimeoutMillis }
    }).config {
        expectSuccess = false
        install(ContentNegotiation) { json(json) }
    }

    override suspend fun generate(request: AIRequest): AIResponse =
        generate(request, OpenRouterCall(fallbacks, webSearch))

    /**
     * JSON mode is asked for without knowing that the model behind the request takes it, so a refusal
     * is answered by asking again without. Only one that says so is remembered as refusing: a 400 can
     * be about something else.
     */
    suspend fun generate(request: AIRequest, call: OpenRouterCall): AIResponse {
        if (!call.json || request.modelId in refusesJson) return send(request, call.copy(json = false))
        return try {
            send(request, call)
        } catch (e: AIProviderException) {
            if (e.status !in JSON_REFUSALS) throw e
            send(request, call.copy(json = false)).also {
                if (ABOUT_JSON.containsMatchIn(e.message.orEmpty())) {
                    refusesJson += request.modelId
                    log.info("{} does not take JSON mode; carrying on without it", request.modelId)
                }
            }
        }
    }

    private val ABOUT_JSON = Regex("response_format|json", RegexOption.IGNORE_CASE)
    private val refusesJson: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private suspend fun send(request: AIRequest, call: OpenRouterCall): AIResponse {
        val body = ChatCompletionRequest(
            model = request.modelId,
            messages = buildList {
                if (request.systemPrompt.isNotBlank()) add(ChatMessage(ChatMessage.SYSTEM, request.systemPrompt))
                add(ChatMessage(ChatMessage.USER, request.userContent))
            },
            models = call.fallbacks.takeIf { it.isNotEmpty() },
            maxTokens = request.maxOutputTokens,
            temperature = request.temperature ?: DEFAULT_TEMPERATURE,
            plugins = call.webSearch?.let { listOf(it) },
            provider = providerPreferences,
            reasoning = request.reasoningEffort?.let { ReasoningOptions(effort = it) },
            responseFormat = if (call.json) ResponseFormat() else null,
        )
        val kind = if (call.webSearch != null) Paid.SEARCH else Paid.MODEL
        val expectedUsd = call.webSearch?.let { SpendMeter.searchUsd(it.maxResults ?: DEFAULT_RESULTS) } ?: SpendMeter.MODEL_USD
        val startedAt = System.nanoTime()
        val (response, text, reply) = try {
            spend.sending(kind, expectedUsd) { val response = client.post("$baseUrl/chat/completions") {
                header("Authorization", "Bearer $apiKey")
                header("X-OpenRouter-Title", appTitle)
                appUrl?.let { header("HTTP-Referer", it) }
                contentType(ContentType.Application.Json)
                setBody(body)
            }
                val text = response.bodyAsText()
                // Counted in here, while the money for it is still set aside.
                val reply = if (response.status.isSuccess()) runCatching { json.decodeFromString(ChatCompletionResponse.serializer(), text) } else null
                if (reply != null) spend.add(kind, reply.getOrNull()?.usage?.cost, expectedUsd)
                Triple(response, text, reply)
            }
        } catch (e: SpendLimitException) {
            throw e
        } catch (e: kotlinx.coroutines.CancellationException) {
            // The phone hung up or a cap elapsed: stop, rather than report a failure and try the
            // fallback model for a question nobody is waiting on.
            throw e
        } catch (e: Exception) {
            throw AIProviderException("OpenRouter request failed: ${e.message ?: e::class.simpleName}", retryable = true)
        }
        val latency = (System.nanoTime() - startedAt) / 1_000_000

        if (reply == null) {
            throw AIProviderException(describeError(response.status, text), status = response.status.value, retryable = response.status.value >= 500 || response.status == HttpStatusCode.TooManyRequests)
        }
        val parsed = reply.getOrElse {
            log.warn("Unparseable OpenRouter response ({} bytes)", text.length)
            throw AIProviderException("OpenRouter returned an unreadable response")
        }
        // A 200 can still carry an error envelope instead of choices.
        val choice = parsed.choices.firstOrNull()
        val content = choice?.message?.content
        if (content.isNullOrBlank() && choice?.finishReason == "length") {
            // A reasoning model that thinks past max_tokens returns a successful, empty reply.
            // Said plainly, because the raw envelope reads like an outage and is not one.
            throw AIProviderException(
                "${parsed.model ?: request.modelId} used its whole ${request.maxOutputTokens ?: "default"}-token " +
                    "budget before answering (finish_reason=length); raise the limit or lower reasoning effort",
            )
        }
        if (content.isNullOrBlank()) {
            throw AIProviderException(describeError(response.status, text).ifBlank { "OpenRouter returned no content" })
        }
        return AIResponse(
            text = content.trim(),
            modelId = parsed.model ?: request.modelId,
            inputTokens = parsed.usage?.promptTokens,
            outputTokens = parsed.usage?.completionTokens,
            latencyMillis = latency,
        ).also { lastCostUsd = parsed.usage?.cost; lastProvider = parsed.provider }
    }

    /** Cost and upstream provider for the most recent call, when OpenRouter reported them. */
    @Volatile var lastCostUsd: Double? = null
        private set

    @Volatile var lastProvider: String? = null
        private set

    /** Default fallback model IDs for calls that do not pass an [OpenRouterCall]. */
    @Volatile var fallbacks: List<String> = emptyList()

    /**
     * Web search, when the caller wants live information (ADR-052).
     *
     * Null by default and set per call rather than globally: search is billed and slow, so the
     * answer path may want it while the decision path - which runs on every lull - must not.
     */
    @Volatile var webSearch: WebSearchOptions? = null

    /** Routing preferences: privacy first, then speed (ADR-053). Null sends nothing. */
    @Volatile var providerPreferences: ProviderPreferences? = null

    private fun describeError(status: HttpStatusCode, body: String): String {
        val detail = ProviderError.describe(body)
            ?: runCatching { json.decodeFromString(ChatCompletionResponse.serializer(), body) }.getOrNull()
                ?.choices?.firstOrNull()?.finishReason?.let { "no content, finish_reason=$it" }
            ?: if (status.isSuccess()) "no content" else status.description
        return "OpenRouter ${status.value}: $detail"
    }

    override fun close() = client.close()

    private fun HttpStatusCode.isSuccess() = value in 200..299

    companion object {
        private const val DEFAULT_RESULTS = 5
        const val DEFAULT_BASE_URL = "https://openrouter.ai/api/v1"
        private val log = LoggerFactory.getLogger(OpenRouterProvider::class.java)
        private const val DEFAULT_TEMPERATURE = 0.7
        /** Bad request, no endpoint for these parameters, unprocessable. */
        private val JSON_REFUSALS = setOf(400, 404, 422)
    }
}
