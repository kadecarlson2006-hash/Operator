package com.operator.backend.ai

/**
 * Whether a question leans on what was said before it.
 *
 * "What about tomorrow?" after a forecast names neither weather nor a place, so judged alone it is
 * neither searched nor searchable. Such a question is searched when the exchange it continues was
 * about something current, and its query is written with that exchange in view.
 */
object FollowUp {

    private val OPENINGS = listOf(
        "what about", "how about", "and ", "but ", "or ", "why", "since when", "are you sure", "who else",
        "what else", "when was that", "where was that", "how come", "really",
        "tell me more", "say more", "more about", "more detail", "go on", "keep going", "continue", "elaborate", "explain",
    )

    /** Words standing in for a subject named earlier. */
    private val REFERENCES = Regex("""\b(it|its|that|those|these|they|them|their|he|him|his|she|her|there|then)\b""")

    private const val MAX_WORDS = 9

    fun leansOnContext(question: String): Boolean {
        val q = question.trim().lowercase()
        if (q.split(Regex("""\s+""")).size > MAX_WORDS) return false
        return OPENINGS.any { q.startsWith(it) } || REFERENCES.containsMatchIn(q)
    }
}
