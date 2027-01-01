package com.operator.core.tools

import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalRequestTest {
    private val now = ZonedDateTime.of(LocalDateTime.parse("2026-09-24T14:10:00"), ZoneId.of("America/Chicago"))
    private fun parse(s: String, at: ZonedDateTime = now) = LocalRequests.parse(s, at)

    private fun told(s: String, at: ZonedDateTime = now): String = when (val r = parse(s, at)) {
        is LocalRequest.Remind -> Duration.ofMillis(r.atMillis - at.toInstant().toEpochMilli()).toString().removePrefix("PT") + (r.text?.let { " $it" } ?: "")
        else -> r.toString()
    }

    @Test
    fun `timers however they are said`() = mapOf(
        "set a timer for ten minutes" to "10M", "Set a 10 minute timer." to "10M", "timer for 90 seconds" to "1M30S", "start a timer for an hour and a half" to "1H30M",
        "can you set a timer for half an hour please" to "30M", "set a twenty-five minute timer" to "25M", "set a timer for two and a half minutes" to "2M30S",
        "set a timer for 1 hour and 15 minutes" to "1H15M", "give me five minutes" to "null", "set a timer" to "NeedsLength", "set a timer for ten minutes for the pasta" to "10M", "how do timers work" to "null",
        "set a timer for 5 minutes, please" to "5M", "set a timer for like 5 minutes" to "5M", "set a timer for ten" to "10M",
    ).forEach { (said, want) -> assertEquals(want, told(said), said) }

    @Test
    fun `reminders keep what they are about, whichever way round`() = mapOf(
        "Remind me in ten minutes to call Dana" to "10M call Dana", "remind me to call Dana in ten minutes." to "10M call Dana",
        "remind me to take my pills in an hour" to "1H take your pills", "remind me in 20 minutes" to "20M",
        "remind me at 5:30 to leave" to "3H20M leave", "remind me to leave at five thirty PM" to "3H20M leave", "remind me at 2 to eat" to "23H50M eat",
        "remind me tomorrow at nine to water the plants" to "18H50M water the plants", "remind me to water the plants tomorrow morning at 9" to "18H50M water the plants",
        "remind me tonight at eight about the oven" to "5H50M the oven", "remind me at noon to eat" to "21H50M eat", "remind me at midnight to sleep" to "9H50M sleep",
        "remind me to submit the Friday report in ten minutes" to "10M submit the Friday report",
        "set an alarm for seven thirty" to "5H20M", "set a reminder for 5 pm to call mom" to "2H50M call mom", "set a reminder to call mom at 5" to "2H50M call mom",
        "wake me up tomorrow at 6" to "15H50M wake up", "wake me at 6" to "15H50M wake up", "remind me at 12 to eat" to "21H50M eat", "wake me up at 7 am" to "16H50M wake up",
        "remind me to buy food for two people" to "NeedsTime(text=buy food for two people, day=null, alarm=false)", "remind me to look at two houses" to "NeedsTime(text=look at two houses, day=null, alarm=false)",
        "remind me tomorrow morning to call Dana" to "17H50M call Dana", "remind me to call Dana tonight" to "5H50M call Dana", "remind me to take the bins out in the morning" to "17H50M take the bins out",
        "remind me that the meeting is tomorrow morning" to "NeedsTime(text=the meeting is tomorrow morning, day=null, alarm=false)", "remind me at 5 to give Dana a quarter to six dollars" to "2H50M give Dana a quarter to six dollars",
        "remind me tomorrow to call Sam" to "NeedsTime(text=call Sam, day=tomorrow, alarm=false)", "remember to call Dana" to "NeedsTime(text=call Dana, day=null, alarm=false)",
        "set an alarm for tomorrow at 6" to "15H50M", "set an alarm for 6" to "3H50M", "remind me tomorrow night at 12 to lock up" to "33H50M lock up", "remind me this afternoon at 4 to go" to "1H50M go",
        "remind me that the meeting is in 10 minutes" to "NeedsTime(text=the meeting is in 10 minutes, day=null, alarm=false)", "remind me that Dana is here in 10 minutes" to "10M Dana is here",
        "remind me to buy milk for tomorrow" to "NeedsTime(text=buy milk for tomorrow, day=null, alarm=false)", "don't let me forget to lock up at 9 pm" to "6H50M lock up",
    ).forEach { (said, want) -> assertEquals(want, told(said), said) }

    @Test
    fun `a day it cannot do is never turned into today`() {
        listOf("remind me on Friday at three to call", "remind me next week to call Dana", "remind me the day after tomorrow to call Dana", "remind me in 12 days to pay", "remind me in a week to pay rent", "remind me to pay rent in two weeks", "set an alarm for Monday at 6").forEach { assertEquals(LocalRequest.TooFar, parse(it), it) }
        assertEquals(LocalRequest.Passed("call"), parse("remind me today at 9 am to call"), "already past")
        listOf("remind me this afternoon at 2 to go", "remind me at 2 this afternoon to go").forEach { assertEquals(LocalRequest.Passed("go"), parse(it, now.withHour(16)), it) }
    }

    @Test
    fun `mute is the whole of what was said, or it is something else`() {
        listOf("mute", "Mute yourself.", "stop listening please", "Go to sleep").forEach { assertTrue(LocalRequests.isMute(it), it) }
        listOf("how do I mute my TV", "what time should I go to sleep", "stop", "mute the TV").forEach { assertFalse(LocalRequests.isMute(it), it) }
    }

    @Test
    fun `the clock, cancelling and quiet`() {
        listOf("what time is it", "What's the time?", "hey what time is it right now").forEach { assertEquals(LocalRequest.TellTime, parse(it), it) }
        // "Can you" is also how a request is made polite.
        listOf("can you hear me?", "can you hear me now", "are you there?").forEach { assertEquals(LocalRequest.CanYouHear, parse(it), it) }
        listOf("what's the date today", "what day is it", "what is today's date?").forEach { assertEquals(LocalRequest.TellDate, parse(it), it) }
        mapOf(
            "cancel the timer" to LocalRequest.Cancel(LocalRequest.Kind.TIMER), "turn off the alarm" to LocalRequest.Cancel(LocalRequest.Kind.ALARM),
            "cancel all my reminders" to LocalRequest.Cancel(LocalRequest.Kind.REMINDER, all = true), "cancel my timers" to LocalRequest.Cancel(LocalRequest.Kind.TIMER, all = true),
            "cancel the ten minute timer" to LocalRequest.Cancel(LocalRequest.Kind.TIMER, about = listOf("10", "minute")),
            "cancel the reminder to call Dana" to LocalRequest.Cancel(LocalRequest.Kind.REMINDER, about = listOf("call", "dana")), "cancel everything" to LocalRequest.Cancel(all = true),
            "what reminders do I have" to LocalRequest.ListReminders(LocalRequest.Kind.REMINDER), "do I have any timers running?" to LocalRequest.ListReminders(LocalRequest.Kind.TIMER),
            "what's the current time" to LocalRequest.TellTime, "what year is it" to LocalRequest.TellYear,
            "remind me every day at 9 to stretch" to LocalRequest.Repeats, "remind me to take my meds at 8 and at 9" to LocalRequest.TwoTimes,
        ).forEach { (said, want) -> assertEquals(want, parse(said), said) }
        listOf("how long is left on the timer", "how much time is left", "how much time do I have left").forEach { assertEquals(LocalRequest.TimeLeft, parse(it), it) }
        assertEquals(LocalRequest.Quiet(3_600_000), parse("be quiet for an hour"))
    }

    @Test
    fun `everything else goes to the model`() = listOf(
        "what time is it in Tokyo", "what time does the game start", "remind me what the score was", "remind me who won", "what day is Thanksgiving", "how long is the movie",
        "what's the weather in ten minutes", "how much is this", "cancel", "did you remind me to call Dana", "how long",
    ).forEach { assertNull(parse(it), it) }

    @Test
    fun `a bare hour is never the middle of the night`() {
        fun at(hour: Int, said: String) = LocalRequests.sayTime(java.time.Instant.ofEpochMilli((parse(said, now.withHour(hour)) as LocalRequest.Remind).atMillis).atZone(now.zone))
        assertEquals("3:00 PM", at(16, "remind me at 3 to call mom"))
        assertEquals("5:00 PM", at(18, "remind me at 5 to leave"))
        assertEquals("12:00 PM", at(18, "remind me at 12 to eat"))
        assertEquals("3:00 AM", at(18, "remind me at 3 am to leave"))
        assertEquals("9:00 PM", at(18, "remind me at 9 to leave"))
    }

    @Test
    fun `only what changes something waits for the rest of it`() {
        listOf("set a timer for ten minutes", "remind me to eat", "remember that the gate sticks", "please forget that", "cancel the timer").forEach { assertEquals(true, LocalRequests.changes(it, now), it) }
        listOf("what time is it", "what's the weather", "do you remember Dana", "how long is left on the timer").forEach { assertEquals(false, LocalRequests.changes(it, now), it) }
    }

    @Test
    fun `a time alone answers when`() {
        fun clock(said: String, day: String?) = LocalRequests.time(said, now, day)?.let { LocalRequests.sayDate(java.time.Instant.ofEpochMilli(it).atZone(now.zone)) + LocalRequests.sayTime(java.time.Instant.ofEpochMilli(it).atZone(now.zone)) }
        assertEquals("Friday, September 259:00 AM", clock("at 9", "tomorrow"))
        assertEquals("Friday, September 256:00 AM", clock("6", "tomorrow morning"))
        assertEquals("Thursday, September 249:00 PM", clock("at 9", null))
        assertEquals(listOf(300_000L, 300_000L, 600_000L, null), listOf("5", "five.", "for ten minutes", "lovely day").map { LocalRequests.length(it, now) })
        fun after(s: String) = LocalRequests.time(s, now)?.let { Duration.ofMillis(it - now.toInstant().toEpochMilli()).toString().removePrefix("PT") }
        assertEquals(listOf("10M", "10M", "2H50M", "18H50M", null), listOf("In ten minutes.", "ten minutes", "at five", "tomorrow at nine", "never you mind").map(::after))
    }

    @Test
    fun `what was said about oneself is said back the other way round`() =
        assertEquals("You are due at 9 am with your sister", SecondPerson.of("I am due at 9 am with my sister"))

    @Test
    fun `how long ago is rounded as people round it`() = mapOf(119_000L to "2 minutes ago", 60_000L to "1 minute ago", 5_000_000L to "83 minutes ago", 9_600_000L to "about 3 hours ago", 96_000_000L to "about 27 hours ago", 180_000_000L to "about 2 days ago")
        .forEach { (millis, said) -> assertEquals(said, LocalRequests.sayAgo(millis)) }

    @Test
    fun `lengths are said as people say them`() = mapOf(45_000L to "45 seconds", 60_000L to "1 minute", 90_000L to "1 minute and 30 seconds", 5_400_000L to "1 hour and 30 minutes")
        .forEach { (millis, said) -> assertEquals(said, LocalRequests.sayLength(millis)) }
}
