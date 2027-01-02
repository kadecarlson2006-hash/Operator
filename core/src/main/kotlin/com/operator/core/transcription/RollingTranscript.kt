package com.operator.core.transcription

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Who said a line. Operator cannot tell people apart: the transcription provider returns text,
 * not diarisation, so anything captured from the room is [UNKNOWN]. Claiming otherwise would be
 * inventing a capability the system does not have.
 */
enum class Speaker(val label: String) {
    /** Someone in the room. Which person is not known. */
    UNKNOWN("Someone"),

    /** Operator's own spoken reply, which it does know it produced. */
    OPERATOR("Operator"),
}

/**
 * One heard utterance.
 *
 * [toString] deliberately omits the text. These objects pass through logging-adjacent code, and
 * the project rule is that transcript logging is off by default; a stray `Log.d(TAG, "$entry")`
 * should not be able to spill what was said in the room.
 */
data class TranscriptEntry(
    val text: String,
    val atMillis: Long,
    val speaker: Speaker = Speaker.UNKNOWN,
    /** When the speaker began. Transcripts arrive seconds after the words, and timing is judged on the words. */
    val startedAtMillis: Long = atMillis,
    /** Increases with every line, so a reader of the window can tell which lines it has not seen. */
    val seq: Long = 0,
    /** The phone itself heard Operator's name in this, even if the transcript spells it as something else. */
    val named: Boolean = false,
    /**
     * Whose voice the phone took this for, when it is one it was taught (R-60). A guess, for the
     * phone's own screen: [speaker] is what travels, and a voice never stands in for the name.
     */
    val voice: String? = null,
) {
    /** What to show beside the line. */
    val shownAs: String get() = voice ?: speaker.label

    override fun toString(): String = "TranscriptEntry($speaker, ${text.length} chars, at=$atMillis)"
}

/**
 * The last few minutes of conversation, in memory only (Milestone 11).
 *
 * The brief allows a rolling buffer and forbids a permanent record, so this is bounded twice —
 * by age and by entry count — and pruned on read as well as on write. Pruning only on write
 * would let a transcript from hours ago sit in the buffer and reach a prompt simply because
 * nothing new had been heard since.
 *
 * Nothing here is written to disk. [clear] exists so the user can drop the window at any moment,
 * and dropping it is immediate rather than a flag checked later.
 */
class RollingTranscript(
    private val windowMillis: Long = 60_000,
    private val maxEntries: Int = 60,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    init {
        require(windowMillis > 0) { "windowMillis must be > 0" }
        require(maxEntries > 0) { "maxEntries must be > 0" }
    }

    private val lock = ReentrantLock()
    private val entries = ArrayDeque<TranscriptEntry>()
    private var lastSeq = 0L

    private class Exchange(val lines: List<String>, val atMillis: Long, val forUser: Boolean)
    private val exchanges = ArrayDeque<Exchange>()

    /**
     * Keeps a question and its answer for longer than the room, so that "and tomorrow?" still means
     * something after a few minutes. Only what passed between the user and Operator; in memory only.
     */
    fun keepExchange(question: String, answer: String, forUser: Boolean = false) = lock.withLock {
        exchanges.addLast(Exchange(listOf("${Speaker.UNKNOWN.label}: $question", "${Speaker.OPERATOR.label}: $answer"), clock(), forUser))
        while (exchanges.size > MAX_EXCHANGES) exchanges.removeFirst()
    }

    /** Those of the last ten minutes, oldest first. Without [named], not what was only for whoever used the name, such as a memory. */
    fun conversation(named: Boolean = true): List<String> = lock.withLock {
        while (exchanges.isNotEmpty() && exchanges.first().atMillis < clock() - EXCHANGE_MILLIS) exchanges.removeFirst()
        exchanges.filter { named || !it.forUser }.flatMap { it.lines }
    }

    /** The [TranscriptEntry.seq] of the newest line ever added, whether or not it is still held. */
    val latestSeq: Long get() = lock.withLock { lastSeq }

    private val _state = MutableStateFlow<List<TranscriptEntry>>(emptyList())

    /** The live window, for the UI. Already pruned. */
    val state: StateFlow<List<TranscriptEntry>> = _state.asStateFlow()

    /** Adds a heard line. Blank text is ignored: an empty transcript is not a turn. */
    fun add(text: String, speaker: Speaker = Speaker.UNKNOWN, atMillis: Long = clock(), startedAtMillis: Long = atMillis, named: Boolean = false, voice: String? = null) {
        if (text.isBlank()) return
        lock.withLock {
            entries.addLast(TranscriptEntry(text.trim(), atMillis, speaker, startedAtMillis, ++lastSeq, named, voice))
            prune()
            publish()
        }
    }

    /** The current window, oldest first. */
    fun entries(): List<TranscriptEntry> = lock.withLock {
        prune()
        publish()
        entries.toList()
    }

    /**
     * The window rendered for a prompt, or null when there is nothing to say. Null rather than an
     * empty string so the context assembler omits the section entirely (ADR-028's rule that an
     * absent section is absent, not an empty heading).
     */
    fun render(): String? {
        val lines = entries()
        if (lines.isEmpty()) return null
        return lines.joinToString("\n") { "${it.speaker.label}: ${it.text}" }
    }

    /** Drops everything immediately. */
    fun clear() = lock.withLock {
        entries.clear()
        exchanges.clear()
        publish()
    }

    /** Milliseconds between the oldest and newest retained lines, or 0 when fewer than two. */
    fun spanMillis(): Long = lock.withLock {
        prune()
        if (entries.size < 2) 0 else entries.last().atMillis - entries.first().atMillis
    }

    val size: Int get() = entries().size

    /** Caller already holds the lock. */
    private fun prune() {
        val cutoff = clock() - windowMillis
        while (entries.isNotEmpty() && entries.first().atMillis < cutoff) entries.removeFirst()
        while (entries.size > maxEntries) entries.removeFirst()
    }

    /** Caller already holds the lock. */
    private fun publish() {
        _state.value = entries.toList()
    }

    private companion object {
        const val MAX_EXCHANGES = 4
        const val EXCHANGE_MILLIS = 10 * 60_000L
    }
}
