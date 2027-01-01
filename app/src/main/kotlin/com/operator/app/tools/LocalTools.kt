package com.operator.app.tools

import com.operator.core.conversation.Answers
import com.operator.core.tools.CalendarQuestion
import com.operator.core.tools.LocalRequest
import com.operator.core.tools.LocalRequest.Kind
import com.operator.core.tools.LocalRequests
import com.operator.core.tts.SpeakableText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** What the phone says to something. [private] was written by other people too, and goes no further than the phone. */
data class PhoneAnswer(val text: String, val private: Boolean = false, /** Has the user's own words in it, like a reminder, so it is not handed to whoever speaks next without the name. */ val personal: Boolean = false)

/** What "never mind" or "stop" did: silenced an alarm, or took something back and says so, or neither. */
data class Ended(val alarm: Boolean = false, val said: String? = null, val asked: Boolean = false)

/** Does what the phone can do by itself, and gives back what to say about it (ADR-061). */
class LocalTools(
    private val reminders: Reminders,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    /** Stops volunteering for this long. False when Operator was not volunteering. */
    private val quietFor: (Long) -> Boolean = { false },
    private val calendar: CalendarReader? = null,
    /** The calendar was asked about and may not be read yet. */
    private val onCalendarWanted: () -> Unit = {},
    /** Whether an alarm could be shown and heard. */
    private val canRing: () -> Boolean = { true },
    /** Silences the alarm going off now. False when none is. */
    private val stopRinging: () -> Boolean = { false },
    /** The last thing Operator said, whoever worked it out. Left out, it is the last answer given here. */
    private val lastSaid: (() -> String?)? = null,
) {
    private var calendarUntil = 0L

    /** What was asked and is half answered. */
    private sealed interface Open {
        /** Each asking is its own, so that each may be misheard once. */
        class Length : Open
        class Time(val request: LocalRequest.NeedsTime) : Open
        class Words(val reminder: Reminder) : Open
        class Cancelling(val reminder: Reminder, val question: String) : Open
    }
    private var open: Open? = null
    private var openUntil = 0L

    /** Whether "say my name with that" has been said about it. */
    private var toldToName = false

    /** Made by the question a moment ago, which may turn out not to have been finished. */
    private var latest: Reminder? = null
    private var latestAt = 0L
    /** What was said when it was made. */
    private var latestSaid: String? = null
    private var answered: String? = null

    /** Something else was asked since. It can still be cancelled, after asking, but is no longer corrected or added to. */
    private var aside = false

    /**
     * Whether what is said now is the direct reply to [words]. The one rule for taking anything back (F-320, F-350, F-360): at once
     * only in reply to the words that confirmed it, and in every other case it is asked about first. Each list of
     * words that did without it has ended up taking the wrong thing.
     */
    private fun inReplyTo(words: String?): Boolean = words != null && words == (if (lastSaid != null) lastSaid.invoke() else answered)

    /** The computer has just kept something, so that is what "forget that" is about now. */
    fun somethingElseKept() { latest = null }

    /** Whether it has been explained that an answer needs the name too. Once is enough; after that it only sounds like a scolding. */
    private var toldToStartWithName = false

    /** A new session, perhaps hours later. */
    fun reset() {
        open = null
        latest = null
        toldToStartWithName = false
    }

    private fun now(): ZonedDateTime = Instant.ofEpochMilli(clock()).atZone(zone())

    /** Whether to let the speaker finish before doing this. */
    fun changes(question: String): Boolean = LocalRequests.changes(question, now())

    /**
     * What to say, or null when this is not for the phone. [continues] completes the question this was last asked, and replaces what that did.
     * Without the name ([named]) it may have been anyone, so nothing is created, changed, completed,
     * confirmed or removed, and nothing private is read out. There are no exceptions: each one there
     * has been let somebody else's words do something.
     */
    suspend fun respond(question: String, continues: Boolean = false, named: Boolean = true): PhoneAnswer? {
        val today = now().toLocalDate()
        val about = CalendarQuestion.parse(question, today, now().toLocalTime()) ?: if (clock() <= calendarUntil) CalendarQuestion.another(question, today) else null
        calendarUntil = 0
        // "Cancel my three o'clock" with an alarm at three, which is the phone's to cancel, where the calendar is not.
        if (named && about == CalendarQuestion.Change) MY_TIME.matchEntire(question.lowercase().trim().trimEnd('.', '!'))?.let { m ->
            val at = LocalRequests.time(m.groupValues[1], now(), alarm = true) ?: return@let
            reminders.all().filter { it.kind != Kind.TIMER && (it.atMillis - at) % HALF_A_DAY == 0L }.let { those ->
                if (those.isNotEmpty()) return PhoneAnswer((if (those.size == 1) askToCancel(those[0]) else list(those, null) + " Tell me which one to cancel.").also { said -> answered = said })
            }
        }
        if (about != null && calendar != null) {
            if (!named) return PhoneAnswer(NAME_FIRST)
            open = null
            latest = null
            calendarUntil = clock() + OPEN_MILLIS
            return read(about, calendar)
        }
        val was = latest
        return answerPlainly(question, continues, named)?.let { answered = it; if (latest !== was) latestSaid = it; PhoneAnswer(it, personal = LocalRequests.parse(question, now()).let { r -> r == null || !r.harmless || r == LocalRequest.TimeLeft }) }
            // Somebody else answers it.
            ?: null.also { if (named) answered = null }
    }

    /** [respond], for the words alone. */
    suspend fun answer(question: String, continues: Boolean = false, named: Boolean = true): String? = respond(question, continues, named)?.text

    private fun answerPlainly(question: String, continues: Boolean, named: Boolean): String? {
        if (!named && LocalRequests.isMute(question)) return NAME_FIRST
        // "Remind me in ten minutes" ... "to call Dana" is one reminder.
        val asked = open?.takeIf { clock() <= openUntil }
        // Somebody else talking does not answer for the user, nor end the wait for their answer.
        val late = (open as? Open.Cancelling)?.takeIf { asked == null && inReplyTo(it.question) }
        if (named) open = null
        val q = question.lowercase().replace('’', '\'').trim { !it.isLetterOrDigit() }
        // What is ringing comes first, whatever word is used for stopping it. What was being asked about can wait.
        if (named && (RINGING.matches(q) || FORGET_THAT.matches(q) || NO.matches(q) || Answers.yes(q)) && stopRinging()) { open = asked; return "Stopped." }
        // Whatever it was a yes to, here or on the computer, was asked before that.
        if (named && Answers.yes(q) && inReplyTo(announced)) return CAME_BETWEEN
        if (named && asked is Open.Cancelling && inReplyTo(asked.question)) {
            // "Yes?" is somebody who did not hear.
            val doubtful = question.trim().endsWith("?")
            if (!doubtful && (Answers.yes(q) || CANCEL_IT.matches(q))) return cancelNow(asked.reminder)
            if (NO.matches(q) || Answers.no(q) || FORGET_THAT.matches(q) && !CANCEL_IT.matches(q)) return STILL_SET_THEN
            if (doubtful && Answers.yes(q) || Answers.unsure(q)) return askToCancel(asked.reminder)
        }
        if (named && late != null && Answers.no(q)) return STILL_SET_THEN
        // Nothing was said since, but it is a while ago: what the yes is to is said once more.
        if (named && late != null && Answers.yes(q)) return if (late.reminder in reminders.all()) askToCancel(late.reminder) else GONE
        if (named && (FORGET_THAT.matches(q) || asked == null && NO.matches(q))) {
            val last = latest?.takeIf { clock() - latestAt <= FORGET_MILLIS && it in reminders.all() }
            if (last != null && inReplyTo(latestSaid)) { latest = null; reminders.remove(last); return cancelled(last) }
            // "No" may be the answer to anything said since. "Cancel it" is about something, and this may be it.
            return if (FORGET_THAT.matches(q) && last != null) askToCancel(last) else if (asked == null && q.startsWith("cancel")) nothingRecent() else null
        }
        // "I meant to ask about the weather" corrects nothing that was set. After another question only "no, ..." is still about it, and it says what it changed.
        CORRECTION.matchEntire(q)?.takeIf { TIMELY.containsMatchIn(it.groupValues[1]) && !MEASURED.containsMatchIn(question.lowercase()) }?.let { m ->
            val last = latest?.takeIf { (!aside || named && q.startsWith("no")) && clock() - latestAt <= FORGET_MILLIS && it in reminders.all() } ?: return@let
            return if (named) correct(last, m.groupValues[1]) else WITH_NAME
        }
        SNOOZE.matchEntire(q)?.let { m ->
            val length = m.groupValues[1]
            // "Snooze button is broken."
            if (!named) return NAME_FIRST.takeIf { length.isEmpty() || TIMELY.containsMatchIn(length) }
            // It would be silenced for good, and called put off.
            if (!canRing()) return CANNOT_RING
            m.groupValues[1].takeIf { it.startsWith("until ") || it.startsWith("till ") }?.let { LocalRequests.time(it.substringAfter(' '), now(), alarm = true) }?.let { at ->
                if (!stopRinging()) return "Nothing is ringing."
                set(at, null, null, alarm = true)
                return "Okay. Again at ${clockTime(at)}.".replace("at tomorrow", "tomorrow")
            }
            val millis = if (length.isEmpty()) SNOOZE_MILLIS else LocalRequests.length(length, now()) ?: SNOOZE_MILLIS
            if (!stopRinging()) return "Nothing is ringing."
            set(clock() + millis, null, null, alarm = true)
            return "Okay. Again in ${LocalRequests.sayLength(millis)}."
        }
        val request = LocalRequests.parse(question, now())
        if (!named && request != null && !request.harmless) return NAME_FIRST.takeUnless { request is LocalRequest.NeedsTime && WAKE_ME.containsMatchIn(q) }
        val before = latest?.takeIf { continues && named && !aside && clock() - latestAt <= UNDO_MILLIS }
        val was = latest
        if (named) latest = null
        if (before != null) {
            // What was added could not be understood. It was confirmed a moment ago, so it stands.
            if (request == null && before in reminders.all()) return LEFT_AS_IT_WAS
            reminders.remove(before)
        }
        return when (request) {
            LocalRequest.TellTime, LocalRequest.TellDate, LocalRequest.TellYear, LocalRequest.CanYouHear, LocalRequest.TimeLeft, is LocalRequest.ListReminders -> {
                // Asking the time does not answer "When?", nor take it back.
                if (named) { open = asked; if (before == null) latest = was }
                tell(request)
            }
            null -> {
                val waiting = open
                val until = openUntil
                open = null
                // What was not an answer does not end the wait for one.
                reply(question, asked, named).also { if (!named) open = waiting else if (it == null && asked != null) { open = asked; openUntil = until }
                    if (named && it == null && before == null && was != null) { latest = was; aside = true }
                }
            }
            LocalRequest.NeedsLength -> ask(Open.Length(), "For how long?")
            is LocalRequest.NeedsTime -> ask(Open.Time(request), if (request.alarm) "For what time?" else WHEN)
            is LocalRequest.Passed -> ask(Open.Time(LocalRequest.NeedsTime(request.text)), WHEN, "That time has already gone by. ")
            LocalRequest.TooFar -> "I can only set reminders for today and tomorrow."
            LocalRequest.Repeats -> "I can't repeat a reminder yet. I can set one for today or tomorrow."
            LocalRequest.TwoTimes -> "One at a time, please. Tell me the first one."
            is LocalRequest.Cancel -> if (request.kind == Kind.ALARM && request.about.isEmpty() && stopRinging()) "Stopped." else cancel(request)
            is LocalRequest.Quiet ->
                if (quietFor(request.millis)) "Okay. For ${LocalRequests.sayLength(request.millis)} I'll only answer to my name." else "I already only speak when I'm asked."
            is LocalRequest.Remind -> set(request.atMillis, request.text, request.timerMillis, request.alarm).also {
                // A timer in between has nothing to do with "when should I remind you?", which still wants its answer.
                if (request.timerMillis != null && open == null && (asked is Open.Time || asked is Open.Words)) { open = asked; openUntil = clock() + OPEN_MILLIS }
            }
        }
    }

    private fun tell(request: LocalRequest): String = when (request) {
        LocalRequest.TellTime -> "It's ${LocalRequests.sayTime(now())}."
        LocalRequest.TellDate -> "It's ${LocalRequests.sayDate(now())}."
        LocalRequest.TellYear -> "It's ${now().year}."
        is LocalRequest.ListReminders -> list(reminders.all().of(request.kind), request.kind)
        LocalRequest.TimeLeft -> left()
        else -> "Yes, I can hear you."
    }

    private suspend fun read(about: CalendarQuestion, calendar: CalendarReader): PhoneAnswer {
        if (about == CalendarQuestion.Change) return PhoneAnswer("I can only read your calendar, not change it.")
        if (about == CalendarQuestion.TooWide) return PhoneAnswer("I can only read your calendar, one day at a time. Say, for example: Operator, what about Friday.")
        if (!calendar.allowed) {
            onCalendarWanted()
            return PhoneAnswer("I'm not allowed to see your calendar yet. Open Operator on your phone and allow it, then ask me again.")
        }
        val now = clock()
        if (about is CalendarQuestion.Day) {
            val start = about.date.atTime(if (about.evening) EVENING_HOUR else 0, 0).atZone(zone()).toInstant().toEpochMilli()
            val end = about.date.plusDays(1).atStartOfDay(zone()).toInstant().toEpochMilli()
            val events = calendar.between(maxOf(start, now), end) ?: return PhoneAnswer(UNREADABLE)
            val day = if (about.evening && about.date == now().toLocalDate()) "tonight" else sayDay(about.date)
            if (events.isEmpty()) return PhoneAnswer(if (start < now) "There's nothing more on your calendar $day." else "There's nothing on your calendar $day.")
            // Appointments first. Holidays and birthdays are named only where there is room.
            val (allDay, timed) = events.partition { it.allDay }
            val said = timed.take(MOST_SAID).map { title(it) + if (it.beginMillis < now) ", on now" else if (it.beginMillis < start) " until ${LocalRequests.sayTime(Instant.ofEpochMilli(it.endMillis).atZone(zone()))}" else " at ${timeOf(it)}" } +
                listOfNotNull("${timed.size - MOST_SAID} more".takeIf { timed.size > MOST_SAID }) +
                if (timed.size + allDay.size <= MOST_SAID || timed.isEmpty()) allDay.take(MOST_SAID).map { "${title(it)}, all day" } + listOfNotNull("${allDay.size - MOST_SAID} more".takeIf { allDay.size > MOST_SAID })
                else if (allDay.isEmpty()) emptyList() else listOf("${allDay.size} all-day")
            val counted = events.size > MOST_SAID
            return PhoneAnswer("${day.replaceFirstChar(Char::titlecase)}: ${if (counted) said.dropLast(1).joinToString("; ") + "; and " + said.last() else said.joinToString("; ")}.", private = true)
        }
        if (about is CalendarQuestion.At) {
            // "At eleven", at noon: the one at eleven, if it is still going, and otherwise tonight.
            val running = about.earlier?.let { about.date.atTime(it).atZone(zone()) }?.takeIf { then ->
                val began = then.toInstant().toEpochMilli()
                (calendar.between(began, began + ABOUT_THEN_MILLIS) ?: return PhoneAnswer(UNREADABLE)).any { !it.allDay && it.endMillis > now }
            }
            val at = running ?: about.date.atTime(about.time).atZone(zone())
            val from = at.toInstant().toEpochMilli()
            val then = "at ${LocalRequests.sayTime(at)} ${sayDay(about.date)}"
            val on = (calendar.between(from, from + ABOUT_THEN_MILLIS) ?: return PhoneAnswer(UNREADABLE)).filter { !it.allDay }
            if (on.isEmpty()) return PhoneAnswer("There's nothing with a time on your calendar $then.")
            return PhoneAnswer("${then.replaceFirstChar(Char::titlecase)}: ${on.take(MOST_SAID).joinToString("; ") { title(it) + ", ${timeOf(it)} to ${LocalRequests.sayTime(Instant.ofEpochMilli(it.endMillis).atZone(zone()))}" }}.", private = true)
        }
        if (about is CalendarQuestion.Find) {
            val those = (calendar.between(now, now + FIND_MILLIS) ?: return PhoneAnswer(UNREADABLE)).filter { e ->
                val title = WORDS.findAll(e.title.lowercase()).map { it.value }.toList()
                about.words.all { word -> title.any { it.startsWith(word) } }
            }
            val found = those.firstOrNull() ?: return PhoneAnswer("I don't see that on your calendar in the next two months.")
            val day = Instant.ofEpochMilli(found.beginMillis).atZone(zone()).toLocalDate()
            return PhoneAnswer("${title(found)}, ${if (found.allDay) "all day ${sayDay(day)}" else if (found.beginMillis < now) "on now" else whenIs(found.beginMillis)}.${if (those.size > 1) " And ${those.size - 1} more like it after that." else ""}", private = true)
        }
        val next = (calendar.between(now, now + NEXT_MILLIS) ?: return PhoneAnswer(UNREADABLE)).firstOrNull { !it.allDay && it.beginMillis > now }
            ?: return PhoneAnswer("There's nothing with a time on your calendar for the next week.")
        return PhoneAnswer("Next is ${title(next)}, ${whenIs(next.beginMillis)}.", private = true)
    }

    private fun timeOf(event: CalendarEvent) = LocalRequests.sayTime(Instant.ofEpochMilli(event.beginMillis).atZone(zone()))

    private fun sayDay(date: LocalDate): String {
        val today = now().toLocalDate()
        return when {
            date == today -> "today"
            date == today.plusDays(1) -> "tomorrow"
            date < today.plusDays(7) -> "on " + LocalRequests.sayDate(date.atStartOfDay(zone())).substringBefore(',')
            else -> "on " + LocalRequests.sayDate(date.atStartOfDay(zone()))
        }
    }

    private fun title(event: CalendarEvent) = SpeakableText.clean(event.title.replace(Regex("""\s+"""), " ").trim()).take(MOST_OF_A_TITLE).trimEnd('.', ' ').ifBlank { "something without a name" }

    private var saidStillSet: Reminder? = null

    /** "Never mind" from nobody in particular. Said once, so the user does not think it is gone. */
    fun stillSet(): Boolean {
        val last = latest?.takeIf { clock() - latestAt <= FORGET_MILLIS && !aside && it != saidStillSet && it in reminders.all() } ?: return false
        saidStillSet = last
        return true
    }

    /**
     * "Never mind" and "stop". An alarm going off is what they are about, and then nothing else goes (F-320). Only from whoever used the
     * name ([byName]). [takesBack] when it was said about something the phone did, and [cancels] when the word was "cancel".
     */
    fun dismissed(byName: Boolean, takesBack: Boolean, cancels: Boolean = false): Ended {
        if (!byName) return Ended()
        if (stopRinging()) return Ended(alarm = true)
        val pending = (open as? Open.Cancelling)?.takeIf { inReplyTo(it.question) }
        val inTime = clock() <= openUntil
        open = null
        // To "cancel the reminder?", "never mind" is a no.
        if (pending != null && !cancels) return Ended(said = STILL_SET_THEN.also { answered = it })
        if (pending != null && inTime) return Ended(said = cancelNow(pending.reminder).also { answered = it })
        return if (takesBack) (undo() ?: if (cancels) nothingRecent() else null).let { Ended(said = it, asked = open is Open.Cancelling) } else Ended()
    }

    /** Something is set, but not lately, and a tone would leave it open whether that is gone now. */
    private fun nothingRecent(): String? = reminders.all().firstOrNull()?.let { "Nothing recent to cancel. Say: Operator, cancel the ${name(it.kind)}." }

    private var announced: String? = null

    /** A reminder that came due is being said, which answers nothing and is now the last thing heard. */
    fun announced(line: String) { announced = line }

    private fun cancelNow(reminder: Reminder): String {
        latest = null
        return if (reminders.remove(reminder)) cancelled(reminder) else GONE
    }

    private fun askToCancel(reminder: Reminder): String {
        val question = cancelled(reminder).replaceFirst("Cancelled", "Cancel").trimEnd('.') + "? Say: Operator, yes."
        open = Open.Cancelling(reminder, question)
        openUntil = clock() + OPEN_MILLIS
        return question
    }

    /** "Never mind", soon after: what to say was taken back, or the question whether to, or null when there is nothing. */
    fun undo(): String? {
        open = null
        val last = latest?.takeIf { clock() - latestAt <= FORGET_MILLIS && it in reminders.all() } ?: return null
        if (!inReplyTo(latestSaid)) return askToCancel(last).also { answered = it }
        latest = null
        reminders.remove(last)
        return cancelled(last)
    }

    private fun reply(said: String, asked: Open?, named: Boolean): String? = if (!named) asked?.let { withName(said, it) } else when (asked) {
        null, is Open.Cancelling -> null
        is Open.Length -> LocalRequests.length(said, now())?.let { set(clock() + it, null, it, alarm = false) } ?: again(asked, said, "For how long?")
        is Open.Time -> LocalRequests.time(said, now(), asked.request.day, wake = asked.request.text == LocalRequests.WAKE_UP, alarm = asked.request.alarm)
            ?.let { set(it, asked.request.text, null, asked.request.alarm) }
            ?: LocalRequests.dayAlone(said, now())?.let { day -> ask(Open.Time(asked.request.copy(day = day)), "What time $day?") } ?: again(asked, said, if (asked.request.alarm) "For what time?" else WHEN)
        // "Call my mom" sounds like a request, and here it is what the reminder is about.
        is Open.Words -> when {
            isQuestion(said) || NOT_A_SUBJECT.containsMatchIn(said.lowercase().replace('’', '\'')) -> null
            NO.matches(said.lowercase().trim { !it.isLetterOrDigit() }) -> "Okay. I'll just tell you it's time."
            else -> reword(asked.reminder, LocalRequests.subject(said))
        }
    }

    /** What sounds like the answer, from nobody in particular. Said once, and the question stays open. */
    private fun withName(said: String, asked: Open): String? {
        val answers = when (asked) {
            is Open.Cancelling -> false
            is Open.Length -> LocalRequests.length(said, now()) != null
            is Open.Time -> LocalRequests.time(said, now(), asked.request.day, wake = asked.request.text == LocalRequests.WAKE_UP, alarm = asked.request.alarm) != null
            // Almost anything could be what it is about, so only what is put like an answer.
            is Open.Words -> ABOUT.containsMatchIn(said) && LocalRequests.subject(said) != null
        }
        if (!answers) return null
        if (toldToName) return NAME_FIRST
        toldToName = true
        openUntil = clock() + OPEN_MILLIS
        return WITH_NAME
    }

    /** Not understood. Said the first time, and the question stays open; after that it goes to the model. */
    private fun again(asked: Open, said: String, question: String): String? {
        if (isQuestion(said) || asked === misheard || said.trim().count { it == ' ' } >= MOST_WORDS || NOT_A_SUBJECT.containsMatchIn(said.lowercase().replace('’', '\''))) return null
        misheard = asked
        return ask(asked, question, "I didn't get that. ")
    }
    private var misheard: Open? = null

    /** "No, make it six." */
    private fun correct(last: Reminder, said: String): String {
        // Before anything goes: it would be gone, and called changed.
        if (last.kind == Kind.ALARM && !canRing()) return CANNOT_RING
        latest = last
        if (last.kind == Kind.TIMER) return LocalRequests.length(said, now())?.let { reminders.remove(last); CHANGED + set(clock() + it, null, it, alarm = false) } ?: LEFT_AS_IT_WAS
        val day = Instant.ofEpochMilli(last.atMillis).atZone(zone()).toLocalDate()
        val at = LocalRequests.time(said, now(), "tomorrow".takeIf { day == now().toLocalDate().plusDays(1) }, alarm = last.kind == Kind.ALARM) ?: return LEFT_AS_IT_WAS
        reminders.remove(last)
        val text = if (last.kind == Kind.ALARM) LocalRequests.WAKE_UP.takeIf { it in last.line } else last.line.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.removeSuffix(".")
        return CHANGED + set(at, text, null, last.kind == Kind.ALARM)
    }

    private fun reword(reminder: Reminder, text: String?): String {
        reminders.remove(reminder)
        return set(reminder.atMillis, text, null, alarm = false)
    }

    private fun isQuestion(said: String): Boolean =
        said.trim().endsWith("?") || said.trim().substringBefore(' ').lowercase().replace('’', '\'') in QUESTION_WORDS

    private fun set(atMillis: Long, text: String?, timerMillis: Long?, alarm: Boolean): String {
        if (alarm && !canRing()) return CANNOT_RING
        val line = when {
            timerMillis != null -> "Your timer for ${LocalRequests.sayLength(timerMillis, exact = true)} is done."
            alarm -> if (text == LocalRequests.WAKE_UP) "It's time to wake up." else "This is your alarm."
            text != null -> "$PREFIX$text."
            else -> "You asked me to remind you now."
        }
        val reminder = Reminder(atMillis, line, if (timerMillis != null) Kind.TIMER else if (alarm) Kind.ALARM else Kind.REMINDER)
        reminders.add(reminder)
        latest = reminder
        latestAt = clock()
        aside = false
        if (timerMillis != null) return "${LocalRequests.sayLength(timerMillis, exact = true).replaceFirstChar(Char::titlecase)}, starting now."
        // The time is always said back, because it may have been misheard.
        if (alarm) return "Alarm set for ${clockTime(atMillis)}."
        // Both ways when it is soon: "at three" and "in three minutes" sound alike.
        val on = "I'll remind you ${whenIs(atMillis)}" + if (atMillis - clock() in 0 until SOON_MILLIS) ", at ${clockTime(atMillis)}".replace("at tomorrow", "tomorrow") else ""
        return if (text != null) "$on: $text." else ask(Open.Words(reminder), "What about?", "$on. ")
    }

    private fun List<Reminder>.of(kind: Kind?) = filter { kind == null || it.kind == kind }

    private fun cancel(request: LocalRequest.Cancel): String {
        val those = reminders.all().of(request.kind).filter { r ->
            val line = WORDS.findAll(r.line.lowercase()).map { it.value }.toList()
            request.about.all { word -> line.any { it == word || it == "${word}s" } }
        }
        return when {
            those.isEmpty() -> if (request.about.isEmpty()) "No ${name(request.kind)} is set." else "I don't have a ${name(request.kind)} like that."
            those.size == 1 -> { reminders.remove(those[0]); cancelled(those[0]) }
            request.all -> { those.forEach(reminders::remove); "Cancelled all ${those.size}." }
            else -> list(those, request.kind) + " Tell me which one to cancel, or say cancel all ${name(request.kind)}s."
        }
    }

    private fun list(those: List<Reminder>, kind: Kind?): String = when (those.size) {
        0 -> "No ${name(kind)} is set."
        1 -> "One: ${describe(those[0])}."
        else -> "You have ${those.size}: ${those.take(MOST_SAID).joinToString("; ", transform = ::describe)}${if (those.size > MOST_SAID) "; and ${those.size - MOST_SAID} more" else ""}."
    }

    private fun name(kind: Kind?) = (kind ?: Kind.REMINDER).name.lowercase()

    /** "Cancelled: call Dana" would be a call that is off. */
    private fun cancelled(r: Reminder): String = when (r.kind) {
        Kind.TIMER, Kind.ALARM -> "Cancelled ${describe(r)}."
        Kind.REMINDER -> "Cancelled the reminder for ${clockTime(r.atMillis)}" + if (r.line.startsWith(PREFIX)) ": ${r.line.removePrefix(PREFIX)}" else "."
    }

    private fun describe(r: Reminder): String = when (r.kind) {
        Kind.TIMER -> "the timer with ${LocalRequests.sayLength((r.atMillis - clock()).coerceAtLeast(0))} left"
        Kind.ALARM -> "the alarm for ${clockTime(r.atMillis)}"
        Kind.REMINDER -> (if (r.line.startsWith(PREFIX)) r.line.removePrefix(PREFIX).trimEnd('.') else "a reminder") + ", ${whenIs(r.atMillis)}"
    }

    private fun whenIs(atMillis: Long): String {
        val away = atMillis - clock()
        if (away in 0 until SOON_MILLIS) return "in ${LocalRequests.sayLength(away)}"
        return clockTime(atMillis).let { if (it.first().isDigit()) "at $it" else it }
    }

    private fun clockTime(atMillis: Long): String {
        val at = Instant.ofEpochMilli(atMillis).atZone(zone())
        val day = at.toLocalDate()
        val today = now().toLocalDate()
        val time = LocalRequests.sayTime(at)
        return if (day == today) time else if (day == today.plusDays(1)) "tomorrow at $time" else "${LocalRequests.sayDate(at)} at $time"
    }

    private fun left(): String {
        val all = reminders.all()
        val next = all.firstOrNull { it.kind == Kind.TIMER } ?: all.firstOrNull() ?: return "Nothing is set."
        return "${LocalRequests.sayLength((next.atMillis - clock()).coerceAtLeast(0))} left."
    }

    private fun ask(what: Open, question: String, first: String = ""): String {
        open = what
        openUntil = clock() + OPEN_MILLIS
        toldToName = false
        if (toldToStartWithName) return first + question
        toldToStartWithName = true
        return first + "Start with my name: " + question.replaceFirstChar(Char::lowercase)
    }

    companion object {
        const val CALENDAR_PLACEHOLDER = "(Read from the calendar.)"
        private const val UNREADABLE = "I couldn't read your calendar."
        private const val EVENING_HOUR = 17
        private const val NEXT_MILLIS = 7 * 86_400_000L
        private const val FIND_MILLIS = 60 * 86_400_000L
        private const val ABOUT_THEN_MILLIS = 30 * 60_000L
        private const val MOST_OF_A_TITLE = 80
        private const val CANNOT_RING = "I can't ring an alarm, because notifications are off for Operator. Turn them on in your phone's settings, then ask me again."
        const val NAME_FIRST = "Say my name first, and I'll do that."
        const val TOGETHER = "I didn't catch my name. Say it again with the request, or tap and then ask."
        const val WITH_NAME = "Say my name with that."
        const val STILL_SET = "That's still set. To cancel it, say my name first."
        private const val HALF_A_DAY = 12 * 3_600_000L
        private val MY_TIME = Regex("""(?:cancel|delete) my (.+?)(?:,? please)?""")
        private val FORGET_THAT = Regex("""(?:(?:no|wait|actually|please)[,.!]* )*(?:(?:forget|delete|erase|cancel|undo|scratch|remove) (?:that|this|it|(?:the|that) last one)|undo)(?: please)?""")
        /** Said to an alarm going off. */
        private val RINGING = Regex("""(?:(?:okay|ok|please|yes|alright),? )*(?:turn (?:it|that) off|shut (?:it|that) off|i'm (?:up|awake)|i am (?:up|awake)|stop ringing)(?: now| please)?""")
        private val TIMELY = Regex("""\d|\b(?:one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|\w+teen|twenty|thirty|forty|fifty|half|quarter|noon|midnight|hours?|minutes?|morning|afternoon|evening|tonight|tomorrow)\b""")
        /** "Make it 350 degrees" is said to whoever is at the oven. */
        private val MEASURED = Regex("""\b(?:degrees?|percent|dollars?|pounds?|ounces?|inch(?:es)?|feet|miles?|people|cups?|slices?)\b|[°%$]""")
        private const val CHANGED = "Changed. "
        /** "Wake me when dinner's ready" is asked of somebody in the house. */
        private val WAKE_ME = Regex("""\bwake me\b""")
        private val NO = Regex("""(?:no|nope|wrong|that's wrong)""")
        private val CANCEL_IT = Regex("""(?:please )?(?:delete|erase|cancel|undo|remove) (?:that|this|it|(?:the|that) last one)(?: please)?""")
        private const val STILL_SET_THEN = "Okay. It's still set."
        private const val CAME_BETWEEN = "Something came due in between, so I haven't done anything. Ask me again."
        private const val GONE = "That's already gone."
        private const val FORGET_MILLIS = 60_000L
        private const val WHEN = "When should I remind you?"
        private const val LEFT_AS_IT_WAS = "I've left that set as it was."
        private val CORRECTION = Regex("""(?:(?:no|actually|wait|sorry|oops)[,.!]* )*(?:make (?:it|that)|change (?:it|that) to|i (?:meant|said)) (.+)""")
        private val SNOOZE = Regex("""(?:please )?(?:snooze(?: it| that| the alarm)?)(?: for)?(?: (.+))?""")
        /** "Make it six", which is about what the phone has just set, and if it has set nothing is not for Operator. */
        fun corrects(said: String): Boolean = CORRECTION.matches(said.lowercase().replace('’', '\'').trim { !it.isLetterOrDigit() })
        private const val SNOOZE_MILLIS = 10 * 60_000L
        private val ABOUT = Regex("""^\W*(?:to|about|that|for)\b""", RegexOption.IGNORE_CASE)
        /** Asked of Operator or said to it, and not what a reminder is about. */
        private val NOT_A_SUBJECT = Regex("""^\W*(?:tell me|show me|give me|play|set an?|(?:cancel|stop)(?= (?:it|that|this|please)\b|\W*$)|remind me|remember that|thanks|thank you|you're|you are|i'm|never ?mind)\b""")
        private const val MOST_WORDS = 5
        private const val PREFIX = "Reminder: "
        private const val OPEN_MILLIS = 30_000L
        private const val UNDO_MILLIS = 15_000L
        private const val SOON_MILLIS = 60 * 60_000L + 1_000
        private const val MOST_SAID = 4
        private val WORDS = Regex("""[\w']+""")
        private val QUESTION_WORDS = setOf(
            "what", "what's", "who", "who's", "when", "when's", "where", "where's", "why", "how", "how's", "which", "whose",
            "is", "are", "was", "were", "do", "does", "did", "can", "could", "will", "would", "should", "has", "have",
        )
    }
}
