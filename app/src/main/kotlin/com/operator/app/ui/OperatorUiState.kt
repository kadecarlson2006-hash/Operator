package com.operator.app.ui

import com.operator.app.audio.AudioRoutes
import com.operator.app.backend.AskState
import com.operator.app.backend.Connection
import com.operator.app.backend.SpeechPhase
import com.operator.app.backend.SpeechState
import com.operator.app.bluetooth.BluetoothStatus
import com.operator.app.decision.AmbientState
import com.operator.app.decision.DecisionState
import com.operator.app.front.Now
import com.operator.app.transcription.ListenState
import com.operator.app.transcription.ListenStatus
import com.operator.core.audio.AudioRouteKind
import com.operator.core.transcription.TranscriptEntry
import com.operator.core.audio.AudioLoopbackState
import com.operator.core.audio.HeadsetChoice
import com.operator.core.config.OperatorConfig
import com.operator.core.diagnostics.RouteEvent
import com.operator.core.glasses.GlassesAction
import com.operator.core.glasses.GlassesState
import com.operator.core.model.OperatorMode
import com.operator.core.model.OperatorState
import com.operator.core.model.WitLevel

/** Everything the main screen renders, as one immutable value. */
data class OperatorUiState(
    val operator: OperatorState = OperatorState(OperatorMode.STANDBY, WitLevel.NORMAL),
    val loopback: AudioLoopbackState = AudioLoopbackState(),
    val routes: AudioRoutes = AudioRoutes(),
    val microphonePermissionGranted: Boolean = false,
    val bluetooth: BluetoothStatus = BluetoothStatus(),
    val bluetoothPermissionGranted: Boolean = false,
    val bluetoothPermissionIsRuntime: Boolean = false,
    val routeEvents: List<RouteEvent> = emptyList(),
    val ask: AskState = AskState(),
    val speech: SpeechState = SpeechState(),
    /** Milestone 8: the hearing path — level, status, and the transcripts held in memory. */
    val listen: ListenState = ListenState(),
    /** The last button the phone was sent and what came of it, or null when none has been. */
    val lastButton: String? = null,
    /** From START to STOP, including while the microphone is closed for Operator to speak. */
    val inSession: Boolean = false,
    /** The name was just heard, or the orb was tapped. */
    val attentive: Boolean = false,
    val onCall: Boolean = false,
    val glassesAway: Boolean = false,
    /** Where the Operator computer is, and whether it answers. */
    val connection: Connection = Connection(null),
    /** Whether this phone can listen for the name without sending anything. */
    val namesSpottedOnPhone: Boolean = false,
    /** Milestone 11: the rolling conversation window, oldest first. In memory only. */
    val transcript: List<TranscriptEntry> = emptyList(),
    /** Milestone 12: what the decision stage last decided, and why. */
    val decision: DecisionState = DecisionState(),
    /** Milestone 13: whether Operator decides on its own, and whether it is waiting for a lull. */
    val ambient: AmbientState = AmbientState(),
    val glasses: GlassesState = GlassesState(providerName = "none", sdkPresent = false),
    val glassesActions: List<GlassesAction> = emptyList(),
    /** Short description of the last state event, for the diagnostics card. */
    val lastEvent: String? = null,
    val config: OperatorConfig = OperatorConfig(),
    val appVersion: String = "",
) {
    /** What Operator listens through, by name, when that is not the phone. Another headset being connected is not enough. */
    val headset: String? get() = chosenHeadset.takeIf { listen.throughHeadset != false }

    private val chosenHeadset: String? get() = HeadsetChoice.resolve(loopback.selection, routes.inputs, routes.outputs).input?.takeIf { it.usesCommunicationLink }?.name

    /** Where answers come out when the phone is what listens. Glasses whose microphone Android did not give are still spoken to. */
    private val answersThrough: String?
        get() = chosenHeadset ?: routes.playsThrough?.let { if (it.kind == AudioRouteKind.WIRED_HEADSET || it.kind == AudioRouteKind.WIRED_HEADPHONES) "your headphones" else it.name }

    fun now(microphoneBlocked: Boolean = false) = Now(
        inSession = inSession,
        muted = operator.muted,
        onCall = onCall,
        speaking = speech.phase == SpeechPhase.PLAYING,
        answering = decision.answering || speech.phase == SpeechPhase.CONNECTING,
        attentive = attentive,
        microphoneAllowed = microphonePermissionGranted,
        microphoneBlocked = microphoneBlocked && !microphonePermissionGranted,
        reconnecting = listen.status == ListenStatus.RECONNECTING,
        micTaken = listen.status == ListenStatus.TAKEN,
        settling = listen.status == ListenStatus.CALIBRATING,
        glassesAway = glassesAway,
        microphoneTrouble = listen.status == ListenStatus.ERROR,
        reach = connection.reach,
        tunnelOff = connection.tunnelOff,
        glasses = headset,
        playsThrough = answersThrough,
        outLoud = routes.knowsWhereItPlays,
    )
}
