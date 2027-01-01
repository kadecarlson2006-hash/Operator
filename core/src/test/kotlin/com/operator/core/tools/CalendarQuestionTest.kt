package com.operator.core.tools

import com.operator.core.tools.CalendarQuestion.Day
import com.operator.core.tools.CalendarQuestion.Next
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CalendarQuestionTest {
    private val thursday = LocalDate.of(2026, 9, 24)
    private fun parse(said: String) = CalendarQuestion.parse(said, thursday)

    @Test
    fun `questions about the calendar`() = mapOf(
        "What's next on my calendar?" to Next, "when is my next meeting" to Next, "what's my next appointment" to Next, "what's coming up on my calendar" to Next,
        "what's on my calendar" to Day(thursday), "what's on my calendar today" to Day(thursday), "Read me my schedule for tomorrow, please." to Day(thursday.plusDays(1)),
        "do I have any meetings tomorrow" to Day(thursday.plusDays(1)), "do I have anything on tonight" to Day(thursday, evening = true), "am I free on Friday" to Day(thursday.plusDays(1)),
        "what do I have going on Saturday" to Day(thursday.plusDays(2)), "am I busy next Thursday" to Day(thursday.plusDays(7)), "what's my schedule next week" to CalendarQuestion.TooWide,
    ).forEach { (said, want) -> assertEquals(want, parse(said), said) }

    @Test
    fun `not these`() {
        listOf(
            "what's next", "who do the Chiefs play next", "when is the next Chiefs game", "what day is it tomorrow", "what's the weather tomorrow", "what's on TV tonight",
            "what is a calendar", "am I free to go", "what about tomorrow", "add a meeting to my calendar", "what happened today", "do I have time for lunch today",
        ).forEach { assertNull(parse(it), it) }
        assertEquals(Day(thursday.plusDays(1)), CalendarQuestion.another("What about tomorrow?", thursday))
        assertEquals(Day(thursday.plusDays(1)), CalendarQuestion.another("Friday", thursday))
        assertNull(CalendarQuestion.another("what about Dana", thursday))
    }
}
