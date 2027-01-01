package com.operator.app.decision

/**
 * How long the user waited, from the end of their sentence to the chime and to the first word.
 * Measured on the phone because that is where the waiting is done: pause detection, transcription
 * and the voice are most of it, and the backend sees none of them.
 */
class ResponseTimes(private val clock: () -> Long = System::currentTimeMillis) {
    enum class Kind(val label: String) { PHONE("on the phone"), PLAIN("not searched"), SEARCHED("searched"), LOOKED("looked"), MEMORY("memory"), FAILED("failed") }

    private class Waiting(val endedAt: Long, val chimeMillis: Long)

    private var waiting: Waiting? = null
    private val firstWords = Kind.entries.associateWith { ArrayDeque<Long>() }

    /** A question whose last word was at [endedAtMillis] has been recognised, and chimed for. */
    @Synchronized
    fun heard(endedAtMillis: Long, continues: Boolean) {
        val now = clock()
        val before = waiting?.takeIf { now - it.endedAt < STALE_MILLIS }
        // With two being answered there is no telling which one the next words are for.
        waiting = if (before != null && !continues) null else Waiting(endedAtMillis, now - endedAtMillis)
    }

    /** It will not be answered. */
    @Synchronized
    fun dropped() { waiting = null }

    /** The first word is out. What to show and log, or null when it answers nothing that was timed. */
    @Synchronized
    fun spoke(kind: Kind): String? {
        val w = waiting ?: return null
        waiting = null
        val took = clock() - w.endedAt
        if (took !in 0..STALE_MILLIS) return null
        val all = firstWords.getValue(kind)
        all.addLast(took)
        if (all.size > KEPT) all.removeFirst()
        val most = all.sorted()[(all.size * 4 + 4) / 5 - 1]
        return "chime ${w.chimeMillis} ms · first word $took ms · ${kind.label}: 80% within $most ms of ${all.size}"
    }

    private companion object {
        const val STALE_MILLIS = 30_000L
        const val KEPT = 40
    }
}
