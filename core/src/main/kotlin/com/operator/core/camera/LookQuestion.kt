package com.operator.core.camera

/**
 * Whether a question asks Operator to use the glasses' camera.
 *
 * The whole sentence has to be one of these. Looking for the words anywhere photographed a room
 * because somebody said "remind me to read this later" or "what do you see in him". A missed one is
 * asked again; a wrong one cannot be taken back. Whether the person asking used Operator's name is
 * checked separately, where that is known.
 */
object LookQuestion {
    private const val ONE = "(?:this|that|these|those)"

    /** Things that are looked at. "What is this song" and "what does the doctor say" are not. */
    private const val THING = "(?:thing|building|house|tree|plant|flower|mushroom|bird|animal|dog|cat|bug|insect|spider|snake|car|truck|plane|boat|" +
        "food|dish|fruit|vegetable|tool|part|bolt|screw|cable|connector|machine|device|place|mountain|statue|monument|bridge|painting|light|symbol|logo|rock|stone|fabric)s?"
    private const val WRITTEN = "(?:sign|label|menu|page|board|screen|display|plaque|notice|poster|box|package|packet|bottle|can|recipe|instructions|writing|text|gauge|meter|shelf)s?"

    private val ASKS = listOf(
        "(?:what|who) (?:am i|are we) looking at",
        "what (?:do|can) you see|describe what you see|tell me what you see",
        "(?:what|who)(?:'s|s| is| are) (?:this|that|it )?(?:right )?in front of (?:me|us)",
        "(?:take a )?look at $ONE(?: $THING| $WRITTEN)?",
        "(?:take|have) a look(?: at $ONE)?",
        "take a (?:photo|picture)(?: of $ONE(?: $THING| $WRITTEN)?)?",
        "(?:what|who)(?:'s|s| is| are) $ONE(?: $THING| $WRITTEN)?",
        "what (?:kind|type|sort|brand|breed|make|colou?r)(?: of)?(?: $THING)? (?:is|are) $ONE(?: $THING)?",
        "(?:describe|identify) $ONE(?: $THING)?",
        "(?:read|translate) (?:$ONE(?: $WRITTEN)?|(?:the|my) $WRITTEN)(?: (?:to|for) me)?(?: (?:to|into) \\w+)?",
        "what (?:does|do) (?:this|that|these|those)(?: $WRITTEN)? say|what does the $WRITTEN say",
        "what(?:'s|s| is) on (?:this|that|the) $WRITTEN",
        "how much (?:is|does) $ONE(?: cost)?",
        "is this(?: \\w+)? (?:expired|ripe|out of date)",
    ).joinToString("|")

    private val WHOLE = Regex(
        "(?:(?:can you|could you|would you|will you|please|okay|ok|so|and|now|just|hey) )*(?:$ASKS)" +
            "(?: (?:please|here|right now|now|over there|for me|to me))*",
    )

    fun judge(question: String): Boolean =
        WHOLE.matches(question.lowercase().replace('’', '\'').replace(",", "").trim { !it.isLetterOrDigit() })
}
