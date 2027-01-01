package com.operator.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.operator.core.audio.AudioRoute
import com.operator.core.audio.AudioRouteKind
import com.operator.core.diagnostics.RouteEventLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Snapshot of what Android currently offers as capture sources and playback sinks. */
data class AudioRoutes(
    val inputs: List<AudioRoute> = emptyList(),
    val outputs: List<AudioRoute> = emptyList(),
    /** Sinks eligible for `AudioManager.setCommunicationDevice` (API 31+). Empty below API 31. */
    val communicationDevices: List<AudioRoute> = emptyList(),
    /** The communication device currently selected, if any (API 31+). */
    val activeCommunicationDevice: AudioRoute? = null,
    /** `AudioManager.getMode()` as a label (NORMAL, IN_COMMUNICATION, …). */
    val audioMode: String = "NORMAL",
    val supportsCommunicationDeviceApi: Boolean = false,
    /** Where Android would play an answer that is not sent to a headset by name, when it is not the phone itself. */
    val playsThrough: AudioRoute? = null,
    /** Before Android 13 it cannot be asked, and then [playsThrough] being null says nothing. */
    val knowsWhereItPlays: Boolean = true,
) {
    val bluetoothInputs: List<AudioRoute> get() = inputs.filter { it.isBluetooth }
    val bluetoothOutputs: List<AudioRoute> get() = outputs.filter { it.isBluetooth }
}

/**
 * Observes [AudioManager] device add/remove events and communication-device changes and
 * exposes the current picture. Every change is also written to the [RouteEventLog] and logcat.
 * This shows what is *available*; the device Android *actually* uses for a stream is
 * reported by the recorder/player via `routedDevice`.
 */
class AudioRouteMonitor(
    private val context: Context,
    private val eventLog: RouteEventLog,
) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val _routes = MutableStateFlow(AudioRoutes())
    val routes: StateFlow<AudioRoutes> = _routes.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            addedDevices.forEach { log("Device added: ${AudioRouteMapper.toRoute(it).summary}") }
            refresh()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            removedDevices.forEach { log("Device removed: ${AudioRouteMapper.toRoute(it).summary}") }
            refresh()
        }
    }

    private val communicationListener: AudioManager.OnCommunicationDeviceChangedListener? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AudioManager.OnCommunicationDeviceChangedListener { device ->
                log("Communication device → ${device?.let { AudioRouteMapper.toRoute(it).summary } ?: "none"}")
                refresh()
            }
        } else null

    private var started = false

    fun start() {
        if (started) return
        started = true
        refresh()
        audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && communicationListener != null) {
            audioManager.addOnCommunicationDeviceChangedListener(ContextCompat.getMainExecutor(context), communicationListener)
        }
        log("Route monitor started (API ${Build.VERSION.SDK_INT})")
    }

    fun stop() {
        if (!started) return
        started = false
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && communicationListener != null) {
            audioManager.removeOnCommunicationDeviceChangedListener(communicationListener)
        }
    }

    private var pretended: AudioRoutes? = null

    /** For tests on an emulator, which has no glasses: these routes until told otherwise, or the real ones again. */
    internal fun pretend(routes: AudioRoutes?) {
        pretended = routes
        refresh()
    }

    fun refresh() {
        pretended?.let { _routes.value = it; return }
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS).map(AudioRouteMapper::toRoute)
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map(AudioRouteMapper::toRoute)
        // Inline SDK_INT checks (not a local flag) so lint's NewApi analysis can see the guard.
        val commDevices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioManager.availableCommunicationDevices.map(AudioRouteMapper::toRoute)
        } else emptyList()
        val active = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioManager.communicationDevice?.let(AudioRouteMapper::toRoute)
        } else null
        val media = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            audioManager.getAudioDevicesForAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()).map(AudioRouteMapper::toRoute)
        } else emptyList()
        _routes.value = AudioRoutes(
            knowsWhereItPlays = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
            playsThrough = media.firstOrNull { it.kind != AudioRouteKind.BUILTIN_SPEAKER && it.kind != AudioRouteKind.BUILTIN_EARPIECE && it.kind != AudioRouteKind.UNKNOWN },
            inputs = inputs,
            outputs = outputs,
            communicationDevices = commDevices,
            activeCommunicationDevice = active,
            audioMode = modeLabel(audioManager.mode),
            supportsCommunicationDeviceApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        )
    }

    /** Resolves a route back to the live platform object, or null if it has gone away. */
    fun findInput(route: AudioRoute): AudioDeviceInfo? =
        audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.id == route.id }

    fun findOutput(route: AudioRoute): AudioDeviceInfo? =
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.id == route.id }

    fun log(message: String) {
        Log.i(TAG, message)
        eventLog.log(message)
    }

    private fun modeLabel(mode: Int): String = when (mode) {
        AudioManager.MODE_NORMAL -> "NORMAL"
        AudioManager.MODE_RINGTONE -> "RINGTONE"
        AudioManager.MODE_IN_CALL -> "IN_CALL"
        AudioManager.MODE_IN_COMMUNICATION -> "IN_COMMUNICATION"
        AudioManager.MODE_CALL_SCREENING -> "CALL_SCREENING"
        else -> "MODE_$mode"
    }

    private companion object {
        const val TAG = "AudioRouteMonitor"
    }
}
