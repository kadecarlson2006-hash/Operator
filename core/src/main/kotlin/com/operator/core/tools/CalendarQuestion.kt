package com.operator.core.tools

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** A question about the user's calendar, or null. Only reading: nothing here can change it. */
sealed interface CalendarQuestion {
    data object Next : CalendarQuestion

    /** [evening] is "tonight": only what is on from five o'clock. */
    data class Day(val date: LocalDate, val evening: Boolean = false) : CalendarQuestion

    /** "At three". [earlier] is the same hour this morning, which is meant if what was on then is still going. */
    data class At(val date: LocalDate, val time: LocalTime, val earlier: LocalTime? = null) : CalendarQuestion

    /** "When is my dentist appointment": the words to look for in a title. */
    data class Find(val words: List<String>) : CalendarQuestion

    /** "Next week", which is more than can be read out. */
    data object TooWide : CalendarQuestion

    /** "Move my dentist appointment." It is the user's calendar, and this only reads it. */
    data object Change : CalendarQuestion

    companion object {
        private const val DAYS = "today|tonight|tomorrow|(?:this |on |next )?(?:mon|tues|wednes|thurs|fri|satur|sun)day"
        private const val EVENT = "meetings?|appointments?|events?|calls? scheduled"
        private val NEXT = Regex(
            """(?:what(?:'s| is)|when(?:'s| is)|tell me|do i have a) (?:my )?next (?:meeting|appointment|event|thing)?(?: ?(?:on|in) (?:my|the) (?:calendar|schedule|agenda))?|""" +
                """what(?:'s| is) (?:next|coming up)(?: on (?:my|the) (?:calendar|schedule|agenda))""",
        )
        private val DAY = listOf(
            Regex("""(?:what(?:'s| is)|what do i have|do i have anything|is there anything|anything) (?:on |in )?(?:my (?:calendar|schedule|agenda)|the calendar)(?: (?:for )?(?<day>$DAYS|(?:this|next) week(?:end)?))?"""),
            Regex("""(?:read|read me|check|tell me) (?:my (?:calendar|schedule|agenda)|the calendar)(?: (?:for )?(?<day>$DAYS|(?:this|next) week(?:end)?))?"""),
            Regex("""(?:what(?:'s| is) |what does )(?<day>$DAYS)(?: look)? (?:like )?on (?:my |the )?(?:calendar|schedule)"""),
            Regex("""(?:do i have|have i got|are there|what) (?:any |an |a )?(?:$EVENT)(?: do i have)?(?: (?:for )?(?<day>$DAYS|(?:this|next) week(?:end)?))?"""),
            Regex("""(?:do i have|have i got) (?:any |a )?(?:calls?|interviews?|reservations?|flights?) (?:for )?(?<day>$DAYS)"""),
            Regex("""(?:do i have|have i got) (?:anything|something) (?:(?:on|going on|scheduled|planned|to do) )?(?:for )?(?<day>$DAYS)"""),
            Regex("""(?:what do i have|what have i got) (?:(?:on|going on|scheduled|planned) )?(?:for )?(?<day>$DAYS)"""),
            Regex("""am i (?:free|busy|available) (?<day>$DAYS)"""),
            Regex("""(?:how many|what) (?:meetings|appointments)(?: (?:do i have|have i got|are there|are))?(?: (?:on|scheduled|planned))?(?: (?:for )?(?<day>$DAYS|(?:this|next) week(?:end)?))?"""),
            Regex("""(?:how many (?=.*\b(?:do i have|have i got)\b)|what are my )(?:meetings|appointments|events)(?: (?:do i have|have i got))?(?: (?:on|scheduled|planned))?(?: (?:for )?(?<day>$DAYS|(?:this|next) week(?:end)?))?"""),
            Regex("""what does (?:my )?(?<day>$DAYS) look like"""),
            Regex("""(?:what does|how does|what's|how's) my day (?:look(?: like)?|like|looking)(?: (?<day>$DAYS))?"""),
        )
        private const val CLOCK = """(?<hour>\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|noon)(?:[: ](?<minute>\d{2}|thirty|fifteen))?(?: ?o'clock)?(?: ?(?<half>[ap])\.?m\.?)?"""
        private val AT = listOf(
            Regex("""(?:do i have|have i got|is there) (?:any |a |an )?(?:meetings?|appointments?|events?|calls?|anything|something)(?: (?:on|scheduled|planned))?(?: (?<day>$DAYS))? at $CLOCK(?: (?<later>$DAYS))?"""),
            Regex("""am i (?:free|busy|available)(?: (?<day>$DAYS))? at $CLOCK(?: (?<later>$DAYS))?"""),
            Regex("""(?:what do i have|what's on my calendar|what is on my calendar)(?: (?<day>$DAYS))? at $CLOCK(?: (?<later>$DAYS))?"""),
        )
        private val NOW = Regex("""am i (?:free|busy|available) (?:right )?now|(?:do i have|have i got) (?:any |a )?(?:meeting|anything|something)(?: on)? (?:right )?now""")
        private val HOURS = listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")
        private const val OCCASION = "appointment|meeting|interview|call|reservation|flight"
        private val FIND = listOf(
            Regex("""(?:when(?:'s| is)|what time is|what day is) my (?<what>[\w' ]{2,40}?) (?:$OCCASION)"""),
            Regex("""(?:when(?:'s| is)|what time is|what day is) my (?:$OCCASION) (?:with|at|for) (?<what>[\w'. ]{2,40})"""),
        )
        private val SMALL = setOf("the", "my", "a", "an", "with", "at", "for", "dr", "of", "and")
        private val AND = Regex("""(?:and |what about |how about |and what about )?(?:for |on )?(?<day>$DAYS)""")
        /** About the calendar and not one of the above. The model knows nothing of it, and would make something up. */
        private val CHANGE = Regex(
            """(?:cancel|add|move|put|delete|remove|reschedule|schedule|book|create|make)\b(?!.*\b(?:timers?|alarms?|reminders?)\b)(?:.*\b(?:my|the) (?:calendar|schedule|agenda)| (?:my|an?|the)(?: [\w']+){0,2} (?:meetings?|appointments?)(?! (?:notes?|agenda|minutes|summary|room|link)))\b.*|""" +
                """(?:cancel|move|delete|reschedule) my $CLOCK(?: $DAYS)?""",
        )
        private val OTHER = Regex(
            """(?:when(?:'s| is| are)|what time(?:'s| is| are)|what day is|where(?:'s| is)) my (?:${OCCASION})s?|am i (?:free|busy|available)(?: (?:this|next|after|before|between|all|later|any)\b.*)?|""" +
                """(?:do i have|have i got) (?:any |an |a )?(?:${OCCASION}s?|events?|anything|something)(?: (?:on|scheduled|planned))? (?:this|next|after|before|between|later)\b.*|""" +
                """(?:how|what)(?: does|'s| is) my (?:week|weekend|month)(?: look(?:ing)?)?(?: like)?""",
        )
        private val OPENING = Regex("""^(?:(?:please|can you|could you|okay|ok|and|now|so|well|hey),? )+""")

        private fun plain(said: String) = said.lowercase().replace('’', '\'').trim().trimEnd('.', '?', '!', ' ').replace(Regex("""\s+"""), " ").removeSuffix(" please").trimEnd(',')

        /** [now] settles whether "at nine" is this morning or tonight. */
        fun parse(said: String, today: LocalDate, now: LocalTime? = null): CalendarQuestion? {
            val q = plain(said).replace(OPENING, "")
            NEXT.matchEntire(q)?.let { return if (q.endsWith("next ") || q.endsWith(" next")) null else Next }
            if (now != null && NOW.matches(q)) return At(today, now.truncatedTo(ChronoUnit.MINUTES))
            AT.firstNotNullOfOrNull { it.matchEntire(q) }?.let { m ->
                val on = day(m.groups["day"]?.value ?: m.groups["later"]?.value ?: "today", today) as? Day
                val time = clock(m.groups["hour"]!!.value, m.groups["minute"]?.value, m.groups["half"]?.value, evening = on?.evening == true)
                if (on == null || time == null) return null
                val half = m.groups["half"] != null || m.groups["hour"]!!.value == "noon"
                // At three in the afternoon, nine is tonight. At half past eleven, eleven is this morning's. Unless it is tomorrow's, or the morning was said.
                val gone = !half && on.date == today && now != null && time.hour < 12 && time.plusHours(1) <= now
                return if (gone) At(on.date, time.plusHours(12), earlier = time) else At(on.date, time)
            }
            FIND.firstNotNullOfOrNull { it.matchEntire(q) }?.let { m ->
                val words = m.groups["what"]!!.value.split(' ', '.').map { it.removeSuffix("'s") }.filter { it.isNotBlank() && it !in SMALL }
                return if (words.isEmpty() || words.first() in setOf("next", "last")) null else Find(words)
            }
            val m = DAY.firstNotNullOfOrNull { it.matchEntire(q) } ?: return if (CHANGE.matches(q)) Change else if (OTHER.matches(q)) TooWide else null
            return day(m.groups["day"]?.value ?: "today", today)
        }

        /** Without am or pm, one to six are in the afternoon and seven to eleven in the morning. The time is always said back. */
        private fun clock(hour: String, minute: String?, half: String?, evening: Boolean): LocalTime? {
            if (hour == "noon") return LocalTime.NOON
            val h = hour.toIntOrNull() ?: (HOURS.indexOf(hour) + 1)
            val m = when (minute) { null -> 0; "thirty" -> 30; "fifteen" -> 15; else -> minute.toInt() }
            if (m > 59 || h > 23 || half != null && h !in 1..12) return null
            val of24 = when {
                half == "a" -> h % 12
                half == "p" -> h % 12 + 12
                evening && h in 5..11 -> h + 12
                h in 1..6 -> h + 12
                else -> h
            }
            return LocalTime.of(of24, m)
        }

        /** "And tomorrow?", straight after one of these. */
        fun another(said: String, today: LocalDate): CalendarQuestion? = AND.matchEntire(plain(said))?.let { day(it.groups["day"]!!.value, today) }

        private fun day(word: String, today: LocalDate): CalendarQuestion = when (word) {
            "today" -> Day(today)
            "tonight" -> Day(today, evening = true)
            "tomorrow" -> Day(today.plusDays(1))
            else -> DayOfWeek.entries.firstOrNull { word.endsWith(it.name.lowercase()) }
                ?.let { Day(today.with(if (word.startsWith("next ")) TemporalAdjusters.next(it) else TemporalAdjusters.nextOrSame(it))) } ?: TooWide
        }
    }
}
