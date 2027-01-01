package com.operator.core.tools

import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Something the phone can do by itself, with no model, no network and nothing to pay (ADR-061). */
sealed interface LocalRequest {
    data object TellTime : LocalRequest
    data object TellDate : LocalRequest

    /** [text] is null for a timer, and for a reminder that has not said what it is about. */
    data class Remind(val atMillis: Long, val text: String?, val timerMillis: Long? = null) : LocalRequest

    /** "Remind me to call Dana", with no time in it. */
    data class NeedsTime(val text: String) : LocalRequest

    /** "Today at nine", said at noon. */
    data class Passed(val text: String?) : LocalRequest
    data object NeedsLength : LocalRequest

    /** A day this cannot do. Said, so that a model does not promise it instead. */
    data object TooFar : LocalRequest
    data object CancelReminders : LocalRequest
    data object TimeLeft : LocalRequest

    /** Stop speaking up unasked for a while. */
    data class Quiet(val millis: Long) : LocalRequest
}

/**
 * Recognises those, from how they are said. Anything not clearly one is null and goes to the model,
 * which is told that it cannot do them.
 */
object LocalRequests {
    private val NUMBERS = (
        "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(' ')
            .mapIndexed { i, w -> w to i } + "twenty thirty forty fifty sixty seventy eighty ninety".split(' ').mapIndexed { i, w -> w to (i + 2) * 10 }
        ).toMap()
    private val ONES = "one|two|three|four|five|six|seven|eight|nine"
    private val QUANTITY = """(\d+(?:\.\d+)?|(?:twenty|thirty|forty|fifty|sixty|seventy|eighty|ninety)(?:[ -](?:$ONES))?|ten|eleven|twelve|\w+teen|$ONES|a couple(?: of)?|an?)"""
    private const val UNIT = "(second|sec|minute|min|hour|hr|day)s?"
    private val PART = """$QUANTITY( and a half)?[ -]$UNIT( and a half)?"""
    private val LENGTH = """(?:half an hour|(?:a )?quarter of an hour|$PART(?:,? (?:and )?$PART)?)"""
    private val HOUR = """\d{1,2}|$ONES|ten|eleven|twelve"""
    private val TIME = """(?:(?<word>noon|midnight)|(?<hour>$HOUR)(?:[: ](?<minute>[0-5]\d|oh (?:$ONES)|(?:twenty|thirty|forty|fifty)(?:[ -](?:$ONES))?|ten|\w+teen))?(?: ?o'?clock)?(?: ?(?<half>[ap])\.?m\b\.?)?)"""
    private const val PART_OF_DAY = "morning|afternoon|evening|night"
    private val AT = """(?:(?<day>today|tomorrow|tonight)(?: (?<part>$PART_OF_DAY))? )?(?:at|ALARM) $TIME(?: (?:(?<later>today|tomorrow|tonight)|in the|this))?(?: (?<laterpart>$PART_OF_DAY))?(?=$|,| to\b| that\b| about\b)"""

    private val IN = Regex("""\bin (?:about )?(?<length>$LENGTH)\b|\b(?<from>$LENGTH) from now\b""")
    private val AT_TIME = Regex("""\b""" + AT.replace("|ALARM", ""))
    private val ALARM_TIME = Regex("""\b""" + AT.replace("ALARM", "for"))
    private val ONE_PART = Regex("""\b$PART\b""")
    private val JUST_LENGTH = Regex("(?:for )?($LENGTH)")
    private val OTHER_DAY = Regex("""\b(?:mon|tues|wednes|thurs|fri|satur|sun)day\b|\bnext (?:week|month|year)\b""")

    private val POLITE = Regex("""^(?:(?:please|can you|could you|would you|will you|okay|ok|and|now|hey|i want you to|i need you to),? )+""")
    private const val WHAT_FOR = "(?: (?:for|to) .+)?"
    private val TIMER = listOf(
        Regex("""(?:(?:set|start|make|give)(?: me)? )?(?:an? |another )?(?<length>$LENGTH) timer$WHAT_FOR"""),
        Regex("""(?:(?:set|start|make|give)(?: me)? )?(?:an? |another )?timer (?:for |of )?(?<length>$LENGTH)$WHAT_FOR"""),
        Regex("""(?:time|count down) (?<length>$LENGTH)"""),
    )
    private val TIMER_WITHOUT = Regex("""(?:set|start)(?: me)? (?:an? |another )?timer(?: for)?""")
    private val ALARM = Regex("""(?:set|make)(?: me)? an? alarm\b.*|wake me(?: up)?\b.*""")
    private val REMIND = Regex("""remind me\b(.*)""")
    /** "Remind me what the score was" asks a question. */
    private val REMIND_OF_A_FACT = Regex("""^ (?:what|who|whom|whose|where|when|why|how|which|if|whether|of)\b""")
    private val CANCEL = Regex("""(?:cancel|stop|delete|clear|turn off|remove) (?:the|my|that|all|all my|all the|this|every) (?:\w+ )?(?:timer|reminder|alarm)s?""")
    private val LEFT = Regex("""how (?:much time|much longer|long|much) (?:is |do i have |does it have )?(?:left|remaining)?(?: ?(?:on|for|in) (?:the|my) (?:timer|reminder|alarm))?""")
    private val TIME_NOW = Regex("""(?:what time is it|what(?:'s| is) the time|tell me the time|do you (?:have|know) the time|what time do you have)(?: (?:now|right now|here|please))*""")
    private val DATE_NOW = Regex("""(?:what(?:'s| is) (?:the |today's )date|what day (?:of the week )?is (?:it|today)|what(?:'s| is) today|tell me the date)(?: (?:now|today|please))*""")
    private val QUIET = Regex("""(?:be quiet|stay quiet|keep quiet|quiet|don't talk|don't say anything|stop talking|hush|shush|no comments?)(?: please)? for (?:the next )?(?<length>$LENGTH|an hour)""")

