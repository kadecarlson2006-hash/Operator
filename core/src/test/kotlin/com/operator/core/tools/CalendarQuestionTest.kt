package com.operator.core.tools

import com.operator.core.tools.CalendarQuestion.At
import com.operator.core.tools.CalendarQuestion.Day
import com.operator.core.tools.CalendarQuestion.Find
import com.operator.core.tools.CalendarQuestion.Next
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CalendarQuestionTest {
    private val thursday = LocalDate.of(2026, 9, 24)
    private fun parse(said: String) = CalendarQuestion.parse(said, thursday)

    @Test
    fun `meetings and appointments are the user's own`() = listOf("what appointments have I got on Monday", "what meetings are there tomorrow", "how many meetings", "what meetings are scheduled for Friday").forEach {
        kotlin.test.assertNotNull(CalendarQuestion.parse(it, thursday), it)
    }

    @Test
    fun `questions about the calendar`() = mapOf(
        "What's next on my calendar?" to Next, "when is my next meeting" to Next, "what's my next appointment" to Next, "what's coming up on my calendar" to Next,
        "what's on my calendar" to Day(thursday), "what's on my calendar today" to Day(thursday), "Read me my schedule for tomorrow, please." to Day(thursday.plusDays(1)),
        "do I have any meetings tomorrow" to Day(thursday.plusDays(1)), "do I have anything on tonight" to Day(thursday, evening = true), "am I free on Friday" to Day(thursday.plusDays(1)),
        "what do I have going on Saturday" to Day(thursday.plusDays(2)), "am I busy next Thursday" to Day(thursday.plusDays(7)), "what's my schedule next week" to CalendarQuestion.TooWide,
        "do I have a meeting at 3" to At(thursday, LocalTime.of(15, 0)), "am I free at 2" to At(thursday, LocalTime.of(14, 0)), "am I free tomorrow at ten thirty" to At(thursday.plusDays(1), LocalTime.of(10, 30)),
        "am I busy at 7 p.m. on Friday" to At(thursday.plusDays(1), LocalTime.of(19, 0)), "do I have anything tonight at 8" to At(thursday, LocalTime.of(20, 0)), "am I free at noon" to At(thursday, LocalTime.NOON),
        "when is my dentist appointment" to Find(listOf("dentist")), "when's my doctor's appointment" to Find(listOf("doctor")), "what time is my meeting with Dr. Patel" to Find(listOf("patel")),
        "do I have an appointment today" to Day(thursday), "do I have a call tomorrow" to Day(thursday.plusDays(1)), "am I free at 12 p.m." to At(thursday, LocalTime.NOON), "am I free at 12 a.m." to At(thursday, LocalTime.MIDNIGHT),
        "what time is my meeting" to CalendarQuestion.TooWide, "when is my flight" to CalendarQuestion.TooWide, "do I have anything after 5" to CalendarQuestion.TooWide, "am I free" to CalendarQuestion.TooWide,
        "how does my week look" to CalendarQuestion.TooWide, "am I free this weekend" to CalendarQuestion.TooWide, "cancel my 3 o'clock" to CalendarQuestion.Change, "add a meeting at 3" to CalendarQuestion.Change,
        "move my dentist appointment" to CalendarQuestion.Change, "add a meeting to my calendar" to CalendarQuestion.Change, "put lunch with Dana on my calendar" to CalendarQuestion.Change,
        "am I available tomorrow" to Day(thursday.plusDays(1)), "what are my meetings" to Day(thursday), "what are my appointments tomorrow" to Day(thursday.plusDays(1)),
        "how many meetings do I have today" to Day(thursday), "how many meetings do I have next week" to CalendarQuestion.TooWide,
        "what does tomorrow look like" to Day(thursday.plusDays(1)), "what does my day look like" to Day(thursday), "how's my day looking tomorrow" to Day(thursday.plusDays(1)),
    ).forEach { (said, want) -> assertEquals(want, parse(said), said) }

    @Test
    fun `nine is tonight once this morning has gone`() {
        assertEquals(LocalTime.of(11, 0), (CalendarQuestion.parse("am I free at 11", thursday, LocalTime.of(11, 30)) as At).time, "the meeting going on")
        assertEquals(At(thursday, LocalTime.of(23, 0), earlier = LocalTime.of(11, 0)), CalendarQuestion.parse("what do I have at 11", thursday, LocalTime.NOON), "which may run over")
        assertEquals(At(thursday, LocalTime.of(14, 7)), CalendarQuestion.parse("Am I free right now?", thursday, LocalTime.of(14, 7, 31)))
        fun at(said: String, hour: Int) = (CalendarQuestion.parse(said, thursday, LocalTime.of(hour, 0)) as At).time.hour
        assertEquals(listOf(21, 9, 9, 9, 15), listOf(at("am I free at 9", 15), at("am I free at 9", 8), at("am I free at 9 a.m.", 15), at("am I free tomorrow at 9", 15), at("am I free at 3", 16)))
    }

    @Test
    fun `not these`() {
        listOf(
            "what's next", "who do the Chiefs play next", "when is the next Chiefs game", "what day is it tomorrow", "what's the weather tomorrow", "what's on TV tonight",
            "what is a calendar", "am I free to go", "what about tomorrow", "am I free at 5:99", "cancel my reminder about the meeting", "cancel my subscription", "add two and two", "make an argument for my meeting notes", "how do I prepare for my meeting",
            "do I have something in my teeth", "what happened today", "do I have time for lunch today",
            "what's the schedule", "what is on the agenda", "what does a jet engine look like", "am I free at 99", "when is my birthday", "what events led to the war", "what events are there tonight", "how many events are there today", "how many meetings does a manager have",
        ).forEach { assertNull(parse(it), it) }
        assertEquals(Day(thursday.plusDays(1)), CalendarQuestion.another("What about tomorrow?", thursday))
        assertEquals(Day(thursday.plusDays(1)), CalendarQuestion.another("Friday", thursday))
        assertNull(CalendarQuestion.another("what about Dana", thursday))
    }
}
