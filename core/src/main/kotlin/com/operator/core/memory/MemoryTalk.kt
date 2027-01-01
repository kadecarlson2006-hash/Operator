package com.operator.core.memory

import com.operator.core.conversation.ConversationTracker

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

    val IS = Regex("""\b(is|are|was|has|needs|likes)\b""", RegexOption.IGNORE_CASE)
    val NOTHING_SAID = Regex("""^(for (me|us|later|next time)|down|it|this|that|me|everything|all of (it|that))( please| for me| down| later)*$""", RegexOption.IGNORE_CASE)
    val LEFT_HANGING = setOf("is", "was", "were", "at", "the", "a", "an", "my", "our", "of", "and", "or", "because")
    val NEEDS_A_VALUE = setOf("birthday", "anniversary", "code", "password", "pin", "number", "address", "appointment", "name", "size")

    const val WHOLE_THING = "Tell me the whole thing"

    /** How long the rest of a memory is waited for, on the phone and on the computer. */
    const val REST_MILLIS = 30_000L

    /** The computer starts to count a little before the phone does, which decides. */
    const val REST_ON_COMPUTER_MILLIS = REST_MILLIS + 10_000L

    /**
     * "Remember the Alamo?" is for anybody to go on with. A question mark alone does not make it so: the transcriber puts one after
     * "remember that my pin is 123" too.
     */
    fun reminisces(request: String): Boolean {
        val said = request.trim().replace(POLITELY, "").lowercase().replace('’', '\'')
        if (TRIGGERS.firstOrNull { said.startsWith(it) } != "remember" || SOMEBODYS.containsMatchIn(said)) return false
        return said.endsWith("?") && !IS.containsMatchIn(said) || REMEMBER_WHEN.containsMatchIn(said)
    }

    private val SOMEBODYS = Regex("""\b(?:my|mine|our|ours)\b|\d""")
    private val REMEMBER_WHEN = Regex("""^remember (?:when|what|who|where|why|how)\b""")

    /** "My pin is", without the "remember that". */
    private fun about(request: String): String {
        val said = request.trim().replace(POLITELY, "")
        val lower = said.lowercase().replace('’', '\'')
        val trigger = TRIGGERS.firstOrNull { lower.startsWith(it) } ?: return ""
        return said.substring(trigger.length).trim(' ', ',', ':', '.')
    }

    /** Whether the command stops before it has said anything to keep, so that the next breath is likely more of it. */
    fun hangs(request: String): Boolean {
        val words = about(request).lowercase().split(' ').filter { it.isNotEmpty() }
        return words.size <= 2 || words.last() in LEFT_HANGING || words.last() in NEEDS_A_VALUE && !IS.containsMatchIn(about(request))
    }

    /**
     * The whole command, when [rest] is what was missing from [begun]: "it's May third", or "123" where a value was next. Null for anything
     * else, which is something else the user wants. Taking whatever came next stored "my wife's birthday text Sarah I'm running late".
     */
    fun completed(begun: String, rest: String): String? {
        val start = begun.trim().trimEnd('.', ',', ' ')
        val said = rest.trim().trimEnd('.', ' ')
        val about = about(begun)
        if (about.isBlank() || NOTHING_SAID.containsMatchIn(about) || said.endsWith("?") || begins(said)) return null
        if (said.startsWith("$about ", ignoreCase = true)) return "remember that $said"
        val last = about.lowercase().substringAfterLast(' ')
        val verb = last in setOf("is", "are", "was", "were")
        IT_IS.find(said)?.let { m ->
            val value = said.substring(m.range.last + 1)
            val joint = m.groupValues[1].lowercase().takeIf { it in setOf("are", "was", "were") } ?: "is"
            return if (value.isBlank()) null else if (verb) "$start $value" else "$start $joint $value"
        }
        if (last !in LEFT_HANGING && last !in NEEDS_A_VALUE) return null
        if (said.split(' ').size > MOST_WORDS_IN_A_VALUE || NO_VALUE.containsMatchIn(said) || ConversationTracker.soundsLikeARequest(said)) return null
        return if (last in LEFT_HANGING) "$start $said" else "$start is $said"
    }

    private const val MOST_WORDS_IN_A_VALUE = 4
    private val IT_IS = Regex("""^(it['’]?s|it is|that['’]s|that is|is|are|was|were)\s+""", RegexOption.IGNORE_CASE)
    private val NO_VALUE = Regex("""^(?:i|i['’]\w+|we|you|he|she|they|the|hold|hang|wait|not|no|nope|yes|yeah|yep|okay|ok|alright|sure|good|let|never|text|send|email|turn|open|stop|thanks|thank|hello|hey|hi|one (?:sec|second|moment|minute)|just|later|sorry|actually|please|forget|don['’]t|cancel|undo)\b""", RegexOption.IGNORE_CASE)
}
