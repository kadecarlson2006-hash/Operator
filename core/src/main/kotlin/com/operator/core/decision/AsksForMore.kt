package com.operator.core.decision

/** Whether the user wants the long answer. Everybody else gets one or two sentences. */
object AsksForMore {
    /** Nothing but a wish to hear more of what was just said. */
    private val GO_ON = Regex(
        """(?:(?:ok|okay|yes|yeah|please|and|so|well|no)[, ]+)*(?:(?:can|could|would) you (?:please )?)?""" +
            """(?:(?:tell me|give me|say) (?:some |a (?:bit|little) )?more(?: details?)?(?: (?:about|on) (?:that|this|it|them|him|her))?|more(?: details?)?|go on|keep going|continue|elaborate|expand on that|""" +
            """and then(?: what)?|then what|what else|anything else|why|why(?: is| was)? that|how come|(?:give me |tell me )?the (?:long|full) (?:version|story|answer)|in (?:more )?detail)(?:[, ]+(?:please|then))?""",
        RegexOption.IGNORE_CASE,
    )

    /** What takes more than two sentences to answer at all. */
    private val LONG = Regex(
        """\b(in (?:more |some )?detail|step by step|walk me through|how do (?:i|we)|how do you (?!spell|say|pronounce|feel|know|like|think|do)|how to (?!spell|say|pronounce)|instructions|recipe|directions|""" +
            """list (?:all|the|them|every)|the whole (?:thing|story)|read (?:it|this|that|me)|summari[sz]e|tell me (?:a|the) (?:story|joke))\b|^\W*(?:(?:can|could|would) you |please )*explain\b""",
        RegexOption.IGNORE_CASE,
    )

    fun goesOn(text: String): Boolean = text.trim { !it.isLetterOrDigit() }.let { GO_ON.matches(it) && !ENOUGH.containsMatchIn(it) }

    private val ENOUGH = Regex("""\bno more\b""", RegexOption.IGNORE_CASE)

    fun judge(question: String): Boolean = goesOn(question) || LONG.containsMatchIn(question)

    const val SENTENCES = 2
    const val SENTENCES_WHEN_ASKED = 6
}
