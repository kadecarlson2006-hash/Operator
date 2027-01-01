package com.operator.core.tools

import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Something the phone can do by itself, with no model, no network and nothing to pay (ADR-061). */
sealed interface LocalRequest {
    data object TellTime : LocalRequest
    data object TellDate : LocalRequest
    data object TellYear : LocalRequest

    /** "Can you hear me?" That it was understood is the answer. */
    data object CanYouHear : LocalRequest

    /** [text] is null for a timer, and for a reminder that has not said what it is about. */
    data class Remind(val atMillis: Long, val text: String?, val timerMillis: Long? = null, val alarm: Boolean = false) : LocalRequest

    /** "Remind me tomorrow to call Dana", with no time in it. [day] is kept for when it comes. */
    data class NeedsTime(val text: String?, val day: String? = null, val alarm: Boolean = false) : LocalRequest

    /** "Today at nine", said at noon. */
    data class Passed(val text: String?) : LocalRequest
    data object NeedsLength : LocalRequest

    /** A day this cannot do. Said, so that a model does not promise it instead. */
    data object TooFar : LocalRequest
    /** "Every day at nine". */
    data object Repeats : LocalRequest

    /** "At eight and at nine". */
    data object TwoTimes : LocalRequest

    /** [kind] is null for all kinds. [about] are words that the one meant has in it. Without [all] only one may go. */
    data class Cancel(val kind: Kind? = null, val all: Boolean = false, val about: List<String> = emptyList()) : LocalRequest
    data class ListReminders(val kind: Kind? = null) : LocalRequest
    data object TimeLeft : LocalRequest

    /** Stop speaking up unasked for a while. */
    data class Quiet(val millis: Long) : LocalRequest

    enum class Kind { TIMER, REMINDER, ALARM }

    /** Whether anybody may ask it. The rest change something or read it out, and need Operator's name. */
    val harmless: Boolean get() = this == TellTime || this == TellDate || this == TellYear || this == TimeLeft || this == CanYouHear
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
    private val AT = """(?:(?:(?<day>today|tomorrow|tonight)(?: (?<part>$PART_OF_DAY))?|this (?<thispart>$PART_OF_DAY)) )?(?:at|ALARM) $TIME(?: (?:(?<later>today|tomorrow|tonight)|in the|(?<of>this)))?(?: (?<laterpart>$PART_OF_DAY))?(?=$|,| to\b| that\b| about\b)"""

    private val IN = Regex("""\bin (?:about )?(?<length>$LENGTH)\b|\b(?<from>$LENGTH) from now\b""")
    private val AT_TIME = Regex("""\b""" + AT.replace("|ALARM", ""))
    private val ALARM_TIME = Regex("""\b""" + AT.replace("ALARM", "for"))
    private val ONE_PART = Regex("""\b$PART\b""")
    private val JUST_LENGTH = Regex("(?:for )?($LENGTH)")
    private val OTHER_DAY = Regex("""\b(?:mon|tues|wednes|thurs|fri|satur|sun)day\b|\bnext (?:week|month|year)\b|\bday after tomorrow\b|\bin (?:about )?(?:an?|a few|a couple(?: of)?|\d+|ten|eleven|twelve|$ONES) (?:week|month|year)s?\b""")

