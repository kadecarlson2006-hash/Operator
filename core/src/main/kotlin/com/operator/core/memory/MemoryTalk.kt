package com.operator.core.memory

/** How "remember that ..." begins, for the computer, which stores it, and the phone, which keeps it from everybody else. */
object MemoryTalk {
    val POLITELY = Regex("""^(?:(?:please|okay|ok|hey|and|so|now|also|(?:can|could|would|will) you(?: please)?|i (?:want|need) you to|i'd like you to),?\s+)+""", RegexOption.IGNORE_CASE)

    /** Longest first, so "remember that" wins over "remember". */
    val TRIGGERS = listOf(
        "don't let me forget that", "dont let me forget that", "don't let me forget", "dont let me forget",
        "remember that", "remember this", "remember", "make a note that", "make a note of", "make a note",
        "note that", "store this", "store that", "keep in mind that", "keep in mind", "keep that in mind", "keep this in mind", "don't forget that", "dont forget that",
    ).sortedByDescending { it.length }

    /** Whether [request], without the name, begins as something to remember. It need not be whole. */
    fun begins(request: String): Boolean {
        val said = request.trim().replace(POLITELY, "").lowercase().replace('’', '\'')
        return TRIGGERS.any { said.startsWith(it) && said.getOrNull(it.length)?.isLetterOrDigit() != true }
    }
}
