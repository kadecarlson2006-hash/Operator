package com.operator.core.wake

import com.operator.core.audio.PcmClip

/** Listens for Operator's name in a clip, on the phone. */
fun interface NameSpotter {
    fun hears(clip: PcmClip): Boolean

    /** Listens to one utterance while it is being said. Null when this one can only judge a finished clip. */
    fun follow(sampleRateHz: Int): NameFollower? = null
}

/** One utterance, as it is being said. Used from one thread at a time. */
interface NameFollower {
    /** True once the name has been said. */
    fun hears(samples: ShortArray): Boolean
    fun release()
}

/**
 * When to answer the name with a chime (F-092).
 *
 * At once if the user stops after it, and not at all if they carry straight on into the question:
 * the microphone is open, and a chime over somebody's words is worse than none.
 */
class NameChime(
    private val pauseFrames: Int,
    private val wordFrames: Int,
    /** More speech than this before the name, and it ends a question rather than opening one: "What's the weather, Operator?" */
    private val leadFrames: Int = Int.MAX_VALUE,
) {
    private var heard = false
    private var done = false
    private var quiet = 0
    private var loudSince = 0
    private var loudBefore = 0

    /** True for the one frame on which to chime. */
    fun due(heardYet: Boolean, loud: Boolean): Boolean {
        quiet = if (loud) 0 else quiet + 1
        if (loud && !heardYet) loudBefore++
        if (heardYet && heard && loud) loudSince++
        heard = heardYet
        if (!heard || done) return false
        // The model reports a name a little late, so a stray frame or two may still be the name itself.
        if (loudSince > wordFrames || loudBefore > leadFrames) done = true
        else if (quiet >= pauseFrames) { done = true; return true }
        return false
    }
}

/** What becomes of an utterance. */
enum class Admission(val sent: Boolean) {
    /** Not for Operator. It stays on the phone. */
    KEEP(false),
    SEND(true),

    /** Sent only because the user lets Operator listen to the room. First to go when money is short. */
    OVERHEARD(true),

    /**
     * A short one sent although the money for the room is used up, in case the phone missed its name
     * in it. A few an hour. Nobody is told if it fails.
     */
    NAME_CHECK(true),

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
    private val spotterNow: () -> NameSpotter?,
    private val hearsEverything: () -> Boolean,
    /** Whether something said at this time could still be a reply to Operator. */
    private val attentive: (Long) -> Boolean,
    private val attentionMillis: Long = 8_000,
) {
    constructor(spotter: NameSpotter?, hearsEverything: () -> Boolean, attentive: (Long) -> Boolean) : this({ spotter }, hearsEverything, attentive)

    /** Asked for only when needed: it may still be loading, and then whoever asks waits for it. */
    private val spotter: NameSpotter? get() = spotterNow()

    /** Until when the room is not sent because there was no money for it, and how many may still be checked. */
    @Volatile private var roomClosedUntil = Long.MIN_VALUE
    @Volatile private var checksLeft = 0

    /**
     * Something overheard was refused for lack of money. The room then stays on the phone, and is
     * tried again after an hour, by when it may be another day or another limit.
     */
    fun roomRefused(atMillis: Long) {
        if (atMillis < roomClosedUntil) return
        roomClosedUntil = atMillis + ROOM_CLOSED_MILLIS
        checksLeft = CHECKS
    }

    @Volatile private var openUntil = Long.MIN_VALUE

    /** True when speech stays on the phone unless it is meant for Operator. */
    val guarding: Boolean get() = spotter != null && !hearsEverything()

    /** Whether the next thing said is expected to be for Operator. */
    fun expecting(atMillis: Long): Boolean = atMillis <= openUntil || attentive(atMillis)

    /** [named] when the name was already heard in it as it was said. */
    fun admit(clip: PcmClip, startedAtMillis: Long, endedAtMillis: Long, named: Boolean = false): Admission = when {
        named || spotter?.hears(clip) == true -> {
            openUntil = endedAtMillis + attentionMillis
            Admission.SEND_NAMED
        }
        // Twenty seconds without a break is a loud room, and not a question, though it began when one was expected.
        spotter == null || expecting(startedAtMillis) && clip.durationMillis < ROOM_MILLIS -> Admission.SEND
        !hearsEverything() -> Admission.KEEP
        endedAtMillis >= roomClosedUntil -> Admission.OVERHEARD
        checksLeft > 0 && clip.durationMillis <= CHECK_MILLIS -> Admission.NAME_CHECK.also { checksLeft-- }
        else -> Admission.KEEP
    }

    private companion object {
        const val ROOM_CLOSED_MILLIS = 3_600_000L
        const val CHECKS = 10
        const val ROOM_MILLIS = 19_500L
        /** "Hey Operator, what's the weather" fits. A conversation does not. */
        const val CHECK_MILLIS = 4_000L
    }

    /** Whether a sound about to be thrown away as noise should be kept after all. */
    fun spares(clip: PcmClip, atMillis: Long): Boolean = expecting(atMillis) || spotter?.hears(clip) == true
}
