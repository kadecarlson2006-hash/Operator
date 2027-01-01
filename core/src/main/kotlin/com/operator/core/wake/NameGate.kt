package com.operator.core.wake

import com.operator.core.audio.PcmClip

/** Listens for Operator's name in a clip, on the phone. */
fun interface NameSpotter {
    fun hears(clip: PcmClip): Boolean
}

/** What becomes of an utterance. */
enum class Admission(val sent: Boolean) {
    /** Not for Operator. It stays on the phone. */
    KEEP(false),
    SEND(true),

    /** Sent only because the user lets Operator listen to the room. First to go when money is short. */
    OVERHEARD(true),

    /** Sent, and the phone heard the name in it, whatever the transcript makes of the name. */
    SEND_NAMED(true),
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
    @Volatile private var openUntil = Long.MIN_VALUE

    /** True when speech stays on the phone unless it is meant for Operator. */
    val guarding: Boolean get() = spotter != null && !hearsEverything()

    /** Whether the next thing said is expected to be for Operator. */
    fun expecting(atMillis: Long): Boolean = atMillis <= openUntil || attentive(atMillis)

    fun admit(clip: PcmClip, startedAtMillis: Long, endedAtMillis: Long): Admission = when {
        spotter?.hears(clip) == true -> {
            openUntil = endedAtMillis + attentionMillis
            Admission.SEND_NAMED
        }
        spotter == null || expecting(startedAtMillis) -> Admission.SEND
        hearsEverything() -> Admission.OVERHEARD
        else -> Admission.KEEP
    }

    /** Whether a sound about to be thrown away as noise should be kept after all. */
    fun spares(clip: PcmClip, atMillis: Long): Boolean = expecting(atMillis) || spotter?.hears(clip) == true
}
