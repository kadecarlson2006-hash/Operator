package com.operator.backend.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * What a provider said went wrong, safe to show to the one who asked. For the log there is [forLog].
 *
 * Only the `error.message` field (`detail.message` at ElevenLabs), never the rest of the body, which can quote what was asked, half
 * an answer, or what a camera saw. Read loosely: the code arrives as a number or as text depending
 * on the provider, and insisting on text made every real error unreadable.
 */
internal object ProviderError {
    private const val MAX_LENGTH = 300
    private val KEY_SHAPE = Regex("""\b(?:sk|pk|key|xi)[-_][A-Za-z0-9*._-]{6,}""", RegexOption.IGNORE_CASE)

    fun describe(body: String): String? {
        val error = runCatching { (Json.parseToJsonElement(body) as? JsonObject)?.let { it["error"] ?: it["detail"] } }.getOrNull() ?: return null
        val message = when (error) {
            is JsonPrimitive -> error.text()
            is JsonObject -> (error["message"] as? JsonPrimitive)?.text() ?: (error["code"] as? JsonPrimitive)?.text()
            else -> null
        } ?: return null
        return message.replace(KEY_SHAPE, "[key]").take(MAX_LENGTH)
    }

    /**
     * The same for the log, where nothing said may be. A provider can quote the question inside its
     * message, so only the words that failures are described in are kept, and names of models.
     */
    fun forLog(message: String?): String {
        if (message.isNullOrBlank()) return "no reason given"
        val from = FROM.find(message)?.value.orEmpty()
        val said = WORD.findAll(message.removePrefix(from)).map { it.value.trimEnd('.', ':', '-') }
            .map { if (it.lowercase() in PLAIN || MODEL.matches(it) || '_' in it && it.lowercase().split('_').all(PLAIN::contains)) it else "…" }
            .fold(mutableListOf<String>()) { kept, word -> kept.apply { if (word != "…" || lastOrNull() != "…") add(word) } }
        return (from + said.joinToString(" ")).take(MAX_LENGTH)
    }

    private val FROM = Regex("""^(?:OpenRouter|Embeddings|Vision|Transcription|ElevenLabs) \d{3}: """)
    private val WORD = Regex("""[\p{L}\p{N}][\p{L}\p{N}'/.:_-]*""")
    /** What models are called by. Anything else after the slash could be somebody's words. */
    private const val PART = """(?:v?(?:\d{1,3}|20\d{6})[a-z]?|20\d\d-\d\d-\d\d|2[3-9](?:0[1-9]|1[0-2])|(?:0[1-9]|1[0-2])(?:[0-2]\d|3[01])|it|gpt|o\d|gemini|gemma|claude|deepseek|llama|mistral|grok|kimi|sonar|glm|phi|nova|command|nemotron|mixtral|k\d|qwen\d*|whisper|text|embedding|flash|lite|pro|mini|nano|luna|opus|sonnet|haiku|fable|turbo|large|small|medium|preview|latest|instruct|chat|image|free|reasoning|thinking|fast|code|coder|r\d)(?![a-z0-9])"""
    private val MODEL = Regex("""(?:openai|google|anthropic|deepseek|meta-llama|mistralai|x-ai|qwen|cohere|microsoft|nvidia|perplexity|amazon|moonshotai|z-ai)/(?!\d+(?:[-.:]|\b))$PART(?:[-.:]$PART)*""")
    private val PLAIN = (
        "a access account again allowed an and api are at audio authentication available bad balance be busy bytes cannot category choice code connect connection context " +
            "could credit credits daily data denied down embedding embeddings empty endpoint endpoints error exceeded exhausted expired failed failure finish for forbidden found free from gateway had has " +
            "image in input insufficient internal invalid is it json key length limit limited lookup matching max maximum method missing mode model models moderation must no not of on or output overloaded " +
            "parameter payment per policy privacy provider providers quota rate reached reason refused rejected reply request requests required reset response result retention returned returning route routing " +
            "search server service settings slow spending stopped stream support supported temporarily temporary text that the this time timed timeout to today's token tokens too try unauthorized " +
            "unavailable unknown unparseable unreachable unreadable unsupported upstream usage user valid vision voice was while with within without your"
        ).split(' ').toSet()

    private fun JsonPrimitive.text(): String? = content.trim().takeIf { it.isNotEmpty() && it != "null" }
}
