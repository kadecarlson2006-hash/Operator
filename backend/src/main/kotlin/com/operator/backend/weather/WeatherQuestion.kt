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

    /**
     * "At the lake", "on maui": somewhere, as opposed to "on Friday" or "in the morning". Whatever follows the preposition is somewhere
     * unless every word of it is about time, which is said so much more often that it has to be known. Broad on purpose: all a wrong
     * guess costs is hearing the town's name.
     */
    fun saysSomewhere(question: String): Boolean {
        val said = question.lowercase().replace('’', '\'').replace("at some point", "")
        if (THERE.containsMatchIn(said)) return true
        return PLACED.findAll(said).any { m ->
            val words = WORD.findAll(said.substring(m.range.last + 1).takeWhile { it !in ",.?!;" }).map { it.value }.takeWhile { it !in ENDS_IT }.toList()
            words.any { it !in SMALL && !isTime(it) } && words.last() != "day"
        }
    }

    private fun isTime(word: String): Boolean = word[0].isDigit() || word.removeSuffix("'s").let { it in TIMES || it.removeSuffix("s") in TIMES } || word.endsWith("teenth") || word.startsWith("twent") || word.startsWith("thirt")

    private val PLACED = Regex("""\b(?:at|on|in|near|around|by|over|up|down)\s+(?=\w)""")
    private val WORD = Regex("[\\p{L}\\p{N}']+")
    private val ENDS_IT = "at on in near around by over up down for and or if when with without will be is are was than then before after during because so but until till through from to about right outside there where while".split(' ').toSet()
    private val SMALL = "the this that my our an a of next last later early late all any some little i get past".split(' ').toSet()
    private val TIMES = (
        "bedtime birthday quarter noon midday midnight recess lunch lunchtime dinner dinnertime breakfast supper dawn dusk sunrise sunset christmas thanksgiving easter halloween new year valentine " +
            "spring summer fall autumn winter holiday season eve break now moment second minute hour day week weekend month today tonight tomorrow night evening morning afternoon time while bit few couple half meantime " +
            "monday tuesday wednesday thursday friday saturday sunday january february march april may june july august september october november december " +
            "one two three four five six seven eight nine ten eleven twelve first third fourth fifth sixth seventh eighth ninth tenth twelfth o'clock am pm " +
            // Not somewhere, or home itself.
            "home here us me it work school degree celsius fahrenheit average forecast general case kickoff kick off game halftime practice pickup news weather much like least most"
        ).split(' ').toSet()

    private val THERE = Regex("""\b(?:weather|rain(?:ing)?|snow(?:ing)?|hot|cold|warm|windy)(?: like)? there\b|\bacross the \w""")

    fun asksWhen(question: String): Boolean = WHEN.containsMatchIn(question.lowercase())
}
