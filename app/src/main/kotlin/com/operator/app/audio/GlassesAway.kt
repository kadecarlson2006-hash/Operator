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
    private var worn = false
    private val _away = MutableStateFlow(false)
    val away: StateFlow<Boolean> = _away.asStateFlow()

    /** [wornNow] is whether Operator would now listen and speak through something on the user's head. */
    @Synchronized
    fun update(inSession: Boolean, wornNow: Boolean) {
        when {
            !inSession -> { worn = false; _away.value = false }
            wornNow -> { worn = true; _away.value = false }
            worn -> _away.value = true
        }
    }

    /** With the phone, then. Until the glasses have been back and left again. */
    @Synchronized
    fun carryOn() { worn = false; _away.value = false }
}