    private const val LONGEST_MILLIS = 7 * 86_400_000L

    fun parse(said: String, now: ZonedDateTime): LocalRequest? {
        val plain = said.replace('’', '\'').trim().trimEnd('.', '?', '!', ' ').replace(Regex("""\s+"""), " ")
        val lower = plain.lowercase()
        // The same length as what was said, so that the words of a reminder can be cut from it.
        if (lower.length != plain.length) return null
        val skipped = POLITE.find(lower)?.value?.length ?: 0
        val text = plain.drop(skipped)
        val q = lower.drop(skipped).removeSuffix(" please")

        if (TIME_NOW.matches(q)) return LocalRequest.TellTime
        if (DATE_NOW.matches(q)) return LocalRequest.TellDate
        QUIET.matchEntire(q)?.let { m -> return length(m.groups["length"]!!.value)?.let(LocalRequest::Quiet) }
        if (CANCEL.matches(q)) return LocalRequest.CancelReminders
        if (LEFT.matches(q) && ("left" in q || "remaining" in q || "longer" in q || "timer" in q)) return LocalRequest.TimeLeft
        if (TIMER_WITHOUT.matches(q)) return LocalRequest.NeedsLength
        TIMER.firstNotNullOfOrNull { it.matchEntire(q) }?.let { m ->
            val millis = length(m.groups["length"]!!.value) ?: return null
            return if (millis > LONGEST_MILLIS) LocalRequest.TooFar else LocalRequest.Remind(now.toInstant().toEpochMilli() + millis, null, timerMillis = millis)
        }
        if (ALARM.matches(q)) return whenIn(q, now, ALARM_TIME)?.first?.let { LocalRequest.Remind(it, "wake up".takeIf { q.startsWith("wake") } ?: "your alarm") }
            ?: if (OTHER_DAY.containsMatchIn(q)) LocalRequest.TooFar else LocalRequest.NeedsTime("your alarm")
        val rest = REMIND.matchEntire(q)?.groupValues?.get(1) ?: return null
        if (REMIND_OF_A_FACT.containsMatchIn(rest)) return null

        val offset = q.length - rest.length
        val found = whenIn(rest, now, AT_TIME)
        // An "in ten minutes" settles it. Otherwise "on Friday at three" must not become today at three.
        if (OTHER_DAY.containsMatchIn(rest) && (found == null || !IN.containsMatchIn(rest))) return LocalRequest.TooFar
        val original = text.drop(offset).take(rest.length)
        if (found == null) AT_TIME.find(rest)?.let { return LocalRequest.Passed(about(original.removeRange(it.range))) }
        if (found == null) return about(original)?.let(LocalRequest::NeedsTime)
        val (at, where) = found
        if (at - now.toInstant().toEpochMilli() > LONGEST_MILLIS) return LocalRequest.TooFar
        return LocalRequest.Remind(at, about(original.removeRange(where)))
    }

    /** A time said on its own, in answer to "When?" or "For how long?". */
    fun time(said: String, now: ZonedDateTime): Long? {
        val q = said.lowercase().replace('’', '\'').trim { !it.isLetterOrDigit() }
        JUST_LENGTH.matchEntire(q)?.let { m -> return length(m.groupValues[1])?.let { now.toInstant().toEpochMilli() + it } }
        return whenIn(q, now, AT_TIME)?.first ?: whenIn("at $q", now, AT_TIME)?.first
    }

    private fun whenIn(q: String, now: ZonedDateTime, atTime: Regex): Pair<Long, IntRange>? {
        IN.find(q)?.let { m ->
            val millis = length((m.groups["length"] ?: m.groups["from"])!!.value) ?: return null
            return now.toInstant().toEpochMilli() + millis to m.range
        }
        val m = atTime.find(q) ?: return null
        return clock(m, now)?.let { it.toInstant().toEpochMilli() to m.range }
    }

