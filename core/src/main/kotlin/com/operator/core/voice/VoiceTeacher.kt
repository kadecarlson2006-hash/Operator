package com.operator.core.voice

import com.operator.core.audio.PcmClip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where teaching a voice has got to. */
sealed interface Teaching {
    data object Idle : Teaching

    /** Waiting for [of] things to be said, [heard] of them so far. */
    data class Hearing(val name: String, val heard: Int, val of: Int) : Teaching

    data class Learned(val name: String) : Teaching

    /** Nothing was kept. [why] is for the screen. */
    data class Failed(val why: String) : Teaching
}

/**
 * Learns one voice, when the owner asks and for as long as they are asking (R-60).
 *
 * While it is [Teaching.Hearing], what is said belongs to the lesson: [take] uses the clip and
 * answers true, and the caller must then keep that clip on the phone. At every other time it
 * touches nothing, so nothing is ever learned in the background.
 */
class VoiceTeacher(
    private val embedder: () -> VoiceEmbedder?,
    private val prints: VoicePrints,
    /** Called when what is known has changed, to keep it. */
    private val changed: () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow<Teaching>(Teaching.Idle)
    val state: StateFlow<Teaching> = _state.asStateFlow()

    private val samples = ArrayList<FloatArray>()
    private var other: String? = null
    private var began = 0L

    /**
     * Begins a lesson: the owner's own voice, or [who]'s. False, and nothing begun, when this
     * phone cannot tell voices apart or [who] is not a name a line can be shown under.
     */
    @Synchronized
    fun begin(who: String? = null): Boolean {
        samples.clear()
        if (who != null && VoicePrints.nameOf(who) == null) {
            _state.value = Teaching.Failed(BAD_NAME)
            return false
        }
        if (embedder() == null) {
            _state.value = Teaching.Failed(CANNOT)
            return false
        }
        other = who?.let(VoicePrints::nameOf)
        began = clock()
        _state.value = Teaching.Hearing(other ?: VoicePrints.OWNER, 0, NEEDED)
        return true
    }

    /** Stops, and keeps nothing of what was heard for it. */
    @Synchronized
    fun cancel() {
        samples.clear()
        _state.value = Teaching.Idle
    }

    /**
     * Ends a lesson that has run out of time, keeping nothing. For a timer: without it the lesson
     * would end only when the next thing was said, with the screen still showing it.
     */
    @Synchronized
    fun expire() {
        if (_state.value is Teaching.Hearing && clock() - began > GIVE_UP_MILLIS) {
            samples.clear()
            _state.value = Teaching.Failed(TOO_LONG)
        }
    }

    /** True when [clip] was said during a lesson, whether or not it was any use. It must not leave the phone. */
    @Synchronized
    fun take(clip: PcmClip): Boolean {
        val hearing = _state.value as? Teaching.Hearing ?: return false
        if (clock() - began > GIVE_UP_MILLIS) {
            // The screen still said a lesson was on and that nothing is sent, so this one is kept too.
            samples.clear()
            _state.value = Teaching.Failed(TOO_LONG)
            return true
        }
        val sample = runCatching { embedder()?.embed(clip) }.getOrNull() ?: return true
        samples += sample
        if (samples.size < NEEDED) {
            _state.value = hearing.copy(heard = samples.size)
            return true
        }
        val taught = other?.let { prints.teach(it, samples) } ?: prints.teachOwner(samples)
        samples.clear()
        _state.value = when (taught) {
            Taught.Kept -> Teaching.Learned(hearing.name)
            Taught.NotOneVoice -> Teaching.Failed(NOT_ONE_VOICE)
            is Taught.TooLike -> Teaching.Failed(if (taught.name == VoicePrints.OWNER) "That sounds like your own voice." else "That sounds like ${taught.name}, whose voice is already known.")
            Taught.Full -> Teaching.Failed(FULL)
            Taught.BadName -> Teaching.Failed(BAD_NAME)
        }
        if (taught == Taught.Kept) changed()
        return true
    }

    @Synchronized
    fun forget(who: String): Boolean = prints.forget(who).also { if (it) changed() }

    @Synchronized
    fun forgetAll() {
        if (prints.names().isEmpty()) return
        prints.forgetAll()
        changed()
    }

    companion object {
        const val NEEDED = VoicePrints.SAMPLES
        const val BAD_NAME = "That isn't a name a voice can be kept under."
        const val FULL = "That's as many voices as can be kept. Forget one first."
        const val GIVE_UP_MILLIS = 120_000L
        const val TOO_LONG = "The lesson ran out of time. Nothing was kept."
        const val CANNOT = "This phone can't tell voices apart."
        const val NOT_ONE_VOICE = "Those didn't sound like one voice. Try again somewhere quieter."

        /** Long enough to tell a voice by, ordinary to say, and without Operator's name in them. */
        val SENTENCES = listOf(
            "The quick brown fox jumps over the lazy dog by the river.",
            "I would like a cup of coffee and the morning paper, please.",
            "Tomorrow we are driving out to the lake if the weather holds.",
        )
    }
}
