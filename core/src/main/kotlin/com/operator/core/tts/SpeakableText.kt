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
    private val DEGREES = Regex("""\s?°\s?([FC])?(?![A-Za-z])""")
    private val MONEY = Regex("""\$(\d[\d,]*)(?:\.(\d\d)(?!\d)|(\.\d+))?(?:\s?(hundred|thousand|million|billion|trillion|[KMB])\b)?(-| (?=(?:bill|gift|coupon|fee|fine|ticket|tip)\b))?""", RegexOption.IGNORE_CASE)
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
        val (whole, cents, part, scale, before) = found.destructured
        val unit = if (before.isNotEmpty() || whole == "1" && cents.isEmpty() && part.isEmpty() && scale.isEmpty()) "dollar" else "dollars"
        val amount = whole + part + if (scale.isEmpty()) "" else " " + (SCALE[scale.lowercase()] ?: scale)
        return when {
            cents.isEmpty() || cents == "00" -> "$amount $unit$before"
            scale.isNotEmpty() -> "$whole.$cents ${SCALE[scale.lowercase()] ?: scale} $unit$before"
            whole == "0" -> "${cents.toInt()} cents"
            else -> "$amount $unit and ${cents.toInt()} cents"
        }
    }

    /** A voice reads "79°F" and "$5" in its own way, or not at all. */
    private fun symbols(text: String): String = text
        .replace(BELOW_ZERO, "minus ")
        .replace(DEGREES) { if (it.groupValues[1] == "C") " degrees Celsius" else " degrees" }
        .replace(MONEY, ::money)
        .replace(Regex("""(?<=\d)\s?%"""), " percent")
        .replace(Regex("""(percent|degrees)\s?[-–]\s?(?=\d)"""), "$1 to ")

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
