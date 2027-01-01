package com.operator.app.tools

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [line] is what will be said when it is due. */
data class Reminder(val atMillis: Long, val line: String, val isTimer: Boolean = false)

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
    /** Says it. False when nothing may be said now, and it is kept until [check] is called again. */
    private val announce: suspend (String) -> Boolean,
) {
    private val waiting = ArrayList<Reminder>()
    private var timer: Job? = null

    init {
        load()?.lines()?.mapNotNullTo(waiting) { line ->
            val parts = line.split('\t', limit = 3)
            parts.getOrNull(0)?.toLongOrNull()?.takeIf { parts.size == 3 }?.let { Reminder(it, parts[2], parts[1] == TIMER) }
        }
        waiting.forEach { prepare(it.line) }
        if (waiting.isNotEmpty()) check()
    }

    fun all(): List<Reminder> = waiting.sortedBy { it.atMillis }

    fun add(reminder: Reminder) {
        val one = reminder.copy(line = reminder.line.replace(Regex("""\s+"""), " "))
        waiting += one
        prepare(one.line)
        changed()
    }

    fun remove(reminder: Reminder): Boolean = waiting.remove(reminder).also { if (it) changed() }

    fun cancelAll(): Int = waiting.size.also { waiting.clear(); changed() }

    private var saying: Job? = null

    /** Says whatever is due. Gives back what is being said, if anything is. */
    fun check(): Job? {
        val now = clock()
        val due = all().filter { it.atMillis <= now }
        waiting.removeAll(due)
        // Written down only once said: if the app dies in between, it is said again and not lost.
        if (due.isNotEmpty()) saying = scope.launch {
            due.forEach { if (!announce(it.line)) waiting += it }
            changed()
        }
        arm()
        return saying
    }

    private fun changed() {
        save(waiting.joinToString("\n") { "${it.atMillis}\t${if (it.isTimer) TIMER else ""}\t${it.line}" }.ifEmpty { null })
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

    private companion object { const val TIMER = "timer" }
}
