package com.operator.backend.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * What a provider said went wrong, safe to log and to show.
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

    private fun JsonPrimitive.text(): String? = content.trim().takeIf { it.isNotEmpty() && it != "null" }
}
