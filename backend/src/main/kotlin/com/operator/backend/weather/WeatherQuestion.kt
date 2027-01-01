package com.operator.backend.weather

/**
 * Whether a question is about the weather ahead.
 *
 * Shaped rather than a list of words: "who sang Purple Rain" and "how hot is the sun" are not
 * forecasts, and yesterday's weather is history, which a forecast service cannot answer. Where it
 * is about is for [Places].
 */
object WeatherQuestion {

    private const val FEELS = """(?:hot|cold|warm|cool|chilly|freezing|sunny|cloudy|overcast|clear|windy|breezy|humid|muggy|foggy|icy|wet|nice)"""
    private const val FALLS = """(?:rain|raining|rainy|snow|snowing|snowy|storm|storms|storming|stormy|thunderstorms?|hail|sleet|freeze)"""

    private val ABOUT_WEATHER = listOf(
        Regex("""^(the )?(high|low|sunny|cloudy|hot|cold|humid|windy|icy|foggy|$FALLS)( out| outside)? (today|tonight|tomorrow|outside|right now|this (morning|afternoon|evening|weekend))[?.! ]*$"""),
        Regex("""\b(weather|forecast|wind ?chill|heat index|humidity)\b"""),
        Regex("""\b(what's|what is|what will) the (high|low|highs|lows|wind|winds)\b( (like|speed|be|for|going to be))?( (today|tonight|tomorrow|this|on|right now|outside|like|for)\b|[?.!]*$)"""),
        Regex("""\b(are|will|do) we (getting|get|going to get|expecting|expect|have|having) (any |some |more |much )?$FALLS\b"""),
        Regex("""\b(what's|what is) (today|tonight|tomorrow)'s (high|low|temperature|temp)\b|\bwhat temperature is it\b|\bhow's (today|tonight|tomorrow|the weekend) looking\b"""),
        Regex("""\bhow much (snow|rain) (will|are|is|do)\b|\bwill it thunder\b|\bwill there be (any |a )?(frost|fog|ice|thunder|lightning)\b"""),
        Regex("""\b(is|are) there (a |an |any )?(tornado(es)?|warnings?|watches|advisories|alerts?)( (today|tonight|right now|here|near|nearby|around|in|for|out|coming)\b.*)?[?.!]*$"""),
        Regex("""\b(today|tomorrow|tonight|weekend|week) (look|looking|going to look) like\b|\bsun(shine)? (come|coming|be) out\b"""),
        Regex("""\b(be|is it|it) a (really |very )?(nice|beautiful|hot|cold|warm|rainy|sunny|windy|snowy|lovely|good) (day|night|evening|weekend)( (today|tomorrow|out|outside|this)\b|[?.!]*$)"""),
        Regex("""(^(is|will|any)|\b(is|will) (it|there)|\b(going to|gonna|chance of|supposed to|expecting))\b[^.?!]*\b($FALLS|windy|humid)\b"""),
        Regex("""\b(when|what time) (will|does|is|do) [^.?!]*\b$FALLS\b"""),
        Regex("""\bhow (hot|cold|warm|windy|humid|chilly) (is it|will it|it is|it's|does it|outside)\b"""),
        Regex("""\b(is|will) it (be |get |going to be |gonna be )?(really |very |too |that )?$FEELS( (out|outside|in|there|today|tonight|tomorrow|this|right now|later|on|for (the|my|our))\b|[?.!]*$)"""),
        Regex("""\b(what's|what is|what will|what was) the (temperature|temp)\b|\b(temperature|temp)\b.*\b(outside|today|tonight|tomorrow|right now)\b"""),
        Regex("""\b(what's|what is|how's|how is) it (like |look |looking )?(outside|out there|out)\b"""),
        Regex("""\b(do|will|should|would) (i|we) (need|bring|wear|take|grab|pack) (a |an |my |our )?(heavy |light |rain )?(coat|jacket|raincoat|umbrella|sweater|gloves|sunscreen|shorts)\b"""),
        Regex("""\b(tornado|severe|thunderstorm|flood|storm|blizzard|winter|heat|wind|weather) (warnings?|watch|watches|advisory|advisories|alerts?)\b"""),
    )

    private val HISTORY = Regex("""\b(yesterday|last (night|week|month|year|summer|winter|spring|fall)|\d{4})\b""")