    private fun clock(m: MatchResult, now: ZonedDateTime): ZonedDateTime? {
        val day = (m.groups["day"] ?: m.groups["later"])?.value
        val part = (m.groups["part"] ?: m.groups["laterpart"])?.value
        val first = now.toLocalDate().plusDays(if (day == "tomorrow") 1 else 0)
        val word = m.groups["word"]?.value
        val hour = if (word != null) 12 else number(m.groups["hour"]!!.value) ?: return null
        val minute = m.groups["minute"]?.value?.let { number(it.removePrefix("oh ")) } ?: 0
        if (hour > 23 || minute > 59) return null
        val afternoon = when {
            word == "noon" -> true
            word == "midnight" -> false
            m.groups["half"] != null -> m.groups["half"]!!.value == "p"
            part == "morning" -> false
            part != null || day == "tonight" -> hour != 12 || part == "afternoon"
            day == "tomorrow" -> hour !in 7..11
            else -> null
        }
        val hours = if (hour > 12 || hour == 0) listOf(hour) else if (afternoon == null) listOf(hour % 12, hour % 12 + 12) else listOf(hour % 12 + if (afternoon) 12 else 0)
        // Without a day it is the next time a clock reads that. Midnight tonight is tomorrow's.
        val days = if (day == null || word == "midnight" || day == "tonight" && hours == listOf(0)) listOf(0L, 1L) else listOf(0L)
        return days.flatMap { d -> hours.map { h -> first.plusDays(d).atTime(LocalTime.of(h, minute)).atZone(now.zone) } }.firstOrNull { it.isAfter(now) }
    }

    private fun length(text: String): Long? {
        if (text == "half an hour") return 1_800_000
        if (text.endsWith("quarter of an hour")) return 900_000
        var total = 0.0
        ONE_PART.findAll(text).forEach { m ->
            val (n, halfBefore, unit, halfAfter) = m.destructured
            val amount = (if (n == "a" || n == "an") 1.0 else if (n.startsWith("a couple")) 2.0 else n.toDoubleOrNull() ?: number(n)?.toDouble() ?: return null) +
                if (halfBefore.isNotEmpty() || halfAfter.isNotEmpty()) 0.5 else 0.0
            total += amount * when (unit.first()) { 's' -> 1_000.0; 'm' -> 60_000.0; 'h' -> 3_600_000.0; else -> 86_400_000.0 }
        }
        return total.toLong().takeIf { it > 0 }
    }

    private fun number(text: String): Int? = text.toIntOrNull() ?: text.split(' ', '-').map { NUMBERS[it] ?: return null }.sum()

    private fun about(text: String): String? = text.replace(Regex("""\s+"""), " ").trim(' ', ',', '.')
        .replace(Regex("""^(?:to|that|about)\b,? ?""", RegexOption.IGNORE_CASE), "").trim(' ', ',').ifEmpty { null }?.let(SecondPerson::of)

    private val CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val DATE = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US)

    fun sayTime(at: ZonedDateTime): String = at.format(CLOCK)
    fun sayDate(at: ZonedDateTime): String = at.format(DATE)

    /** "1 hour and 30 minutes". Seconds only when there is nothing longer to say. */
    fun sayLength(millis: Long): String {
        val seconds = (millis + 500) / 1_000
        fun of(n: Long, unit: String) = if (n == 0L) null else "$n $unit${if (n == 1L) "" else "s"}"
        if (seconds < 60) return of(maxOf(seconds, 1), "second")!!
        if (seconds < 300 && seconds % 60 != 0L) return listOfNotNull(of(seconds / 60, "minute"), of(seconds % 60, "second")).joinToString(" and ")
        val minutes = (seconds + 30) / 60
        return listOfNotNull(of(minutes / 1_440, "day"), of(minutes / 60 % 24, "hour"), of(minutes % 60, "minute")).joinToString(" and ")
    }
}

/** What the user said about themselves, as it is said back to them. */
object SecondPerson {
    private val SWAPS = mapOf("my" to "your", "mine" to "yours", "me" to "you", "i" to "you", "i'm" to "you're", "i've" to "you've", "i'll" to "you'll", "myself" to "yourself")
    /** Not every "am": "9 am" is a time. */
    private val I_AM = Regex("""\b(?:i am|am i)\b""", RegexOption.IGNORE_CASE)
    private val WORDS = Regex("""\b[\p{L}']+\b""")

    fun of(text: String): String = WORDS.replace(I_AM.replace(text.replace('’', '\'')) { if (it.value.startsWith("i", true)) "I are" else "are I" }) { m ->
        val swap = SWAPS[m.value.lowercase()] ?: return@replace m.value
        if (m.range.first == 0 && m.value[0].isUpperCase()) swap.replaceFirstChar(Char::titlecase) else swap
    }
}
