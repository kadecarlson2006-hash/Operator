package com.operator.core.tools

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** A question about the user's calendar, or null. Only reading: nothing here can change it. */
sealed interface CalendarQuestion {
    data object Next : CalendarQuestion

    /** [evening] is "tonight": only what is on from five o'clock. */
    data class Day(val date: LocalDate, val evening: Boolean = false) : CalendarQuestion

    /** "Next week", which is more than can be read out. */
    data object TooWide : CalendarQuestion

    companion object {
        private const val DAYS = "today|tonight|tomorrow|(?:this |on |next )?(?:mon|tues|wednes|thurs|fri|satur|sun)day"
        private const val EVENT = "meetings?|appointments?|events?|calls? scheduled"
        private val NEXT = Regex(
            """(?:what(?:'s| is)|when(?:'s| is)|tell me|do i have a) (?:my )?next (?:meeting|appointment|event|thing)?(?: ?(?:on|in) (?:my|the) (?:calendar|schedule|agenda))?|""" +
                """what(?:'s| is) (?:next|coming up)(?: on (?:my|the) (?:calendar|schedule|agenda))""",
        )
        private val DAY = listOf(
            Regex("""(?:what(?:'s| is)|what do i have|do i have anything|is there anything|anything) (?:on |in )?(?:my |the )?(?:calendar|schedule|agenda)(?: (?:for )?(?<day>$DAYS|(?:this|next) week(?:end)?))?"""),
            Regex("""(?:read|read me|check|tell me) (?:my |the )?(?:calendar|schedule|agenda)(?: (?:for )?(?<day>$DAYS|(?:this|next) week(?:end)?))?"""),
            Regex("""(?:what(?:'s| is) |what does )(?<day>$DAYS)(?: look)? (?:like )?on (?:my |the )?(?:calendar|schedule)"""),
            Regex("""(?:do i have|have i got|are there|what) (?:any |a )?(?:$EVENT)(?: do i have)?(?: (?:for )?(?<day>$DAYS|(?:this|next) week(?:end)?))?"""),
            Regex("""(?:do i have|have i got) (?:anything|something) (?:(?:on|going on|scheduled|planned|to do) )?(?:for )?(?<day>$DAYS)"""),
            Regex("""(?:what do i have|what have i got) (?:(?:on|going on|scheduled|planned) )?(?:for )?(?<day>$DAYS)"""),
            Regex("""am i (?:free|busy)(?: (?<day>$DAYS))"""),
        )
        private val AND = Regex("""(?:and |what about |how about |and what about )?(?:for |on )?(?<day>$DAYS)""")
        private val OPENING = Regex("""^(?:(?:please|can you|could you|okay|ok|and|now|so|well|hey),? )+""")

        private fun plain(said: String) = said.lowercase().replace('’', '\'').trim().trimEnd('.', '?', '!', ' ').replace(Regex("""\s+"""), " ").removeSuffix(" please").trimEnd(',')

        fun parse(said: String, today: LocalDate): CalendarQuestion? {
            val q = plain(said).replace(OPENING, "")
            NEXT.matchEntire(q)?.let { return if (q.endsWith("next ") || q.endsWith(" next")) null else Next }
            val m = DAY.firstNotNullOfOrNull { it.matchEntire(q) } ?: return null
            return day(m.groups["day"]?.value ?: "today", today)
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
