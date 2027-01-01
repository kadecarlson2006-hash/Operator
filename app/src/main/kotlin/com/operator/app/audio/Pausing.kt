package com.operator.app.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What happens when Operator may no longer hear and speak, and when it may again.
 *
 * It is quiet at once, always. Forgetting the conversation waits a moment when it was only the glasses:
 * Android can drop their voice link and bring it back while they are on the user's face.
 */
class Pausing(
    private val scope: CoroutineScope,
    private val quiet: () -> Unit,
    private val forget: () -> Unit,
    private val resume: () -> Unit,
    private val graceMillis: Long = GRACE_MILLIS,
) {
    private var forgetting: Job? = null

    @Synchronized
    fun stop(onlyGlasses: Boolean) {
        quiet()
        forgetting?.cancel()
        forgetting = null
        if (onlyGlasses) forgetting = scope.launch { delay(graceMillis); forget() } else forget()
    }

    @Synchronized
    fun go() {
        forgetting?.cancel()
        forgetting = null
        resume()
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