    private val POLITE = Regex("""^(?:(?:please|can you|could you|would you|will you|okay|ok|and|now|so|well|hey|i want you to|i need you to),? )+""")
    private const val WHAT_FOR = "(?: (?:for|to) .+)?"
    private val TIMER = listOf(
        Regex("""(?:(?:set|start|make|give)(?: me)? )?(?:an? |another )?(?<length>$LENGTH) timer$WHAT_FOR"""),
        Regex("""(?:(?:set|start|make|give)(?: me)? )?(?:an? |another )?timer (?:for |of )?(?<length>$LENGTH)$WHAT_FOR"""),
        Regex("""(?:time|count down) (?<length>$LENGTH)"""),
    )
    private val TIMER_WITHOUT = Regex("""(?:set|start)(?: me)? (?:an? |another )?timer(?: for)?""")
    /** "Set a timer for ten". Minutes, and said back. */
    private val TIMER_BARE = Regex("""(?:set|start)(?: me)? (?:an? |another )?timer for (?<number>\d{1,3}|(?:twenty|thirty|forty|fifty)(?:[ -](?:$ONES))?|ten|eleven|twelve|\w+teen|$ONES)""")
    private val ROUGHLY = Regex("""\b(for|of|in) (?:like|about|around|maybe|roughly) """)
    private val ALARM = Regex("""(?:set|make)(?: me)? an? alarm\b.*|wake me(?: up)?\b.*""")
    private val REMIND = Regex("""(?:remind me\b|(?<set>(?:set|make|create|add)(?: me)? an? reminder\b)|(?:remember|don't forget|don't let me forget)(?= to\b))(?<rest>.*)""")
    private val EVERY = Regex("""\bevery (?:single )?(?:day|morning|afternoon|evening|night|week|weekday|month|hour|other|\w+day)\b|\bdaily\b|\beach (?:day|morning|night|week)\b""")
    private val SECOND_TIME = Regex("""\bat (?:$HOUR)\b.* and at (?:$HOUR|noon|midnight)\b""")
    private const val DAY = """(?:(?:today|tomorrow|tonight)(?: (?:$PART_OF_DAY))?|(?:this|in the) (?:$PART_OF_DAY))"""
    /** The day, said without a time: first or last, and not "buy milk for tomorrow". */
    private val DAY_ALONE = Regex("""^ $DAY(?= )|(?<!\bfor|\babout|\bby) $DAY$""")
    private val HAS_DAY = Regex("""\b(?:today|tomorrow|tonight)\b""")
    /** "Remind me what the score was" asks a question. */
    private val REMIND_OF_A_FACT = Regex("""^ (?:what|who|whom|whose|where|when|why|how|which|if|whether|of)\b""")
    private val CANCEL = Regex("""(?:cancel|stop|delete|clear|turn off|remove) (?<which>all(?: of)? (?:my|the)|all|every|the|my|that|this) (?<word>[\w' -]+? )?(?<kind>timer|reminder|alarm)(?<many>s)?(?: (?:to|for|about) (?<about>.+))?""")
    private val LIST = Regex("""(?:what|which) (?<a>timer|reminder|alarm)s? (?:do i have|have i got|are (?:set|there|running|on))(?: set| running)?|(?:list|read|read me|tell me|what are) my (?<b>timer|reminder|alarm)s|(?:do i have|are there|have i got) any (?<c>timer|reminder|alarm)s(?: set| running)?""")
    private val ALL_OF_THEM = Regex("""cancel (?:everything|them all|all of them)""")
    private val LEFT = Regex("""how (?:much time|much longer|long|much) (?:is |do i have |does it have )?(?:left|remaining)?(?: ?(?:on|for|in) (?:the|my) (?:timer|reminder|alarm))?""")
    private val TIME_NOW = Regex("""(?:what time is it|what(?:'s| is) the (?:current )?time|tell me the time|do you (?:have|know) the time|what time do you have)(?: (?:now|right now|here|please))*""")
    private val DATE_NOW = Regex("""(?:what(?:'s| is) (?:the |today's )date|what day (?:of the week )?is (?:it|today)|what(?:'s| is) today|tell me the date)(?: (?:now|today|please))*""")
    private val CAN_YOU_HEAR = Regex("""(?:(?:can|do) you )?hear me(?: (?:now|okay|ok))?|are you (?:there|listening)""")
    private val MUTE = Regex("""(?:please )?(?:mute(?: yourself| the (?:mic|microphone))?|stop listening|go to sleep)(?: now)?(?: please)?""")

    /** "Operator, mute." Kept apart from the rest because nothing may be said in reply. */
    fun isMute(question: String): Boolean = MUTE.matches(question.lowercase().trim { !it.isLetterOrDigit() })

    private val YEAR_NOW = Regex("""what year is (?:it|this)""")
    private val QUIET = Regex("""(?:be quiet|stay quiet|keep quiet|quiet|don't talk|don't say anything|stop talking|hush|shush|no comments?)(?: please)? for (?:the next )?(?<length>$LENGTH|an hour)""")

    private val SAYS_WHEN = setOf("is", "are", "starts", "begins", "leaves", "ends", "opens", "closes")
    const val WAKE_UP = "wake up"
    private val WORDS = Regex("""[\w']+""")
    private val LITTLE = setOf("the", "a", "an", "my", "to", "for", "about", "of", "and", "at", "other")
    private const val WAKING = 7
    private const val EARLIEST_ALARM = 3
    private const val LONGEST_MILLIS = 7 * 86_400_000L

    /** Said to be remembered or forgotten, which the backend does. */
    private val MEMORY = Regex("""(?:remember|forget|make a note|note that|store th|keep (?:that |this )?in mind|don't forget that|don't let me forget)\b.*""")

