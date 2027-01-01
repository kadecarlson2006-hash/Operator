package com.operator.core.decision

/** Whether the user wants the long answer. Everybody else gets one or two sentences. */
object AsksForMore {
    private val MORE = Regex(
        """\b(tell me (?:some |a (?:bit|little) )?more|say more|more (?:detail|details|about)|go on|keep going|continue|elaborate|what else|explain|in (?:more )?detail|""" +
            """step by step|walk me through|how do (?:i|you|we)|how to|instructions|recipe|directions|list (?:all|the|them|every)|all of them|the whole (?:thing|story)|read (?:it|this|that|me)|summari[sz]e|tell me (?:a|the) (?:story|joke))\b""",
        RegexOption.IGNORE_CASE,
    )

    fun judge(question: String): Boolean = MORE.containsMatchIn(question)

    const val SENTENCES = 2
    const val SENTENCES_WHEN_ASKED = 6
}
