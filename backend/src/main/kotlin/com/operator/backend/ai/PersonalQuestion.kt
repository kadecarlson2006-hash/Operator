package com.operator.backend.ai

/**
 * Questions about the user's own life, whose answers are in memory if anywhere.
 *
 * "When is my dentist appointment" used to go to a search company, with memory switched off,
 * because of the words "when is".
 */
object PersonalQuestion {

    private val MINE = Regex("""\b(my|mine|our|ours)\b""")

    /** Nothing on the web can answer these, so they are never sent there. */
    private val PRIVATE = Regex(
        """\b(my|our) (\w+ )?(appointments?|calendar|schedule|meetings?|password|wife|husband|partner|kids?|son|daughter|mom|mother|dad|father|""" +
            """doctor|dentist|boss|birthday|anniversary|address|phone number|notes?|list|memory|memories)\b""" +
            """|\b(did|have|had) (i|we) (\w+ )?(say|said|tell|told|mention|mentioned|ask|asked|promise|promised|agree|agreed|decide|decided|park|parked|leave|put)\b""" +
            """|\b(i|we) (said|told|mentioned|promised|agreed|decided|parked)\b|\b(remind me|do you remember) (to|about|if|whether|my|our|(what|where|when|who|why|how|that) (i|we|my|our))\b""",
    )

    /** Look in memory first. */
    fun judge(question: String): Boolean = question.lowercase().let { MINE.containsMatchIn(it) || PRIVATE.containsMatchIn(it) }

    fun neverSearch(question: String): Boolean = PRIVATE.containsMatchIn(question.lowercase())
}