    /** Whether doing this changes something, and so is worth a moment's wait for the rest of the sentence. */
    fun changes(said: String, now: ZonedDateTime): Boolean =
        parse(said, now)?.let { !it.harmless } ?: MEMORY.matches(said.lowercase().replace('’', '\'').trim().replace(POLITE, ""))

    fun parse(said: String, now: ZonedDateTime): LocalRequest? {
        val plain = inNumbers(said.replace('’', '\'').trim().trimEnd('.', '?', '!', ' ').replace(Regex("""\s+"""), " "))
        val lower = plain.lowercase()
        // The same length as what was said, so that the words of a reminder can be cut from it.
        if (lower.length != plain.length) return null
        val skipped = POLITE.find(lower)?.value?.length ?: 0
        val text = plain.drop(skipped)
        val q = lower.drop(skipped).removeSuffix(" please").trimEnd(',')

        if (TIME_NOW.matches(q)) return LocalRequest.TellTime
        if (CAN_YOU_HEAR.matches(q)) return LocalRequest.CanYouHear
        if (DATE_NOW.matches(q)) return LocalRequest.TellDate
        if (YEAR_NOW.matches(q)) return LocalRequest.TellYear
        QUIET.matchEntire(q)?.let { m -> return length(m.groups["length"]!!.value)?.let(LocalRequest::Quiet) }
        if (ALL_OF_THEM.matches(q)) return LocalRequest.Cancel(all = true)
        CANCEL.matchEntire(q)?.let { m ->
            val about = listOfNotNull(m.groups["word"], m.groups["about"]).flatMap { WORDS.findAll(it.value).map { w -> w.value }.toList() }
                .filter { it !in LITTLE }.map { NUMBERS[it]?.toString() ?: it }
            val which = m.groups["which"]!!.value
            return LocalRequest.Cancel(kind(m.groups["kind"]!!.value), all = about.isEmpty() && (which.startsWith("all") || which == "every" || m.groups["many"] != null), about)
        }
        LIST.matchEntire(q)?.let { m -> return LocalRequest.ListReminders(kind((m.groups["a"] ?: m.groups["b"] ?: m.groups["c"])!!.value)) }
        if (LEFT.matches(q) && ("left" in q || "remaining" in q || "longer" in q || "timer" in q)) return LocalRequest.TimeLeft
        if (TIMER_WITHOUT.matches(q)) return LocalRequest.NeedsLength
        TIMER_BARE.matchEntire(ROUGHLY.replace(q, "$1 "))?.let { m -> return timer(number(m.groups["number"]!!.value)!! * 60_000L, now) }
        TIMER.firstNotNullOfOrNull { it.matchEntire(ROUGHLY.replace(q, "$1 ")) }?.let { m ->
            val millis = length(m.groups["length"]!!.value) ?: return null
            return timer(millis, now)
        }
        if (ALARM.matches(q)) {
            if (EVERY.containsMatchIn(q)) return LocalRequest.Repeats
            // Before the time is looked for: "Monday at six" is not today at six.
            if (OTHER_DAY.containsMatchIn(q) && !IN.containsMatchIn(q)) return LocalRequest.TooFar
            val wake = q.startsWith("wake")
            val text = if (wake) WAKE_UP else null
            return whenIn(q, now, ALARM_TIME, wake, alarm = true)?.first?.let { LocalRequest.Remind(it, text, alarm = true) }
                ?: LocalRequest.NeedsTime(text, HAS_DAY.find(q)?.value, alarm = true)
        }
        val reminder = REMIND.matchEntire(q) ?: return null
        val rest = reminder.groups["rest"]!!.value
        val set = reminder.groups["set"] != null
        if (REMIND_OF_A_FACT.containsMatchIn(rest)) return null

        val offset = q.length - rest.length
        if (EVERY.containsMatchIn(rest)) return LocalRequest.Repeats
        if (SECOND_TIME.containsMatchIn(rest)) return LocalRequest.TwoTimes
        // "A reminder for five" has a time where "remind me to buy food for five" does not.
        val times = if (set) ALARM_TIME else AT_TIME
        val found = whenIn(rest, now, times) ?: if (set) whenIn(rest, now, AT_TIME) else null
        // An "in ten minutes" settles it. Otherwise "on Friday at three" must not become today at three.
        if (OTHER_DAY.containsMatchIn(rest) && (found == null || !IN.containsMatchIn(rest))) return LocalRequest.TooFar
        val original = text.drop(offset).take(rest.length)
        if (found == null) (times.find(rest) ?: AT_TIME.find(rest))?.let { return LocalRequest.Passed(about(original.removeRange(it.range))) }
        if (found == null) {
            val day = DAY_ALONE.find(rest)
            val text = about(if (day == null) original else original.removeRange(day.range))
            if (text == null && !set && day == null) return null
            // "That the meeting is tomorrow morning" says when the meeting is.
            if (day != null && rest.startsWith(" that ") && text?.substringAfterLast(' ') in SAYS_WHEN) return LocalRequest.NeedsTime(about(original))
            day?.let { vaguely(it.value.trim(), now, null) }?.let { return LocalRequest.Remind(it, text) }
            return LocalRequest.NeedsTime(text, day?.value?.trim())
        }
        val (at, where) = found
        if (at - now.toInstant().toEpochMilli() > LONGEST_MILLIS) return LocalRequest.TooFar
        val what = about(original.removeRange(where))
        // "That the meeting is in ten minutes" says when the meeting is, not when to say so.
        if (rest.startsWith(" that ") && what?.substringAfterLast(' ') in SAYS_WHEN) return LocalRequest.NeedsTime(about(original))
        return LocalRequest.Remind(at, what)
    }

