package com.operator.core.wake

import com.operator.core.audio.PcmClip

/** Listens for Operator's name in a clip, on the phone. */
fun interface NameSpotter {
    fun hears(clip: PcmClip): Boolean
}

/**
 * Decides which utterances may leave the phone (ADR-056).
 *
 * Until this existed everything said near the user was sent to be written down, only to find out
 * whether it had Operator's name in it. Now an utterance is sent when the name is heard in it, when
 * Operator has just been spoken to or has just answered, or when the user has switched on Active
 * Operator, which cannot work without hearing the room.
 *
 * Follows the sound rather than the transcript: the question after a bare "Hey Operator" is often
 * finished before the name itself has come back written down.
 */
class NameGate(
    /** Null when the phone cannot run one. Everything is then sent, as before, or the name would do nothing. */
    private val spotter: NameSpotter?,
    private val hearsEverything: () -> Boolean,
    /** Whether something said at this time could still be a reply to Operator. */
    private val attentive: (Long) -> Boolean,
    private val attentionMillis: Long = 8_000,
) {
    private var openUntil = Long.MIN_VALUE

    /** True when speech stays on the phone unless it is meant for Operator. */
    val guarding: Boolean get() = spotter != null && !hearsEverything()

    fun admits(clip: PcmClip, startedAtMillis: Long, endedAtMillis: Long): Boolean {
        if (spotter == null || hearsEverything()) return true
        if (spotter.hears(clip)) {
            openUntil = endedAtMillis + attentionMillis
            return true
        }
        return startedAtMillis <= openUntil || attentive(startedAtMillis)
    }
}
