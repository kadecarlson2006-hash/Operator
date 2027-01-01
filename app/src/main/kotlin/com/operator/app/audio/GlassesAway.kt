package com.operator.app.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The glasses went away while Operator was listening through them (F-230).
 *
 * Going on with the phone would mean listening from a pocket and answering out loud to the room. So
 * it waits, until they are back or the user says to carry on with the phone.
 */
class GlassesAway {
    private var using: String? = null
    private val _away = MutableStateFlow(false)
    val away: StateFlow<Boolean> = _away.asStateFlow()

    /**
     * [worn] names what on the user's head is now listened through, or null. [otherChosen] when the user has
     * picked something else, and [present] is every headset there is: leaving one that is still there is a
     * choice, and not a loss.
     */
    @Synchronized
    fun update(inSession: Boolean, worn: String?, otherChosen: Boolean = false, present: Set<String> = emptySet()) {
        when {
            worn != null && inSession -> { using = worn; _away.value = false }
            !inSession || otherChosen || using in present -> carryOn()
            using != null -> _away.value = true
        }
    }

    /** With the phone, then. Until the glasses have been back and left again. */
    @Synchronized
    fun carryOn() { using = null; _away.value = false }
}