    private fun timer(millis: Long, now: ZonedDateTime): LocalRequest =
        if (millis > LONGEST_MILLIS) LocalRequest.TooFar else LocalRequest.Remind(now.toInstant().toEpochMilli() + millis, null, timerMillis = millis)

    private fun kind(word: String) = LocalRequest.Kind.valueOf(word.uppercase())

    /** What a reminder is about, said on its own. */
    fun subject(said: String): String? = about(said.trim().trimEnd('.', '!'))

    /** A length said on its own, in answer to "For how long?". A bare number is minutes. */
    fun length(said: String, now: ZonedDateTime): Long? {
        val q = plainReply(said).removePrefix("for ")
        return JUST_LENGTH.matchEntire(q)?.let { length(it.groupValues[1]) } ?: number(q)?.takeIf { it in 1..600 }?.let { it * 60_000L }
    }

    /** "Half past five" and "a quarter to six", as a clock shows them. */
    private fun inNumbers(said: String): String = BY_THE_QUARTER.replace(said) { m ->
        val hour = number(m.groupValues[2].lowercase())?.takeIf { it in 1..12 } ?: return@replace m.value
        when (m.groupValues[1].lowercase().substringBefore(' ') + m.groupValues[1].lowercase().substringAfterLast(' ')) {
            "halfpast" -> "$hour:30"
            "quarterto", "quartertill" -> "${if (hour == 1) 12 else hour - 1}:45"
            else -> "$hour:15"
        }
    }
    private val BY_THE_QUARTER = Regex("""\b(?:a )?(half past|quarter past|quarter after|quarter to|quarter till) ($HOUR)\b(?![:\d]| (?:dollars|bucks|cents|percent|people|of)\b)""", RegexOption.IGNORE_CASE)

    /** A part of a day said in answer to "When?". The hour is a guess, and is said back. */
    private val VAGUE = Regex("""(?:(?<day>today|tomorrow)|this|in the|(?<tonight>tonight))(?: (?<part>morning|afternoon|evening|night))?""")
    private val HOURS = mapOf("morning" to 8, "afternoon" to 15, "evening" to 18, "night" to 20)

    /** A day, or a part of it that has begun, said in answer to "When?". The hour is still to be asked. Null when it is over, or something else was said. */
    fun dayAlone(said: String, now: ZonedDateTime): String? {
        val q = plainReply(said)
        if (q == "today" || q == "tomorrow") return q
        val m = VAGUE.matchEntire(q)?.takeIf { it.groups["day"]?.value != "tomorrow" } ?: return null
        val part = if (m.groups["tonight"] != null) "night" else m.groups["part"]?.value ?: return null
        val over = when (part) { "morning" -> 12; "afternoon" -> 18; else -> 24 }
        return (if (part == "night") "tonight" else "this $part").takeIf { now.hour < over }
    }

    private fun vaguely(q: String, now: ZonedDateTime, day: String?): Long? {
        val m = VAGUE.matchEntire(q) ?: return null
        val hour = if (m.groups["tonight"] != null) HOURS["night"] else HOURS[m.groups["part"]?.value]
        val tomorrow = m.groups["day"]?.value == "tomorrow" || m.groups["day"] == null && day?.startsWith("tomorrow") == true
        val at = now.toLocalDate().plusDays(if (tomorrow) 1 else 0).atTime(hour ?: return null, 0).atZone(now.zone)
        // "In the morning", said at noon, is tomorrow's.
        return (if (at.isAfter(now)) at else if (q.startsWith("in the")) at.plusDays(1) else return null).toInstant().toEpochMilli()
    }

