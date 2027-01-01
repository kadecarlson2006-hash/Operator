package com.operator.backend.weather

/**
 * Whether a question is about the weather ahead, and where.
 *
 * Shaped rather than a list of words: "who sang Purple Rain" and "how hot is the sun" are not
 * forecasts, and yesterday's weather is history, which a forecast service cannot answer.
 */
object WeatherQuestion {

    private val ABOUT_WEATHER = listOf(
        Regex("""\b(weather|forecast|umbrella|wind ?chill|heat index)\b"""),
        Regex("""(^(is|will|any)|\b(is|will) (it|there)|\b(going to|gonna|chance of|supposed to|expecting))\b[^.?!]*\b(rain|raining|rainy|snow|snowing|snowy|storm|storms|storming|thunderstorms?|hail|sleet|windy|humid)\b"""),
        Regex("""\bhow (hot|cold|warm|windy|humid|chilly) (is it|will it|it is|it's|does it|outside)\b"""),
        Regex("""\btemperature\b.*\b(outside|today|tonight|tomorrow|right now|in|like)\b"""),
        Regex("""\b(do|will|should) (i|we) need (a |my )?(coat|jacket)\b"""),
    )

    private val HISTORY = Regex("""\b(yesterday|last (night|week|month|year|summer|winter|spring|fall)|\d{4})\b""")

    /** A forecast only in name. */
    private val OTHER_FORECASTS = Regex("""\b(sales|revenue|earnings|budget|economic|market|weather (app|channel|report|service))\b""")

    /** Where a place stops and the rest of the sentence starts. */
    private const val AFTER_PLACE =
        """(?=\s+(?:today|tonight|tomorrow|this|right|now|on|next|like|going|gonna|be|is|at|over|for|later|during|around|look|looking|and|or|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b|\s*[?!;]|(?<!\bSt|\bFt|\bMt)\.(?:\s|$)|\s*$)"""

    private val PLACE = Regex("""\b(?:in|for|at|near|around)\s+((?:the\s+)?\p{L}[\p{L}.'\- ,]*?)$AFTER_PLACE""", RegexOption.IGNORE_CASE)

    /** "And Kansas City?" after a forecast. */
    private val PLACE_ALONE = Regex("""^(?:and|what about|how about)\s+(?:in\s+)?(\p{L}[\p{L}.'\- ,]*?)$AFTER_PLACE""", RegexOption.IGNORE_CASE)

    private val NOT_A_PLACE = Regex(
        """^(the|a|an|my|our|here|there|it|that|today|tonight|tomorrow|later|now|next|this|about|monday|tuesday|wednesday|thursday|friday|saturday|sunday|morning|afternoon|evening|town|outside|celsius|fahrenheit|degrees)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun judge(question: String): Boolean {
        val q = question.lowercase()
        if (HISTORY.containsMatchIn(q) || OTHER_FORECASTS.containsMatchIn(q)) return false
        return ABOUT_WEATHER.any { it.containsMatchIn(q) }
    }

    /** The place named, or null when none was: then it is wherever the user is. */
    fun place(question: String): String? =
        PLACE.findAll(question).map { it.groupValues[1] }.firstNotNullOfOrNull(::asPlace)

    /** The place in a follow-up that names nothing else. */
    fun placeInFollowUp(question: String): String? =
        place(question) ?: PLACE_ALONE.find(question.trim())?.groupValues?.get(1)?.let(::asPlace)

    private fun asPlace(raw: String): String? =
        raw.trim().trim(',', '.', ' ').takeIf { it.length in 2..60 && !NOT_A_PLACE.containsMatchIn(it) }
}
