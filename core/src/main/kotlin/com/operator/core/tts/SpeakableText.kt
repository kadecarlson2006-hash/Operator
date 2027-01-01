package com.operator.core.tts

/**
 * Makes model output fit to be spoken.
 *
 * Live web search annotates answers with markdown citations -
 * `([forecast.weather.gov](https://forecast.weather.gov/zipcity.php?...))` on the first live
 * weather answer. On a screen that is a link; through the glasses it is a voice reading out
 * a URL, character by character, after the answer. The source is dropped rather than read:
 * the answer is what was asked for.
 */
object SpeakableText {

    private val LINK = """\[([^\]]*)]\((?:[^()\s]|\([^()\s]*\))*\)"""

    /** A parenthesised group made only of links: `([a](u))` or `([a](u), [b](v))`. */
    private val CITATION_GROUP = Regex("""\s*\(\s*$LINK(?:\s*[,;]\s*$LINK)*\s*\)""")
    private val INLINE_LINK = Regex(LINK)
    private val BARE_URL = Regex("""\s*\(?\s*https?://[^\s)]+\s*\)?""")
    private val SPACE_BEFORE_PUNCTUATION = Regex("""\s+([.,;:!?])""")
    private val RUNS_OF_SPACE = Regex("""[ \t]{2,}""")
    /** `**bold**` and `__bold__`: search answers bold dates and places, and TTS reads the marks. */
    private val EMPHASIS = Regex("""(\*\*|__)(.+?)\1""")

    /** `*so*`, `_so_` and code marks. A lone star, as in "4 * 5", stays. */
    private val SLANTED = Regex("""(?<![\w*])([*_`])(?=\S)([^*_`\n]+?)(?<=\S)\1(?![\w*])""")
    private val FENCE = Regex("""(?m)^\s*```\w*\s*$""")
    /** `[1]`, `[2, 3]` and the brackets some search answers use. */
    private val NOTE_MARK = Regex("""\s*(?:\[\d{1,2}(?:\s*[,–-]\s*\d{1,2})*]|【[^】]*】)""")
    private val LIST_MARK = Regex("""^\s*(?:#{1,6}|[-*•–]|\d{1,2}[.)])\s+""")
    private val ENDS = Regex("""[.!?:;,]$""")
    private val PICTURES = Regex("""[\x{1F000}-\x{1FAFF}\x{2600}-\x{27BF}\x{FE0F}\x{200D}]""")

    private val BELOW_ZERO = Regex("""(?<![\w.])[-−](?=\d+(?:\.\d+)?\s?°)""")
    private val ONE_DEGREE = Regex("""(?<![\d.,])1\s?°""")
    private val DEGREES = Regex("""\s?°(?:\s?([FC]))?(?![A-Za-z])""")
    private val WARMING = Regex("""(°\s?[FC]?)(?:[-–—](?=[-−]?\d)(?![-−]?\d+(?:\.\d+)?\s?%)|\s?[-–—]\s?(?=[-−]?\d+(?:\.\d+)?\s?°))""")
    private val DEGREE_RANGE = Regex("""(?<![\w.,-])(\d+)\s?[-–—]\s?(?=\d+\s?°)""")

    private const val NUMBER = """(?:\d{1,3}(?:,\d{3})+|\d+)"""
    private const val SCALES = """(?:\s?(hundred|thousand|million|billion|trillion|[KMB])\b)?"""
    private val MONEY = Regex("""([$€£])($NUMBER)?(?:\.(\d\d)(?!\d)|(\.\d+))?$SCALES(-(?=[A-Za-z])| (?=(?:bill|gift|coupon|fee|fine|ticket|tip)s?\b))?""", RegexOption.IGNORE_CASE)
    /** With spaces round it a dash is a range only between two prices: "$3.19 - 10 cents less" is not one. */
    private val PRICE_RANGE = Regex("""([$€£])($NUMBER)(\.\d+)?$SCALES(?:\s?[-–—]\s?\1|[-–—]|\sto\s\1(?=[\d.,]+\s?(?:hundred|thousand|million|billion|trillion|[KMB])\b))(?=($NUMBER)(\.\d+)?$SCALES)(?!\d+-\d)(?!\d[\d.,]*\s?(?:[ap]\.?m\b|(?:cent|second|minute|hour|day|mile|degree)s?\b))""", RegexOption.IGNORE_CASE)
    private val AMERICAN = Regex("""\bUS\$(?=[\d.])""")
    private val DECIMAL_COMMA = Regex("""€(\d+),(\d\d)(?![\d,])""")
    /** "$5/month". */
    private val EACH = Regex("""\b(dollars?|cents?|euros?|pounds?|pence|penny)\s?/\s?(?=[A-Za-z])""")
    private val PERCENT_RANGE = Regex("""(?<![\w.,$€£°-])(?<!\b(?:low|high|lows|highs) )(\d+(?:\.\d+)?)\s?[-–—]\s?(?=(\d+(?:\.\d+)?)\s?%)""")
    private val CENTS = Regex("""(?<![\d.])(\d+)\s?¢""")
    private val UNITS = mapOf("$" to listOf("dollar", "dollars", "cent", "cents"), "€" to listOf("euro", "euros", "cent", "cents"), "£" to listOf("pound", "pounds", "penny", "pence"))
    private val SCALE = mapOf("k" to "thousand", "m" to "million", "b" to "billion")