    private fun plainReply(said: String) = inNumbers(said).lowercase().replace('’', '\'').trim { !it.isLetterOrDigit() }.removeSuffix(" please").trimEnd(',')

    /** A time said on its own, in answer to "When?". [day] is the one already said. */
    fun time(said: String, now: ZonedDateTime, day: String? = null, wake: Boolean = false, alarm: Boolean = wake): Long? {
        vaguely(plainReply(said), now, day)?.let { return it }
        val q = plainReply(said).let { if (day == null || HAS_DAY.containsMatchIn(it)) it else "$day at ${it.removePrefix("at ")}" }
        JUST_LENGTH.matchEntire(q)?.let { m -> return length(m.groupValues[1])?.let { now.toInstant().toEpochMilli() + it } }
        return whenIn(q, now, AT_TIME, wake, alarm)?.first ?: whenIn("at $q", now, AT_TIME, wake, alarm)?.first
    }

    private fun whenIn(q: String, now: ZonedDateTime, atTime: Regex, wake: Boolean = false, alarm: Boolean = wake): Pair<Long, IntRange>? {
        IN.find(q)?.let { m ->
            val millis = length((m.groups["length"] ?: m.groups["from"])!!.value) ?: return null
            return now.toInstant().toEpochMilli() + millis to m.range
        }
        val m = atTime.find(q) ?: return null
        return clock(m, now, wake, alarm)?.let { it.toInstant().toEpochMilli() to m.range }
    }

    private fun clock(m: MatchResult, now: ZonedDateTime, wake: Boolean, alarm: Boolean): ZonedDateTime? {
        val day = (m.groups["day"] ?: m.groups["later"])?.value ?: "today".takeIf { m.groups["thispart"] != null || m.groups["of"] != null }
        val part = (m.groups["part"] ?: m.groups["laterpart"] ?: m.groups["thispart"])?.value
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
            wake && hour in EARLIEST_ALARM..11 -> false
            alarm && day == "tomorrow" && hour in EARLIEST_ALARM..11 -> false
            day == "tomorrow" -> hour !in 7..11
            else -> null
        }
        val hours = if (hour > 12 || hour == 0) listOf(hour) else if (afternoon == null) listOf(hour % 12, hour % 12 + 12) else listOf(hour % 12 + if (afternoon) 12 else 0)
        // Without a day it is the next time a clock reads that. Midnight tonight is tomorrow's.
        val days = if (day == "tomorrow" && part == "night" && hours == listOf(0)) listOf(1L) else if (day == null || word == "midnight" || day == "tonight" && hours == listOf(0)) listOf(0L, 1L) else listOf(0L)
        return days.flatMap { d -> hours.map { h -> first.plusDays(d).atTime(LocalTime.of(h, minute)).atZone(now.zone) } }
            // At four in the afternoon "at three" is not the middle of the night, unless that was said.
            .firstOrNull { it.isAfter(now) && (afternoon != null || hour > 12 || hour == 0 || it.hour >= if (alarm) EARLIEST_ALARM else WAKING) }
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
        .replace(Regex("""^(?:to|that|about|for)\b,? ?""", RegexOption.IGNORE_CASE), "").trim(' ', ',').ifEmpty { null }?.takeIf { it.lowercase() != "for" }?.let(SecondPerson::of)

    private val CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val DATE = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US)

    /** How long ago, as people say it. */
    fun sayAgo(millis: Long): String {
        val minutes = (millis + 30_000) / 60_000
        fun of(n: Long, unit: String) = "$n $unit${if (n == 1L) "" else "s"} ago"
        return if (minutes < 90) of(maxOf(minutes, 1), "minute") else if (minutes < 36 * 60) "about " + of((minutes + 30) / 60, "hour") else "about " + of((minutes + 720) / 1_440, "day")
    }

    fun sayTime(at: ZonedDateTime): String = at.format(CLOCK)
    fun sayDate(at: ZonedDateTime): String = at.format(DATE)

    /** "1 hour and 30 minutes". Seconds only when there is nothing longer to say, or all of it has to be [exact]. */
    fun sayLength(millis: Long, exact: Boolean = false): String {
        val seconds = (millis + 500) / 1_000
        fun of(n: Long, unit: String) = if (n == 0L) null else "$n $unit${if (n == 1L) "" else "s"}"
        if (seconds < 60) return of(maxOf(seconds, 1), "second")!!
        if (seconds < (if (exact) 3_600 else 300) && seconds % 60 != 0L) return listOfNotNull(of(seconds / 60, "minute"), of(seconds % 60, "second")).joinToString(" and ")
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