    /** Weather words about something else. */
    private val NOT_THE_SKY = Regex(
        """\b(sales|revenue|earnings|budget|economic|market) forecast\b|\bweather (app|channel|service)\b|\bweather (the|this|that) (storm|crisis|recession|downturn|scandal)\b|\bunder the weather\b""" +
            """|\bumbrella (policy|insurance|term|company|organi[sz]ation)\b|\b(the storm|storms?) (game|score|match|win|won|play|playing|beat|lose|lost)\b|\bthe storm\b.*\b(win|play|playing|beat|lose|score)\b""" +
            """|\b(on|of) (the )?(sun|moon|mars|venus|jupiter)\b|\b(hot|cold|warm) (is|are|was) (the )?(sun|moon|mars|venus|jupiter)\b|\b(space|oven|stove|grill|freezer|fridge|boil|boils|boiling|cook|cooked|chicken|steak|turkey|body|engine|cpu|pool)\b|\bin (here|there|(this|my|our)(?! (area|town|city|neighbou?rhood|part|weather|heat|cold|rain|snow))|the (house|room|car|garage|office|basement|attic))\b""",
    )

    /** What a follow-up must mention, if not a place, to still be about the weather. */
    private val WHEN = Regex(
        """\b(today|tonight|tomorrow|weekend|this week|next week|later|now|morning|afternoon|evening|noon|hour|hours|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""",
    )

    fun judge(question: String): Boolean {
        val q = Places.OPENING.replace(question, "").ifBlank { question }.lowercase().replace('’', '\'')
        if (HISTORY.containsMatchIn(q) || NOT_THE_SKY.containsMatchIn(q)) return false
        return ABOUT_WEATHER.any { it.containsMatchIn(q) }
    }

    /** "At the lake", "on maui": a place of some kind, as opposed to "on Friday" or "in the morning". Broad, because all it costs is hearing the town's name. */
    fun saysSomewhere(question: String): Boolean = question.lowercase().let { SOMEWHERE.containsMatchIn(it) || THERE.containsMatchIn(it) }

    /** "At Easter" and "on trash day", but not "at Easter Island" or "at the summer house". */
    private const val A_TIME =
        """(?:the |this |my |an |a )?(?:noon|midday|recess|lunch|dinner|breakfast|supper|dawn|dusk|sunrise|sunset|christmas|thanksgiving|easter|halloween|new year\S*|valentine\S*|spring|summer|fall|autumn|winter|[\w'’]+ day)""" +
            """(?: ?time)?(?: (?:day|eve|break|night|morning|afternoon|evening|weekend))?(?=\W*$|[,.?!]| (?:today|tonight|tomorrow|this|next|on|at|in|for|and|or|if|when|with|here|there|outside|be|is|will)\b)"""

    private val SOMEWHERE = Regex(
        """\b(at|on|in|near|around|by|over|up|down)\s+(?!$A_TIME)(?!(?:the |this |my |an |a )?(?:\d|one\b|two\b|three\b|four\b|five\b|six\b(?! flags)|seven\b|eight\b|nine\b|ten\b|eleven\b|twelve\b|few\b|couple\b|half\b|next\b|last\b|later\b|now\b|midnight|night|evening|morning|afternoon|moment|hours?\b|minutes?\b|days?\b|week|month|mon|tues|wednes|thurs|fri|satur|sun\b|sunday|today|tonight|tomorrow|all\b|time\b|home\b|house\b|here\b|degrees|celsius|fahrenheit|average|us\b|me\b|it\b|bit\b|work\b|school\b|bed|forecast|general|case\b|kick-?off|game day|halftime|january|february|march\b|april|may\b|june|july|august|september|october|november|december|first\b|second\b|third\b|fourth\b|fifth\b|sixth\b|seventh\b|eighth\b|ninth\b|tenth\b|\w+teenth\b|twent|thirt|weather\b|much\b|like\b)|and\b|or\b)[a-z]""",
    )

    private val THERE = Regex("""\b(?:weather|rain(?:ing)?|snow(?:ing)?|hot|cold|warm|windy)(?: like)? there\b|\bacross the \w""")

    fun asksWhen(question: String): Boolean = WHEN.containsMatchIn(question.lowercase())
}