    /** A list is read as one sentence, a line at a time. */
    private fun lines(text: String): String {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.size < 2 && !text.startsWith("#")) return text
        val marked = lines.map { LIST_MARK.containsMatchIn(it) }
        return lines.mapIndexed { i, line ->
            val words = line.replace(LIST_MARK, "").trim()
            when {
                ENDS.containsMatchIn(words) -> words
                i == lines.lastIndex || !marked[i] || !marked[i + 1] -> "$words."
                else -> "$words,"
            }
        }.joinToString(" ")
    }

    private fun money(found: MatchResult): String {
        val sign = found.groupValues[1]
        val (whole, cents, part, scale, before) = found.groupValues.drop(2)
        if (whole.isEmpty() && cents.isEmpty() && part.isEmpty()) return found.value
        val (one, many, coin, coins) = UNITS.getValue(sign)
        val scaled = if (scale.isEmpty()) "" else " " + (SCALE[scale.lowercase()] ?: scale)
        val unit = if (before.isNotEmpty() || whole == "1" && part.isEmpty() && scale.isEmpty()) one else many
        val small = cents.toIntOrNull() ?: 0
        val coined = if (small == 1 || before.isNotEmpty() && coins == "cents") coin else coins
        return when {
            scale.isNotEmpty() && small > 0 -> "${whole.ifEmpty { "0" }}.$cents$scaled $unit$before"
            small == 0 -> "${whole.ifEmpty { "0" }}$part$scaled $unit$before"
            whole.isEmpty() || whole == "0" -> "$small $coined$before"
            else -> "$whole $unit and $small $coined$before"
        }
    }

    /** "$5-$10" is "5 to 10 dollars", and "$500-$1 million" is not "500 to 1 million". */
    private fun prices(found: MatchResult): String {
        val (sign, low, part, scale, high, highPart, highScale) = found.destructured
        fun number(text: String) = text.replace(",", "").toDouble()
        // "$20-5 left", "$3-2 at the half": the second is no price, or it would be the greater.
        if (!found.value.endsWith(sign) && scale.isEmpty() && highScale.isEmpty() && number(low + part) >= number(high + highPart)) return "$sign$low$part, "
        val shared = scale.isEmpty() && (part.isEmpty() || highScale.isNotEmpty()) && number(low + part) < number(high + highPart)
        return if (shared) "$low$part to $sign" else "$sign$low$part${if (scale.isEmpty()) "" else " $scale"} to $sign"
    }

    /** A voice reads "79°F" and "$5" in its own way, or not at all. */
    private fun symbols(text: String): String = text
        .replace(AMERICAN) { "$" }
        .replace(DECIMAL_COMMA, "€$1.$2")
        .replace(PERCENT_RANGE) { if (it.groupValues[1].toDouble() < it.groupValues[2].toDouble()) "${it.groupValues[1]} to " else it.value }
        .replace(WARMING, "$1 to ")
        .replace(DEGREE_RANGE, "$1 to ")
        .replace(BELOW_ZERO, "minus ")
        .replace(ONE_DEGREE, "1 degree°")
        .replace(Regex("""(?<=1 degree)°(?:\s?([FC]))?(?![A-Za-z])""")) { if (it.groupValues[1] == "C") " Celsius" else "" }
        .replace(DEGREES) { if (it.groupValues[1] == "C") " degrees Celsius" else " degrees" }
        .replace(PRICE_RANGE, ::prices)
        .replace(MONEY, ::money)
        .replace(EACH, "$1 per ")
        .replace(CENTS) { "${it.groupValues[1]} ${if (it.groupValues[1] == "1") "cent" else "cents"}" }
        .replace(Regex("""(?<=\d)\s?%"""), " percent")
        .replace(Regex("""([\d.]+) (percent|degrees)(?:[-–]|\s[-–]\s)(?=([\d.]+) \2(?! (?:colder|cooler|warmer|hotter|higher|lower|more|less|up|down)\b)( (?:above|below)\b)?)""")) {
            // "40 degrees - 8 degrees above average" says how much, and "30 degrees - 35 degrees below zero" from where to where.
            val (from, unit, to, beside) = it.destructured
            if (beside.isNotEmpty() && (to.toDoubleOrNull() ?: 0.0) < (from.toDoubleOrNull() ?: 0.0)) it.value else "$from $unit to "
        }

    fun clean(text: String): String {
        val cleaned = text
            .replace(FENCE, "")
            .replace(CITATION_GROUP, "")
            .replace(INLINE_LINK) { it.groupValues[1] }
            .replace(BARE_URL, " ")
            .replace(NOTE_MARK, "")
            .let(::lines)
            .replace(EMPHASIS) { it.groupValues[2] }
            .replace(SLANTED) { it.groupValues[2] }
            .replace(PICTURES, "")
            .let(::symbols)
            .replace(SPACE_BEFORE_PUNCTUATION, "$1")
            .replace(RUNS_OF_SPACE, " ")
            .trim()
        // Never turn something into nothing: an answer that was only a link is better read out
        // than silently dropped after the user asked for it.
        return cleaned.ifBlank { text.trim() }
    }
}
