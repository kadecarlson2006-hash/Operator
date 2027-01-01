package com.operator.app.tools

import com.operator.core.tools.LocalRequest.Kind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [line] is what will be said when it is due. */
data class Reminder(val atMillis: Long, val line: String, val kind: Kind = Kind.REMINDER)

/**
 * Timers and reminders, kept so that closing the app does not lose them.
 *
 * Two clocks watch each one. The coroutine is exact while the phone is awake, and [wake] asks
 * Android to start the app for it when it is not.
 */
class Reminders(
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    load: () -> String?,
    private val save: (String?) -> Unit,
    /** Asks to be woken at this time, or never. */
    private val wake: (Long?) -> Unit = {},
    /** Gets a line ready to be said, so that saying it needs no network. */
    private val prepare: (String) -> Unit = {},
    /** That line will not be needed again. */
    private val release: (String) -> Unit = {},
    /** Tells the user. False when it reached them in no way, and it is kept until [check] is called again. */
    private val announce: suspend (Reminder) -> Boolean,
) {
    private val waiting = ArrayList<Reminder>()
    private var timer: Job? = null

    init {
        load()?.lines()?.mapNotNullTo(waiting) { line ->
            val parts = line.split('\t', limit = 3)
            parts.getOrNull(0)?.toLongOrNull()?.takeIf { parts.size == 3 }?.let { at -> Reminder(at, parts[2], Kind.entries.firstOrNull { it.name.equals(parts[1], ignoreCase = true) } ?: Kind.REMINDER) }
        }
        waiting.forEach { prepare(it.line) }
        // What is overdue waits for check(): while this is being made, there may be nothing yet to say it with.
        if (waiting.isNotEmpty()) arm()
    }

    fun all(): List<Reminder> = waiting.sortedBy { it.atMillis }

    fun add(reminder: Reminder) {
        val one = reminder.copy(line = reminder.line.replace(Regex("""\s+"""), " "))
        // Said at the same minute in the same words, it is the same one.
        if (one in waiting) return
        waiting += one
        prepare(one.line)
        changed()
    }

    fun remove(reminder: Reminder): Boolean = waiting.remove(reminder).also { if (it) { done(reminder); changed() } }

    /** Two may have the same words, and the recording of them is shared. */
    private fun done(reminder: Reminder) { if (waiting.none { it.line == reminder.line }) release(reminder.line) }

    private var saying: Job? = null

    /** Says whatever is due. Gives back what is being said, if anything is. */
    fun check(): Job? {
        val now = clock()
        val due = all().filter { it.atMillis <= now }
        waiting.removeAll(due)
        // Written down only once said: if the app dies in between, it is said again and not lost.
        if (due.isNotEmpty()) saying = scope.launch {
            due.forEachIndexed { i, it ->
                val told = try { announce(it) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
                if (!told) waiting += it else if (due.drop(i + 1).none { next -> next.line == it.line }) done(it)
            }
            changed()
        }
        arm()
        return saying
    }

    private fun changed() {
        save(waiting.joinToString("\n") { "${it.atMillis}\t${if (it.kind == Kind.REMINDER) "" else it.kind.name.lowercase()}\t${it.line}" }.ifEmpty { null })
        arm()
    }

    private fun arm() {
        timer?.cancel()
        val now = clock()
        // One already due was refused, and is waiting for check() and not for a time.
        val next = waiting.map { it.atMillis }.filter { it > now }.minOrNull()
        wake(next)
        timer = next?.let { at -> scope.launch { delay(at - now); check() } }
    }
}
