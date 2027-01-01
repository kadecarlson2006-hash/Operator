package com.operator.core.camera

/**
 * Whether a question asks Operator to use the glasses' camera.
 *
 * Narrow on purpose. A missed one is asked again; a wrong one photographs a room nobody meant to
 * photograph. "What is this song" and "look at the time" are not about anything in view.
 */
object LookQuestion {
    private val ASKS = listOf(
        Regex("""\b(what|who) (am i|are we) looking at\b"""),
        Regex("""\bwhat (do|can) you see\b|\bcan you see (this|that|it)\b"""),
        Regex("""\b(what|who)('s| is| are)? (\w+ )?in front of me\b"""),
        Regex("""^(can you |could you |please )*(take a )?look at (this|that|these|it)( \w+)?[.?!]*$"""),
        Regex("""^(can you |could you |please )*(take|have) a look[.?!]*$|\btake a (photo|picture) (and|of this|of that)\b"""),
        Regex("""^(so |and |okay )?what('s| is| are) (this|that|these|those)( thing| here)?[.?!]*$"""),
        Regex("""\bwhat (kind|type|sort|brand|breed|colou?r) (of \w+ )?(is|are) (this|that|these|those)\b"""),
        Regex("""\b(read|translate) (this|that|these)( \w+)?( (to|for) me)?( (to|into) \w+)?[.?!]*$"""),
        Regex("""\bwhat does (this|that|it|the) (\w+ )?say[.?!]*$"""),
    )

    fun judge(question: String): Boolean = question.trim().lowercase().let { q -> ASKS.any { it.containsMatchIn(q) } }
}
