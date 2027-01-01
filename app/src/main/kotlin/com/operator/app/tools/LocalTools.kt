package com.operator.app.tools

import com.operator.core.conversation.ConversationTracker
import com.operator.core.tools.LocalRequest
import com.operator.core.tools.LocalRequests
import java.time.Instant
import java.time.ZoneId

/** Does what the phone can do by itself, and gives back what to say about it (ADR-061). */
class LocalTools(
    private val reminders: Reminders,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    /** Stops volunteering for this long. False when Operator was not volunteering. */
    private val quietFor: (Long) -> Boolean = { false },
) {
    /** What was asked and is half answered: a reminder with no time, or one with no words. */
    private sealed interface Open {
        class Time(val text: String?) : Open
        class Words(val reminder: Reminder) : Open
    }
    private var open: Open? = null
    private var openUntil = 0L

    /** Made by the question a moment ago, which may turn out not to have been finished. */
    private var latest: Reminder? = null

    /** What to say, or null when this is not for the phone. [continues] completes the question before. */
    fun answer(question: String, continues: Boolean = false): String? {
        val now = Instant.ofEpochMilli(clock()).atZone(zone())
        // "Remind me in ten minutes" ... "to call Dana" is one reminder.
        val asked = open?.takeIf { clock() <= openUntil }
        open = null
        val request = LocalRequests.parse(question, now)
        val before = latest?.takeIf { continues }
        latest = null
        if (before != null) {
            // What was added could not be understood. It was confirmed a moment ago, so it stands.
            if (request == null && before in reminders.all()) return "I've left that set as it was."
            reminders.remove(before)
        }
        return when (request) {
            null -> reply(question, asked)
            LocalRequest.TellTime -> "It's ${LocalRequests.sayTime(now)}."
            LocalRequest.TellDate -> "It's ${LocalRequests.sayDate(now)}."
            LocalRequest.NeedsLength -> ask(Open.Time(null), "For how long?")
            is LocalRequest.NeedsTime -> ask(Open.Time(request.text), "When should I remind you?")
            is LocalRequest.Passed -> ask(Open.Time(request.text), "That time has already gone by. When should I remind you?")
            LocalRequest.TooFar -> "I can only set reminders for today and tomorrow."
            LocalRequest.CancelReminders -> when (val n = reminders.cancelAll()) { 0 -> "Nothing is set."; 1 -> "Cancelled."; else -> "Cancelled all $n." }
            LocalRequest.TimeLeft -> left()
            is LocalRequest.Quiet ->
                if (quietFor(request.millis)) "Okay. For ${LocalRequests.sayLength(request.millis)} I'll only answer to my name." else "I already only speak when I'm asked."
            is LocalRequest.Remind -> set(request.atMillis, request.text, request.timerMillis)
        }
    }

    private fun reply(said: String, asked: Open?): String? = when (asked) {
        null -> null
        is Open.Time -> LocalRequests.time(said, Instant.ofEpochMilli(clock()).atZone(zone()))?.let { at -> set(at, asked.text, (at - clock()).takeIf { asked.text == null }) }
        is Open.Words -> if (ConversationTracker.soundsLikeARequest(said)) null else {
            reminders.remove(asked.reminder)
            set(asked.reminder.atMillis, said.trim().trimEnd('.', '!').replace(Regex("^(to|about|that) ", RegexOption.IGNORE_CASE), ""), null)
        }
    }

    private fun set(atMillis: Long, text: String?, timerMillis: Long?): String {
        val line = when {
            timerMillis != null -> "Your timer for ${LocalRequests.sayLength(timerMillis)} is done."
            text != null -> "Reminder: $text."
            else -> "You asked me to remind you now."
        }
        val reminder = Reminder(atMillis, line, isTimer = timerMillis != null)
        reminders.add(reminder)
        latest = reminder
        if (timerMillis != null) return "${LocalRequests.sayLength(timerMillis).replaceFirstChar(Char::titlecase)}, starting now."
        // The time is always said back, because it may have been misheard.
        val on = "I'll remind you ${whenIs(atMillis)}"
        return if (text != null) "$on: $text." else ask(Open.Words(reminder), "$on. What about?")
    }

    private fun whenIs(atMillis: Long): String {
        val now = Instant.ofEpochMilli(clock()).atZone(zone())
        val at = Instant.ofEpochMilli(atMillis).atZone(zone())
        val away = atMillis - clock()
        return if (away < SOON_MILLIS) "in ${LocalRequests.sayLength(away)}"
        else (if (at.toLocalDate() == now.toLocalDate()) "" else if (at.toLocalDate() == now.toLocalDate().plusDays(1)) "tomorrow " else LocalRequests.sayDate(at) + " ") + "at ${LocalRequests.sayTime(at)}"
    }

    private fun left(): String? {
        val all = reminders.all()
        val next = all.firstOrNull { it.isTimer } ?: all.firstOrNull() ?: return "Nothing is set."
        return "${LocalRequests.sayLength((next.atMillis - clock()).coerceAtLeast(0))} left."
    }

    private fun ask(what: Open, question: String): String {
        open = what
        openUntil = clock() + OPEN_MILLIS
        return question
    }

    private companion object {
        const val OPEN_MILLIS = 30_000L
        const val SOON_MILLIS = 60 * 60_000L + 1_000
    }
}
