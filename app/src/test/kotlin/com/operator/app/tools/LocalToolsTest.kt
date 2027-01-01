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

    private fun TestScope.reminders() = Reminders(
        this, clock = { start + currentTime }, load = { saved }, save = { saved = it }, wake = { wakeAt = it }, announce = { if (allowed) said += it; allowed },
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
        assertEquals("Nothing is set.", t.answer("cancel the timer"))
    }

    @Test
    fun `a reminder missing its time or its words is asked about`() = runTest {
        val r = reminders(); val t = tools(r)
        assertEquals("When should I remind you?", t.answer("remind me to call Dana"))
        assertEquals("I'll remind you in 10 minutes: call Dana.", t.answer("ten minutes"))
        assertEquals("I'll remind you at 5:30 PM. What about?", t.answer("remind me at 5:30"))
        assertEquals("I'll remind you at 5:30 PM: the oven.", t.answer("about the oven"))
        assertEquals(listOf("Reminder: call Dana.", "Reminder: the oven."), r.all().map { it.line })
        t.answer("remind me to eat")
        assertNull("a new question is not a time", t.answer("what's the weather"))
        assertNull("and ends the wait for one", t.answer("ten minutes"))
        r.cancelAll()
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
        r.cancelAll()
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
}
