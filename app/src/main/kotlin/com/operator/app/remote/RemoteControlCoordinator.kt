package com.operator.app.remote

import android.util.Log
import android.view.KeyEvent
import com.operator.core.remote.ButtonEvent
import com.operator.core.remote.RemoteAction
import com.operator.core.remote.RemoteButtonMapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the remote has done lately, for the panel. */
data class RemoteState(
    /** True once any button event has arrived, which is how the user knows a remote is connected. */
    val seen: Boolean = false,
    val lastAction: String? = null,
    val lastKeyCode: Int? = null,
    val presses: Int = 0,
    val awaitingSecondPress: Boolean = false,
    /** The last key and what came of it, for Diagnostics: "126 PLAY, ignored (muted)". Tells a key that was refused from no key at all. */
    val lastButton: String? = null,
)

/** A key as Diagnostics shows it. The names are Android's, without the prefix. */
fun keyName(keyCode: Int): String = "$keyCode " + when (keyCode) {
    KeyEvent.KEYCODE_HEADSETHOOK -> "HEADSETHOOK"
    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "PLAY_PAUSE"
    KeyEvent.KEYCODE_MEDIA_PLAY -> "PLAY"
    KeyEvent.KEYCODE_MEDIA_PAUSE -> "PAUSE"
    KeyEvent.KEYCODE_MEDIA_NEXT -> "NEXT"
    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "PREVIOUS"
    else -> "key"
}

/**
 * Drives Operator from a physical button (Milestone 15).
 *
 * The classification lives in `:core`'s [RemoteButtonMapper] so it can be tested without a device.
 * This class exists for the one thing that needs a coroutine: a single tap cannot be resolved
 * until the double-press window has passed with no second tap, so something has to wait and then
 * ask again.
 *
 * **Foreground only.** Key events reach this through the activity, so a button pressed while
 * Operator is in the background does nothing. Capturing media buttons system-wide needs a
 * MediaSession, which is not built: doing it properly means holding a session that survives the
 * screen going off, and that is worth doing once there is hardware to test it against
 * (risks 10, 54).
 */
class RemoteControlCoordinator(
    private val scope: CoroutineScope,
    private val mapper: RemoteButtonMapper = RemoteButtonMapper(),
    /** Whether Operator is talking right now, which decides what a lone tap means. */
    private val speaking: () -> Boolean = { false },
    /** Muted, or the glasses away: something has to be opened before anything can be asked. */
    private val silenced: () -> Boolean = { false },
    private val onAction: (RemoteAction) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow(RemoteState())
    val state: StateFlow<RemoteState> = _state.asStateFlow()

    private var pendingJob: Job? = null
    private var downAtMillis: Long? = null
    private var downKey: Int? = null

    /** Whether the last press was seen to go down. The end of somebody else's press is not one. */
    private var pressed = false

    /** Call when a button goes down. Returns true when the event was consumed. */
    fun onKeyDown(keyCode: Int): Boolean {
        // One whose end was lost must not make a hold of this one.
        downAtMillis = clock()
        downKey = keyCode
        return true
    }

    /** The system took the press back. */
    fun onKeyCancelled(): Boolean {
        downAtMillis = null
        return true
    }

    /** Call when the button comes back up. Returns true when the event was consumed. */
    fun onKeyUp(keyCode: Int): Boolean {
        // Bluetooth remotes lose events, so an end alone still asks something. It opens nothing.
        // A beginning whose end was lost stays for ever, and the next end of that key, minutes later,
        // would be a press held all that time: enough to unmute. Nobody holds a button that long.
        val whole = downAtMillis?.takeIf { downKey == keyCode && clock() - it <= MAX_PRESS_MILLIS }
        val down = whole ?: clock()
        val both = pressed && whole != null
        pressed = whole != null
        downAtMillis = null
        // Earbuds send these when they are put in, and cars when they connect.
        val sure = pressed && keyCode != KeyEvent.KEYCODE_MEDIA_PLAY && keyCode != KeyEvent.KEYCODE_MEDIA_PAUSE
        val event = ButtonEvent(keyCode, down, clock())

        _state.update { it.copy(seen = true, lastKeyCode = keyCode, presses = it.presses + 1, lastButton = keyName(keyCode) + if (whole == null) ", end only" else "") }

        val immediate = mapper.onPress(event, speaking())
        if (immediate != null) {
            pendingJob?.cancel()
            pendingJob = null
            fire(immediate, if (immediate == RemoteAction.MUTE) both else sure)
            return true
        }

        // A tap that might yet become a double press. Wait exactly as long as the window, then
        // ask the mapper again.
        _state.update { it.copy(awaitingSecondPress = mapper.hasPendingTap(), lastButton = it.lastButton + if (mapper.hasPendingTap()) ", waiting for a second press" else ", nothing") }
        pendingJob?.cancel()
        pendingJob = scope.launch {
            val wait = mapper.millisUntilResolvable(clock()) ?: return@launch
            delay(wait)
            mapper.resolvePending(clock(), speaking())?.let { fire(it, sure) }
            _state.update { it.copy(awaitingSecondPress = false) }
        }
        return true
    }

    /** The key without what was last said of it. */
    private fun String?.key() = this?.substringBefore(", waiting")?.substringBefore(", nothing") ?: "no key"

    /** Drops any half-finished gesture, so a stale tap cannot fire after the screen comes back. */
    fun reset() {
        pendingJob?.cancel()
        pendingJob = null
        downAtMillis = null
        mapper.reset()
        _state.update { it.copy(awaitingSecondPress = false) }
    }

    /** [sure] when it cannot have been anything but the user. Nothing less ends a mute, or turns on the phone's microphone for the glasses'. */
    private fun fire(action: RemoteAction, sure: Boolean) {
        if (!sure && silenced()) return _state.update { it.copy(awaitingSecondPress = false, lastButton = it.lastButton.key() + ", ${action.name} ignored (muted)") }
        Log.i(TAG, "Remote action ${action.name}")
        _state.update { it.copy(lastAction = action.name, awaitingSecondPress = false, lastButton = it.lastButton.key() + ", ${action.name}") }
        onAction(action)
    }

    internal companion object {
        const val TAG = "RemoteControl"

        /** The longest a press can be. Past it, its beginning is taken as lost and its end as an end alone. */
        const val MAX_PRESS_MILLIS = 5_000L
    }
}
