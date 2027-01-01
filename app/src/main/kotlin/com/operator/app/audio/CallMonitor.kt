package com.operator.app.audio

import android.content.Context
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioRecordingConfiguration
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import java.util.Collections
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the user is on a call, so that Operator can keep out of it: the other person has not
 * agreed to be heard, and nobody wants a third voice on the line.
 *
 * Asks for no phone permission. A call through the phone network, and one that is ringing, show in
 * the audio mode. A call in an app shows as that app recording the way calls are recorded. That
 * an app's call is always visible in this way on this phone is UNKNOWN TO VERIFY.
 */
class CallMonitor(context: Context, private val log: (String) -> Unit) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val executor = ContextCompat.getMainExecutor(context)
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    private val _micTaken = MutableStateFlow(false)

    /**
     * Another app has the microphone. Android then goes on giving Operator sound, all of it silence, and only says so here (F-290).
     * That it says so when Meta AI takes the glasses' microphone is UNKNOWN TO VERIFY.
     */
    val micTaken: StateFlow<Boolean> = _micTaken.asStateFlow()

    private val recordings = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: List<AudioRecordingConfiguration>) = refresh(configs)
    }

    fun start() {
        audioManager.addOnModeChangedListener(executor) { refresh(audioManager.activeRecordingConfigurations) }
        audioManager.registerAudioRecordingCallback(recordings, null)
        refresh(audioManager.activeRecordingConfigurations)
    }

    private fun refresh(configs: List<AudioRecordingConfiguration>) {
        val taken = taken(configs.map { it.clientAudioSessionId to it.isClientSilenced }, OwnRecordings.sessions())
        if (taken != _micTaken.value) {
            log(if (taken) "Another app has the microphone" else "The microphone is Operator's again")
            _micTaken.value = taken
        }
        val now = onCall(audioManager.mode, configs.map { it.clientAudioSource to it.clientAudioSessionId }, OwnRecordings.sessions())
        if (now == _active.value) return
        log(if (now) "On a call: Operator is out of it" else "Call over")
        _active.value = now
    }

    companion object {
        /** [recordings] are the session of everything recording now, and whether Android is giving it silence. */
        fun taken(recordings: List<Pair<Int, Boolean>>, own: Set<Int>): Boolean =
            recordings.filter { it.first in own }.let { mine -> mine.isNotEmpty() && mine.all { it.second } }

        /** [recordings] are the source and session of everything recording now, Operator's [own] included. */
        fun onCall(mode: Int, recordings: List<Pair<Int, Int>>, own: Set<Int>): Boolean =
            mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_RINGTONE || mode == AudioManager.MODE_CALL_SCREENING ||
                recordings.any { (source, session) -> source == MediaRecorder.AudioSource.VOICE_COMMUNICATION && session !in own }
    }
}

/** What Operator itself is recording with, which looks like a call when it is through the glasses. */
internal object OwnRecordings {
    private val ids = Collections.synchronizedSet(LinkedHashSet<Int>())

    fun add(record: AudioRecord) {
        // Kept for a while after it ends, because the end is reported late.
        synchronized(ids) { ids += record.audioSessionId; while (ids.size > REMEMBERED) ids.remove(ids.first()) }
    }

    fun sessions(): Set<Int> = synchronized(ids) { ids.toSet() }

    private const val REMEMBERED = 50
}
