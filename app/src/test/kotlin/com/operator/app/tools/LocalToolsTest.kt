package com.operator.app.tools

import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocalToolsTest {
    private val start = Instant.parse("2026-09-24T19:10:00Z").toEpochMilli() // 2:10 pm in Kansas
    private val said = mutableListOf<String>()
    private var saved: String? = null
    private var wakeAt: Long? = null
    private var allowed = true
    private val released = mutableListOf<String>()
    private fun Reminders.clear() = all().forEach(::remove)

    private fun TestScope.reminders() = Reminders(
        this, clock = { start + currentTime }, load = { saved }, save = { saved = it }, wake = { wakeAt = it }, release = { released += it }, announce = { if (allowed) said += it.line; allowed },
    )

    private fun TestScope.tools(r: Reminders = reminders()) = LocalTools(r, clock = { start + currentTime }, zone = { ZoneId.of("America/Chicago") })

    @Test
    fun `a timer is confirmed, counted down and said when it is done`() = runTest {
        val t = tools()
        assertEquals("10 minutes, starting now.", t.answer("set a timer for ten minutes"))
        assertEquals(start + 600_000, wakeAt)
        advanceTimeBy(240_000)
        assertEquals("6 minutes left.", t.answer("how long is left on the timer"))
        assertEquals(emptyList<String>(), said)
        advanceTimeBy(360_001)
        assertEquals(listOf("Your timer for 10 minutes is done."), said)
        assertNull(saved)
        assertEquals("No timer is set.", t.answer("cancel the timer"))
        assertEquals(listOf("Your timer for 10 minutes is done."), released)
    }

    @Test
    fun `a reminder missing its time or its words is asked about`() = runTest {
        val r = reminders(); val t = tools(r)
        assertEquals("Start with my name: when should I remind you?", t.answer("remind me to call Dana"))
        assertEquals("I'll remind you in 10 minutes, at 2:20 PM: call Dana.", t.answer("ten minutes"))
        assertEquals("I'll remind you at 5:30 PM. What about?", t.answer("remind me at 5:30"))
        assertEquals("I'll remind you at 5:30 PM: the oven.", t.answer("about the oven"))
        assertEquals(listOf("Reminder: call Dana.", "Reminder: the oven."), r.all().map { it.line })
        t.answer("remind me to eat")
        assertNull("a new question is not a time", t.answer("what's the weather"))
        assertEquals("and does not end the wait for one", "I'll remind you in 10 minutes, at 2:20 PM: eat.", t.answer("ten minutes"))
        r.clear()
    }

    @Test
    fun `finishing the sentence does not set two`() = runTest {
        val r = reminders(); val t = tools(r)
        t.answer("remind me in ten minutes")
        t.answer("remind me in ten minutes to call Dana", continues = true)
        assertEquals(listOf("Reminder: call Dana."), r.all().map { it.line })
        t.answer("set a timer for ten minutes")
        assertEquals("I've left that set as it was.", t.answer("set a timer for ten minutes and then some", continues = true))
        assertEquals(2, r.all().size)
        r.clear()
    }

    @Test
    fun `closing the app does not lose one, and being muted only delays it`() = runTest {
        saved = "${start + 60_000}\t\tReminder: one.\n${start - 5_000}\t\tReminder: two."
        allowed = false
        val r = reminders()
        advanceUntilIdle()
        assertEquals(emptyList<String>(), said)
        assertTrue("one." in saved!! && "two." in saved!!)
        allowed = true
        r.check(); runCurrent()
        assertEquals(listOf("Reminder: two.", "Reminder: one."), said)
        assertNull(saved)
    }

    @Test
    fun `the time needs nobody else`() = runTest {
        assertEquals("It's 2:10 PM.", tools().answer("what time is it"))
        assertEquals("It's Thursday, September 24.", tools().answer("what day is it"))
        assertEquals("I already only speak when I'm asked.", tools().answer("be quiet for an hour"))
    }

    @Test
    fun `without the name only the clock answers`() = runTest {
        val r = reminders(); val t = tools(r)
        t.answer("set a timer for ten minutes")
        listOf("set a timer for an hour", "remind me in ten minutes to punch Dave", "cancel all my timers", "what reminders do I have", "be quiet for an hour").forEach {
            assertEquals(it, LocalTools.NAME_FIRST, t.answer(it, named = false))
        }
        assertEquals("It's 2:10 PM.", t.answer("what time is it", named = false))
        assertEquals("10 minutes left.", t.answer("how long is left on the timer", named = false))
        assertEquals(1, r.all().size)
        t.answer("remind me at 5:30")
        assertNull(t.answer("pass the salt please", named = false))
        t.answer("remind me to eat")
        assertEquals(LocalTools.WITH_NAME, t.answer("ten minutes", named = false))
        assertEquals("held back by the controller, and not for the model", LocalTools.NAME_FIRST, t.answer("ten minutes", named = false))
        assertEquals("I'll remind you in 10 minutes, at 2:20 PM: eat.", t.answer("ten minutes"))
        r.clear()
    }

    @Test
    fun `cancelling takes only what was meant, and keeps it cancelled`() = runTest {
        val r = reminders(); val t = tools(r)
        t.answer("set a timer for ten minutes"); t.answer("remind me in 20 minutes to call Dana"); t.answer("remind me in 30 minutes to feed the dog")
        assertEquals("Cancelled the timer with 10 minutes left.", t.answer("cancel the timer"))
        assertTrue("timer" !in saved!!)
        assertEquals("You have 2: call Dana, in 20 minutes; feed the dog, in 30 minutes. Tell me which one to cancel, or say cancel all reminders.", t.answer("cancel the reminder"))
        assertEquals(2, r.all().size)
        assertEquals("Cancelled the reminder for 2:30 PM: call Dana.", t.answer("cancel the reminder to call Dana"))
        assertEquals("One: feed the dog, in 30 minutes.", t.answer("what reminders do I have"))
        t.answer("set a timer for 5 minutes"); t.answer("set a timer for 9 minutes")
        assertEquals("Cancelled the timer with 5 minutes left.", t.answer("cancel the five minute timer"))
        assertEquals("Cancelled all 2.", t.answer("cancel everything"))
        assertNull(saved)
        advanceUntilIdle()
        assertEquals(emptyList<String>(), said)
    }

    @Test
    fun `somebody else's words do not become the reminder, nor end the wait for the user's`() = runTest {
        val r = reminders(); val t = tools(r)
        t.answer("remind me in an hour")
        assertNull("just somebody talking", t.answer("pass the salt", named = false))
        assertEquals(LocalTools.WITH_NAME, t.answer("to call Dave", named = false))
        assertEquals("It's 2:10 PM.", t.answer("what time is it", named = false))
        listOf("yes", "no", "call Dana").forEach { assertNull(it, t.answer(it, named = false)) }
        assertEquals("You asked me to remind you now.", r.all().single().line)
        assertEquals("I'll remind you in 1 hour, at 3:10 PM: call Dana.", t.answer("call Dana"))
        t.answer("remind me in an hour")
        assertEquals("Okay. I'll just tell you it's time.", t.answer("no"))
        t.answer("remind me in an hour"); t.answer("what time is it", named = false)
        assertEquals("I'll remind you in 1 hour, at 3:10 PM: eat.", t.answer("eat"))
        r.clear()
    }

    @Test
    fun `nothing said without the name touches what is set, however it is heard`() = runTest {
        val r = reminders(); val t = tools(r)
        t.answer("remind me at 5 to call mom")
        t.answer("what time", named = false)
        assertEquals("It's 2:10 PM.", t.answer("what time is it", continues = true, named = false))
        assertEquals(1, r.all().size)
        listOf("set a timer", "set an alarm").forEach { asked ->
            t.answer(asked)
            listOf("two hours", "three", "at nine").forEach { t.answer(it, named = false) }
            assertEquals(asked, 1, r.all().size)
        }
        t.answer("remind me in an hour to eat"); advanceTimeBy(16_000)
        t.answer("remind me in an hour to eat lunch", continues = true)
        assertEquals("too late to be the same sentence", 3, r.all().size)
        r.clear()
    }

    @Test
    fun `forget that is about what was just set`() = runTest {
        val r = reminders(); val t = tools(r)
        t.answer("remind me in an hour to eat"); t.answer("what's up over there", named = false)
        assertEquals("Cancelled the reminder for 3:10 PM: eat.", t.answer("Forget that."))
        assertNull("not the phone's to forget", t.answer("forget that"))
        t.answer("remind me in an hour to eat"); t.answer("what's the weather")
        assertEquals("Cancel the reminder for 3:10 PM: eat? Say: Operator, yes.", t.answer("forget that"))
        assertEquals(1, r.all().size)
        r.clear()
    }

    @Test
    fun `never mind from nobody in particular changes nothing, and is answered once`() = runTest {
        val r = reminders(); val t = tools(r)
        assertTrue(!t.stillSet())
        t.answer("remind me in an hour to eat")
        assertTrue(t.stillSet() && !t.stillSet())
        assertEquals("Cancelled the reminder for 3:10 PM: eat.", t.undo())
    }

    @Test
    fun `it can be put right without starting again`() = runTest {
        val r = reminders(); val t = tools(r)
        t.answer("remind me at five to call Dana")
        assertEquals(LocalTools.WITH_NAME, t.answer("no, make it six", named = false))
        assertEquals("Changed. I'll remind you at 6:00 PM: call Dana.", t.answer("No, make it six."))
        assertEquals("and again", "Changed. I'll remind you at 6:30 PM: call Dana.", t.answer("change that to half past six"))
        assertNull("about something else", t.answer("make it stop raining"))
        listOf("make it 350 degrees", "make it ten dollars", "make it 50%", "no, make it two cups").forEach { assertNull(it, t.answer(it, named = false)); assertNull(it, t.answer(it)) }
        t.answer("remind me at six to call Dana")
        assertEquals("I've left that set as it was.", t.answer("make it half"))
        assertEquals("Cancel the reminder for 6:00 PM: call Dana? Say: Operator, yes.", t.answer("undo"))
        t.answer("yes")
        t.answer("remind me tomorrow at nine to call Sam")
        assertEquals("Changed. I'll remind you tomorrow at 10:00 AM: call Sam.", t.answer("actually make that ten"))
        t.answer("set a timer for ten minutes")
        assertEquals("Changed. 15 minutes, starting now.", t.answer("sorry, I meant fifteen"))
        t.answer("wake me up tomorrow at 6")
        assertEquals("Changed. Alarm set for tomorrow at 7:00 AM.", t.answer("make it seven"))
        assertEquals(4, r.all().size)
        t.answer("what's the weather")
        assertNull("no longer about that", t.answer("make it six"))
        assertEquals("Changed. Alarm set for tomorrow at 6:00 AM.", t.answer("no, make it six"))
        r.clear()
    }

    @Test
    fun `an answer that was not understood is asked for again, once, and only the first question explains the name`() = runTest {
        val r = reminders(); val t = tools(r)
        assertEquals("Start with my name: when should I remind you?", t.answer("remind me to call Dana"))
        assertEquals("I didn't get that. When should I remind you?", t.answer("later"))
        assertNull(t.answer("whenever"))
        assertEquals("I'll remind you tomorrow at 8:00 AM: call Dana.", t.answer("tomorrow morning"))
        for ((said, at) in listOf("tonight" to "at 8:00 PM", "this evening" to "at 6:00 PM", "quarter to six" to "at 5:45 PM", "a quarter past four" to "at 4:15 PM", "in the morning" to "tomorrow at 8:00 AM")) {
            t.answer("remind me to eat")
            assertEquals("I'll remind you $at: eat.", t.answer(said))
        }
        assertEquals("I'll remind you at 5:30 PM: call Dana.", t.answer("remind me at half past five to call Dana"))
        t.answer("remind me at 5")
        listOf("tell me a joke", "thanks, you're a star", "play some music").forEach { assertNull(it, t.answer(it)) }
        assertEquals("I'll remind you at 5:00 PM: the oven.", t.answer("the oven"))
        t.reset()
        assertTrue("explained again in a new session", t.answer("set a timer")!!.startsWith("Start with my name"))
        r.clear()
    }

    @Test
    fun `never mind to an alarm silences it, and takes nothing else with it`() = runTest {
        val r = reminders(); var ringing = true
        val t = LocalTools(r, clock = { start + currentTime }, zone = { ZoneId.of("America/Chicago") }, stopRinging = { ringing.also { ringing = false } })
        t.answer("remind me at five to call Dana")
        assertEquals("anybody", Ended(), t.dismissed(byName = false, takesBack = true))
        assertTrue("still ringing", ringing)
        assertEquals(Ended(alarm = true), t.dismissed(byName = true, takesBack = true))
        assertEquals(1, r.all().size)
        assertEquals(Ended(said = "Cancelled the reminder for 5:00 PM: call Dana."), t.dismissed(byName = true, takesBack = true))
        ringing = true
        assertEquals("Stopped.", t.answer("okay, I'm up"))
        ringing = true
        assertEquals("Okay. Again at 7:00 PM.", t.answer("snooze until seven"))
        r.clear()
    }

    @Test
    fun `asking the time does not end the question, and each question may be misheard once`() = runTest {
        val r = reminders(); val t = tools(r)
        t.answer("remind me to call Dana"); t.answer("what time is it")
        assertEquals("I'll remind you at 5:00 PM: call Dana.", t.answer("at five"))
        repeat(2) { t.answer("set a timer"); assertEquals("I didn't get that. For how long?", t.answer("purple")); t.answer("ten minutes") }
        t.answer("remind me to call Dana")
        assertEquals("What time tomorrow?", t.answer("tomorrow"))
        assertEquals("I'll remind you tomorrow at 9:00 AM: call Dana.", t.answer("at nine"))
        t.answer("remind me to call Dana")
        assertEquals("What time this afternoon?", LocalTools(r, clock = { start + 2 * 3_600_000 }, zone = { ZoneId.of("America/Chicago") }).run { answer("remind me to eat"); answer("this afternoon") })
        r.clear()
    }

    @Test
    fun `however it is taken back`() = runTest {
        val r = reminders(); val t = tools(r)
        listOf("no, cancel it", "scratch that", "undo").forEach {
            t.answer("remind me at five to call Dana")
            assertEquals(it, "Cancelled the reminder for 5:00 PM: call Dana.", t.answer(it))
        }
        assertNull("nothing to undo", t.answer("undo"))
        t.answer("remind me at five to call Dana"); t.answer("what time is it")
        assertEquals("the time in between changes nothing", "Changed. I'll remind you at 6:00 PM: call Dana.", t.answer("make it six"))
        r.clear()
        t.answer("remind me at 5")
        assertEquals("I'll remind you at 5:00 PM: cancel the gym membership.", t.answer("cancel the gym membership"))
        r.clear()
    }

    @Test
    fun `an alarm can be put off`() = runTest {
        val r = reminders(); var ringing = true
        val t = LocalTools(r, clock = { start + currentTime }, zone = { ZoneId.of("America/Chicago") }, stopRinging = { ringing.also { ringing = false } })
        assertEquals(LocalTools.NAME_FIRST, t.answer("snooze", named = false))
        assertEquals("Okay. Again in 10 minutes.", t.answer("snooze"))
        assertEquals(start + 600_000, r.all().single().atMillis)
        assertEquals("Nothing is ringing.", t.answer("snooze for five minutes"))
        r.clear()
    }

    @Test
    fun `an alarm is not promised when it could not ring, and can be told to stop`() = runTest {
        val r = reminders()
        var ringing = true
        val silent = LocalTools(r, clock = { start + currentTime }, canRing = { false })
        assertTrue("can't ring" in silent.answer("set an alarm for 6")!!)
        assertEquals(0, r.all().size)
        val t = LocalTools(r, clock = { start + currentTime }, stopRinging = { ringing.also { ringing = false } })
        assertEquals("Stopped.", t.answer("stop the alarm"))
        assertEquals("No alarm is set.", t.answer("stop the alarm"))
        assertEquals("5 minutes and 30 seconds, starting now.", t.answer("set a timer for five minutes and thirty seconds"))
        r.clear()
    }

    @Test
    fun `never mind takes it back, for a moment`() = runTest {
        val r = reminders(); val t = tools(r)
        t.answer("set a timer for ten minutes")
        assertEquals("Cancelled the timer with 10 minutes left.", t.undo())
        assertEquals(0, r.all().size)
        t.answer("set a timer for ten minutes"); advanceTimeBy(61_000)
        assertNull(t.undo())
        assertEquals(1, r.all().size)
        r.clear()
    }

    @Test
    fun `the day is kept when the time comes later, and any words will do for what it is about`() = runTest {
        val r = reminders(); val t = tools(r)
        assertEquals("Start with my name: when should I remind you?", t.answer("remind me tomorrow to call Sam"))
        assertEquals("I'll remind you tomorrow at 9:00 AM: call Sam.", t.answer("at 9"))
        t.answer("remind me at 5:30")
        assertEquals("I'll remind you at 5:30 PM: Call your mom.", t.answer("Call my mom."))
        assertEquals("For how long?", t.answer("set a timer"))
        assertEquals("5 minutes, starting now.", t.answer("5"))
        assertEquals("Alarm set for tomorrow at 6:00 AM.", t.answer("wake me up tomorrow at 6"))
        r.clear()
    }

    @Test
    fun `one that reached nobody is kept, and two in the same words are both said`() = runTest {
        var works = false
        val told = mutableListOf<Long>()
        val r = Reminders(this, clock = { start + currentTime }, load = { null }, save = { saved = it }, release = { released += it }, announce = { if (!works) error("no sound"); told += it.atMillis; true })
        r.add(Reminder(start + 1_000, "Reminder: eat.")); r.add(Reminder(start + 2_000, "Reminder: eat."))
        advanceTimeBy(5_000)
        assertEquals(2, r.all().size)
        assertEquals(emptyList<String>(), released)
        works = true
        r.check(); runCurrent()
        assertEquals(listOf(start + 1_000, start + 2_000), told)
        assertEquals(listOf("Reminder: eat."), released)
        assertNull(saved)
    }

    private class FakeCalendar(var events: List<CalendarEvent>? = emptyList(), override var allowed: Boolean = true) : CalendarReader {
        override suspend fun between(fromMillis: Long, toMillis: Long) = events?.filter { it.endMillis > fromMillis && it.beginMillis < toMillis }
    }

    @Test
    fun `the calendar is read out, to the one who used the name, and not kept`() = runTest {
        val hour = 3_600_000L
        val midnight = Instant.parse("2026-09-24T05:00:00Z").toEpochMilli()
        val c = FakeCalendar(listOf(
            CalendarEvent("Mom's birthday", midnight, midnight + 24 * hour, allDay = true), CalendarEvent("Standup", start - 5 * hour, start - 4 * hour), CalendarEvent("Long lunch", start - hour, start + hour),
            CalendarEvent("Dentist ", start + 20 * 60_000, start + hour), CalendarEvent("", start + 2 * hour + 20 * 60_000, start + 3 * hour), CalendarEvent("*Review*", start + 24 * hour, start + 25 * hour),
        ))
        val t = LocalTools(reminders(), clock = { start + currentTime }, zone = { ZoneId.of("America/Chicago") }, calendar = c)
        assertEquals("Next is Dentist, in 20 minutes.", t.answer("what's next on my calendar"))
        val today = "Today: Long lunch, on now; Dentist at 2:30 PM; something without a name at 4:30 PM; Mom's birthday, all day."
        assertEquals(today, t.answer("what's on my calendar today"))
        assertEquals(PhoneAnswer(today, private = true), t.respond("what's on my calendar today"))
        assertEquals(false, t.respond("what time is it")?.private)
        assertEquals("At 2:30 PM today: Long lunch, 1:10 PM to 3:10 PM; Dentist, 2:30 PM to 3:10 PM.", t.answer("am I free at 2:30"))
        assertEquals("There's nothing with a time on your calendar at 9:00 AM tomorrow.", t.answer("do I have a meeting at 9 tomorrow"))
        assertEquals("Dentist, in 20 minutes.", t.answer("when is my dentist appointment"))
        assertEquals("I don't see that on your calendar in the next two months.", t.answer("when is my meeting with Dana"))
        t.answer("what's on my calendar today")
        assertEquals("Tomorrow: Review at 2:10 PM.", t.answer("and tomorrow?"))
        assertEquals("There's nothing on your calendar on Saturday.", t.answer("what about Saturday"))
        assertEquals(LocalTools.NAME_FIRST, t.answer("what about tomorrow", named = false))
        assertEquals(LocalTools.NAME_FIRST, t.answer("what's on my calendar", named = false))
        t.answer("what time is it")
        assertNull("the weather, perhaps", t.answer("what about tomorrow"))
        c.events = null
        assertEquals("I couldn't read your calendar.", t.answer("what's next on my calendar"))
    }

    @Test
    fun `everything read from the calendar stays on the phone, and what it cannot do is said`() = runTest {
        val hour = 3_600_000L
        val late = Instant.parse("2026-09-25T04:00:00Z").toEpochMilli()
        val c = FakeCalendar(listOf(CalendarEvent("Dentist", start + hour, start + 2 * hour), CalendarEvent("Night shift", late, late + 8 * hour), CalendarEvent("Dentist again", start + 48 * hour, start + 49 * hour)))
        val t = LocalTools(reminders(), clock = { start + currentTime }, zone = { ZoneId.of("America/Chicago") }, calendar = c)
        mapOf(
            "am I free at 3:30" to "At 3:30 PM today: Dentist, 3:10 PM to 4:10 PM.", "when is my dentist appointment" to "Dentist, in 1 hour. And 1 more like it after that.",
            "what's next on my calendar" to "Next is Dentist, in 1 hour.", "what's on my calendar tomorrow" to "Tomorrow: Night shift until 7:00 AM.",
        ).forEach { (asked, said) -> assertEquals(asked, PhoneAnswer(said, private = true), t.respond(asked)) }
        c.events = listOf(CalendarEvent("Workshop", start - 3 * hour, start + hour))
        assertEquals("still going", "At 11:00 AM today: Workshop, 11:10 AM to 3:10 PM.", t.answer("what do I have at 11"))
        c.events = listOf(CalendarEvent("Workshop", start - 3 * hour, start - hour))
        assertEquals("over", "There's nothing with a time on your calendar at 11:00 PM today.", t.answer("what do I have at 11"))
        assertEquals("I can only read your calendar, not change it.", t.answer("move my dentist appointment"))
        listOf("put the meeting notes in my memory", "create a meeting agenda for Monday", "add a meeting note").forEach { assertNull(it, t.answer(it)) }
        assertTrue("one day at a time" in t.answer("how does my week look")!!)
    }

    @Test
    fun `no answers the last thing said, and what is ringing is stopped before anything is cancelled`() = runTest {
        val kept = reminders(); var ringing = false; var said: String? = null
        val t = LocalTools(kept, clock = { start + currentTime }, zone = { ZoneId.of("America/Chicago") }, stopRinging = { ringing.also { ringing = false } }, lastSaid = { said })
        for (word in listOf("cancel it", "no", "undo", "scratch that", "turn it off")) {
            said = t.answer("remind me at five to call Dana"); ringing = true
            assertEquals(word, "Stopped.", t.answer(word))
            assertEquals(word, 1, kept.all().size)
        }
        said = "Do you want the extended forecast?"
        listOf("no", "wrong", "that's wrong").forEach { assertNull(it, t.answer(it)) }
        assertEquals(1, kept.all().size)
        said = t.answer("cancel it")
        assertEquals("Cancel the reminder for 5:00 PM: call Dana? Say: Operator, yes.", said)
        said = "It's 4:00 PM."
        assertNull("the time came in between", t.answer("yes")); assertEquals(1, kept.all().size)
        said = t.answer("remind me at five to call Dana"); said = "An answer."; said = t.answer("undo")
        assertNull("anybody", t.answer("yes", named = false))
        said = "An answer."
        assertEquals("never mind too", Ended(said = "Cancel the reminder for 5:00 PM: call Dana? Say: Operator, yes.", asked = true), t.dismissed(byName = true, takesBack = true))
        said = "Your timer is done."
        assertNull("a timer going off is something said", t.answer("no")); assertEquals(1, kept.all().size)
        said = t.answer("remind me at five to call Dana"); said = "An answer."; said = t.answer("undo")
        assertEquals("Okay. It's still set.", t.answer("no")); said = "An answer."; said = t.answer("undo")
        assertEquals("Cancelled the reminder for 5:00 PM: call Dana.", t.answer("yes"))
        said = t.answer("remind me at six to call Dana"); t.somethingElseKept()
        assertNull("that is about what was kept since", t.answer("forget that"))
        said = t.answer("remind me at six to call Dana")
        assertTrue(t.answer("no")!!.startsWith("Cancelled"))
        t.answer("set an alarm"); ringing = true
        assertNull("somebody else is up", t.answer("I'm up", named = false)); assertTrue(ringing)
        assertEquals("Stopped.", t.answer("I'm up"))
        assertTrue("the alarm asked about is still wanted", t.answer("at seven")!!.startsWith("Alarm set"))
    }

    @Test
    fun `appointments come before holidays`() = runTest {
        val day = 86_400_000L
        val midnight = Instant.parse("2026-09-24T05:00:00Z").toEpochMilli()
        val holidays = listOf("New Year's Day", "Dana's birthday", "Week 1", "Out of office", "Recycling").map { CalendarEvent(it, midnight, midnight + day, allDay = true) }
        val c = FakeCalendar(holidays.take(4) + CalendarEvent("Dentist", start + 20 * 60_000, start + 3_600_000) + CalendarEvent("Review", start + 2 * 3_600_000, start + 3 * 3_600_000))
        val t = LocalTools(reminders(), clock = { start + currentTime }, zone = { ZoneId.of("America/Chicago") }, calendar = c)
        assertEquals("Today: Dentist at 2:30 PM; Review at 4:10 PM; and 4 all-day.", t.answer("what's on my calendar today"))
        c.events = holidays
        assertEquals("Today: New Year's Day, all day; Dana's birthday, all day; Week 1, all day; Out of office, all day; and 1 more.", t.answer("what's on my calendar today"))
    }

    @Test
    fun `permission is asked for when it is first needed`() = runTest {
        var wanted = 0
        val t = LocalTools(reminders(), calendar = FakeCalendar(allowed = false), onCalendarWanted = { wanted++ })
        t.answer("what time is it")
        assertEquals(0, wanted)
        assertTrue("not allowed" in t.answer("what's on my calendar")!!)
        assertEquals(1, wanted)
    }

    @Test
    fun `an all-day event is on its own day here`() = assertEquals(
        Instant.parse("2026-09-24T05:00:00Z").toEpochMilli(), PhoneCalendar.startOfDayHere(Instant.parse("2026-09-24T00:00:00Z").toEpochMilli(), ZoneId.of("America/Chicago")),
    )

    @Test
    fun `a question about cancelling takes a real yes, as the next thing said, with nothing ringing`() = runTest {
        val kept = reminders(); var ringing = false; var said: String? = null
        val t = LocalTools(kept, clock = { start + currentTime }, zone = { ZoneId.of("America/Chicago") }, stopRinging = { ringing.also { ringing = false } }, lastSaid = { said })
        fun asking() { kept.all().forEach { kept.remove(it) }; kept.add(Reminder(start + 3_600_000, "Reminder: eat.")) }
        suspend fun asked() { asking(); said = t.answer("remind me at five to call Dana"); said = "An answer."; said = t.answer("cancel it"); assertTrue(said!!, said!!.startsWith("Cancel the reminder")) }
        for (no in listOf("no", "forget that", "no, cancel that")) { asked(); assertEquals(no, "Okay. It's still set.", t.answer(no)); assertEquals(no, 2, kept.all().size) }
        for (no in listOf("don't", "keep it", "wait", "no thanks")) { asked(); assertEquals(no, "Okay. It's still set.", t.answer(no)); assertEquals(no, 2, kept.all().size) }
        for (unsure in listOf("okay", "sure", "yes?")) { asked(); assertEquals(unsure, said, t.answer(unsure)); assertEquals(unsure, 2, kept.all().size) }
        asked(); assertEquals(Ended(said = "Okay. It's still set."), t.dismissed(byName = true, takesBack = true)); assertEquals(2, kept.all().size)
        asked(); assertEquals(Ended(), t.dismissed(byName = false, takesBack = true, cancels = true)); assertEquals(2, kept.all().size)
        asked(); ringing = true; assertEquals("Stopped.", t.answer("yes")); assertEquals(2, kept.all().size)
        asked(); said = null; assertNull("a tone came in between", t.answer("yes")); assertEquals(2, kept.all().size)
        asked(); t.announced("Your timer is done."); said = "Your timer is done."
        assertEquals("Something came due in between, so I haven't done anything. Ask me again.", t.answer("yes")); assertEquals(2, kept.all().size)
        asked(); testScheduler.advanceTimeBy(40_000); assertEquals("said once more", said, t.answer("yes")); assertEquals(2, kept.all().size)
        asked(); assertEquals("Cancelled the reminder for 5:00 PM: call Dana.", t.answer("cancel it")); assertEquals(1, kept.all().size)
        asked(); assertEquals("Cancelled the reminder for 5:00 PM: call Dana.", t.dismissed(byName = true, takesBack = true, cancels = true).said)
        assertEquals("the other one is not recent", "Nothing recent to cancel. Say: Operator, cancel the reminder.", t.answer("cancel it")); assertEquals(1, kept.all().size)
        kept.all().forEach { kept.remove(it) }
        assertNull("and nothing is set", t.answer("cancel it"))
    }
}
