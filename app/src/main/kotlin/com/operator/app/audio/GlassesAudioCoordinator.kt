package com.operator.app.audio

import com.operator.app.backend.SpeakingSession
import com.operator.app.transcription.ListeningSession
import com.operator.core.audio.RouteSelection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Owns the listening session, and the half-duplex boundary inside it.
 *
 * The session is what the user asked for, and it lasts until they end it. The microphone is only
 * what is happening this moment: closed while Operator speaks, while muted, or while a headset is
 * away. Everything that shows or restores listening goes by [session]. Going by the microphone made
 * the button read START while Operator was speaking, and one dropped link end listening for good.
 *
 * Capture pauses for speech because Bluetooth communication routes are shared, and because
 * Operator would otherwise transcribe its own voice.
 */
class GlassesAudioCoordinator(
    private val listening: ListeningSession,
    private val speaking: SpeakingSession,
    private val scope: CoroutineScope,
    private val selectionSupplier: () -> RouteSelection,
    private val audioAllowed: () -> Boolean,
    /** Not now, but soon and by itself: on a call. */
    private val waiting: () -> Boolean = { false },
    /** The user ended the session. Whatever else is being said or worked out ends with it. */
    private val onEnded: () -> Unit = {},
) {
    private val _session = MutableStateFlow(false)

    /** True from START to STOP, whatever the microphone is doing. */
    val session: StateFlow<Boolean> = _session.asStateFlow()

    private var resumeJob: Job? = null

    /** What was being said when the glasses dropped out a moment ago. */
    private var cutOff: String? = null
    /** Said again once already. Each time is paid for, and glasses that keep dropping out would have it begin for ever. */
    private var saidAgain: String? = null
    val willSayAgain: Boolean @Synchronized get() = cutOff != null

    /** Begins a session. False when Operator is muted or off. During a call it begins without the microphone, which [unmute] opens after it. */
    @Synchronized
    fun startListening(): Boolean {
        if (!audioAllowed() && !waiting()) return false
        _session.value = true
        openMicrophone()
        return true
    }

    /** Ends the session, and with it the voice: afterwards there is no control left that could. */
    @Synchronized
    fun stopListening() {
        val was = _session.value
        _session.value = false
        cutOff = null
        resumeJob?.cancel()
        listening.stop()
        if (!was) return
        speaking.cancel()
        onEnded()
    }

    @Synchronized
    fun speak(text: String): Boolean {
        if (!audioAllowed() || speaking.state.value.busy) return false
        cutOff = null
        if (text != saidAgain) saidAgain = null
        // Paused, not stopped: a question asked over the last answer has been heard and must arrive.
        listening.pause()
        val started = speaking.speak(text)
        openMicrophone()
        return started
    }

    @Synchronized
    fun stopSpeaking() {
        cutOff = null
        speaking.cancel()
    }

    /** The user has gone on to something else: what was cut off stays unsaid. */
    @Synchronized
    fun sayNoMore() { cutOff = null }

    /** From the beginning, what [hold] cut off. False when that was nothing, or it cannot be said. */
    @Synchronized
    fun sayAgain(): Boolean {
        val text = cutOff ?: return false
        cutOff = null
        saidAgain = text
        return speak(text)
    }

    /** Closes the microphone and the voice at once. The session survives, for [unmute]. */
    @Synchronized
    fun mute() {
        resumeJob?.cancel()
        cutOff = null
        listening.stop()
        speaking.cancel()
    }

    /** [mute], for a moment: what has been heard is still on its way, and is not thrown away. */
    @Synchronized
    fun hold() {
        resumeJob?.cancel()
        listening.pause()
        speaking.state.value.takeIf { it.busy && !it.cancelled }?.text?.let { cutOff = it.takeIf { text -> text != saidAgain } }
        speaking.cancel()
    }

    @Synchronized
    fun unmute() = openMicrophone()

    /** The headset changed, or the microphone was lost: open it again wherever it should be now. */
    @Synchronized
    fun reopen() {
        if (!_session.value || speaking.state.value.busy) return
        listening.pause()
        openMicrophone()
    }

    /** Opens the microphone if there is a session to open it for, once Operator has stopped speaking. */
    private fun openMicrophone() {
        resumeJob?.cancel()
        if (!_session.value || !audioAllowed()) return
        if (!speaking.state.value.busy) {
            listening.start(selectionSupplier())
            return
        }
        resumeJob = scope.launch {
            speaking.state.first { !it.busy }
            synchronized(this@GlassesAudioCoordinator) {
                if (_session.value && audioAllowed()) listening.start(selectionSupplier())
            }
        }
    }
}
