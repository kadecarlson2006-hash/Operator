package com.operator.app.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What happens when Operator may no longer hear and speak, and when it may again.
 *
 * It is quiet at once, always. Forgetting the conversation waits a moment when it was only the glasses:
 * Android can drop their voice link and bring it back while they are on the user's face. What was
 * being asked or answered then goes on afterwards, and is not lost without a sound.
 */
class Pausing(
    private val scope: CoroutineScope,
    /** No microphone and no voice from now. What was already heard is kept when it is only [briefly]. */
    private val quiet: (briefly: Boolean) -> Unit,
    private val forget: () -> Unit,
    /** [cut]: a voice was cut off a moment ago, and the user does not know how it ended. */
    private val resume: (cut: Boolean) -> Unit,
    private val talking: () -> Boolean = { false },
    private val graceMillis: Long = GRACE_MILLIS,
) {
    private var forgetting: Job? = null
    private var cut = false
    private val _holding = MutableStateFlow(false)

    /** In the moment in which the glasses may yet be back. */
    val holding: StateFlow<Boolean> = _holding.asStateFlow()

    @Synchronized
    fun stop(onlyGlasses: Boolean) {
        cut = onlyGlasses && (talking() || _holding.value && cut)
        quiet(onlyGlasses)
        forgetting?.cancel()
        forgetting = null
        _holding.value = onlyGlasses
        if (onlyGlasses) forgetting = scope.launch { delay(graceMillis); drop() } else drop()
    }

    @Synchronized
    fun go() {
        forgetting?.cancel()
        forgetting = null
        resume(cut)
        cut = false
        _holding.value = false
    }

    @Synchronized
    private fun drop() {
        cut = false
        forget()
        _holding.value = false
    }

    private companion object { const val GRACE_MILLIS = 700L }
}

/** How a timer or reminder that is due reaches the user. */
enum class Telling {
    /** Shown, and said once Operator may speak again. */ LATER,
    /** The same, with a tone now. */ TONE_NOW,
    /** Shown only: a room has no business hearing it from the phone's own speaker. */ SHOW,
    SAY;

    companion object {
        fun of(onCall: Boolean, muted: Boolean, glassesAway: Boolean, worn: Boolean): Telling = when {
            onCall -> LATER
            muted -> TONE_NOW
            glassesAway -> LATER
            worn -> SAY
            else -> SHOW
        }
    }
}
