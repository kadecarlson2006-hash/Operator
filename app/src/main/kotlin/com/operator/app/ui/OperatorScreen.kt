package com.operator.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.operator.app.BuildConfig
import com.operator.app.decision.Looker
import com.operator.app.ui.components.ConsolePanel
import com.operator.app.ui.components.KeyValueRow
import com.operator.app.ui.components.SubsystemRow
import com.operator.app.transcription.ListenStatus
import com.operator.core.transcription.Speaker
import com.operator.app.ui.theme.OperatorColors
import com.operator.core.audio.AudioRoute
import com.operator.core.audio.RecordingState
import com.operator.core.glasses.GlassesAction
import com.operator.core.glasses.Support
import com.operator.core.model.OperatorMode
import com.operator.core.model.OperatorStatus
import com.operator.core.model.Subsystem
import com.operator.core.model.WitLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Callbacks the screen can invoke. Kept as a value so previews and tests can pass no-ops. */
data class OperatorActions(
    val onActivate: () -> Unit = {},
    val onStandby: () -> Unit = {},
    val onCommentNow: () -> Unit = {},
    val onToggleMute: () -> Unit = {},
    val onSelectMode: (OperatorMode) -> Unit = {},
    val onSelectWit: (WitLevel) -> Unit = {},
    val onRequestMicrophone: () -> Unit = {},
    val onRequestBluetooth: () -> Unit = {},
    val onSelectInput: (AudioRoute?) -> Unit = {},
    val onSelectOutput: (AudioRoute?) -> Unit = {},
    val onRecordTest: () -> Unit = {},
    val onPlayTest: () -> Unit = {},
    val onStopAudio: () -> Unit = {},
    val onDiscardClip: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onClearRouteLog: () -> Unit = {},
    val onGlassesAction: (GlassesAction) -> Unit = {},
    val onAskPromptChange: (String) -> Unit = {},
    val onAskSend: () -> Unit = {},
    val onAskClear: () -> Unit = {},
    val onSpeakAnswer: () -> Unit = {},
    val onStopSpeaking: () -> Unit = {},
    val onStart: () -> Unit = {},
    /** False when what was typed is not an address. */
    val onSetAddress: (String) -> Boolean = { true },
    val onStartListening: () -> Unit = {},
    val onStopListening: () -> Unit = {},
    val onClearTranscripts: () -> Unit = {},
    val onConsiderCommenting: () -> Unit = {},
    val onClearDecision: () -> Unit = {},
    /** Milestone 14: HELPFUL, UNWANTED, WRONG or TOO_LATE about the comment on screen. */
    val onSendFeedback: (String) -> Unit = {},
    val onSetAmbient: (Boolean) -> Unit = {},
)

/** Everything there is to see and try, for finding out what is wrong. Reached from Settings. */
@Composable
fun DiagnosticsScreen(state: OperatorUiState, actions: OperatorActions, onBack: () -> Unit) {
    Scaffold(containerColor = OperatorColors.Background) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).testTag("back")) { Text("Back", color = OperatorColors.Amber) }
            Header(state)
            StartPanel(state, actions)
            SubsystemsPanel(state)
            ControlsPanel(state, actions)
            ModePanel(state, actions)
            WitPanel(state, actions)
            AskOperatorPanel(state, actions)
            ListenPanel(state, actions)
            DecisionPanel(state, actions)
            TranscriptPanel(state, actions)
            GlassesAudioPanel(state)
            AudioTestPanel(state, actions)
            BluetoothPanel(state, actions)
            GlassesPanel(state, actions)
            RouteLogPanel(state, actions)
            DiagnosticsPanel(state)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Header(state: OperatorUiState) {
    val status = state.operator.status
    val statusColor = when (status) {
        OperatorStatus.MUTED -> OperatorColors.Alert
        OperatorStatus.ACTIVE -> OperatorColors.Amber
        OperatorStatus.STANDING_BY -> OperatorColors.Cream
        OperatorStatus.OFF -> OperatorColors.CreamDim
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("OPERATOR", style = MaterialTheme.typography.displaySmall, color = OperatorColors.Amber, textAlign = TextAlign.Center)
        Text("PRIVATE ASSISTANCE SYSTEM", style = MaterialTheme.typography.titleMedium, color = OperatorColors.CreamDim)
        Spacer(Modifier.height(14.dp))
        Text("STATUS:", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
        Text(status.label, style = MaterialTheme.typography.titleMedium, color = statusColor)
    }
}

@Composable
private fun SubsystemsPanel(state: OperatorUiState) {
    ConsolePanel("Subsystems") {
        Subsystem.entries.forEach { subsystem ->
            val s = state.operator.subsystem(subsystem)
            SubsystemRow(subsystem.label, s.state, s.detail)
        }
    }
}

@Composable
private fun ControlsPanel(state: OperatorUiState, actions: OperatorActions) {
    val muted = state.operator.muted
    val isActive = state.operator.mode.allowsUnsolicitedComments
    ConsolePanel("Controls") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = actions.onActivate,
                enabled = !isActive,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = OperatorColors.Amber, contentColor = OperatorColors.Background),
            ) { Text("ACTIVATE OPERATOR", style = MaterialTheme.typography.labelSmall) }
            OutlinedButton(
                onClick = actions.onStandby,
                enabled = state.operator.mode != OperatorMode.STANDBY,
                modifier = Modifier.weight(1f),
            ) { Text("STANDBY", style = MaterialTheme.typography.labelSmall) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = actions.onCommentNow,
                enabled = !muted && state.operator.isProcessing,
                modifier = Modifier.weight(1f),
            ) { Text("COMMENT NOW", style = MaterialTheme.typography.labelSmall) }
            Button(
                onClick = actions.onToggleMute,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (muted) OperatorColors.Cream else OperatorColors.Alert,
                    contentColor = OperatorColors.Background,
                ),
            ) { Text(if (muted) "RELEASE MUTE" else "EMERGENCY MUTE", style = MaterialTheme.typography.labelSmall) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModePanel(state: OperatorUiState, actions: OperatorActions) {
    ConsolePanel("Mode") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OperatorMode.selectable.forEach { mode ->
                SelectorChip(mode.label, selected = state.operator.mode == mode) { actions.onSelectMode(mode) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WitPanel(state: OperatorUiState, actions: OperatorActions) {
    ConsolePanel("Wit") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            WitLevel.all.forEach { wit ->
                SelectorChip(wit.label, selected = state.operator.wit == wit) { actions.onSelectWit(wit) }
            }
        }
    }
}

@Composable
private fun SelectorChip(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = OperatorColors.Amber,
            selectedLabelColor = OperatorColors.Background,
            labelColor = OperatorColors.Cream,
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RouteChips(
    label: String,
    routes: List<AudioRoute>,
    selected: AudioRoute?,
    enabled: Boolean,
    onSelect: (AudioRoute?) -> Unit,
) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = OperatorColors.CreamDim)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SelectorChip("DEFAULT", selected = selected == null, enabled = enabled) { onSelect(null) }
        routes.forEach { route ->
            SelectorChip(route.summary.uppercase(), selected = selected?.id == route.id, enabled = enabled) { onSelect(route) }
        }
    }
}

@Composable
private fun AskOperatorPanel(state: OperatorUiState, actions: OperatorActions) {
    val ask = state.ask
    ConsolePanel("Ask Operator · Milestone 6") {
        if (state.connection.address == null) {
            Text(
                "No computer yet. Tap the address at the top of the screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = OperatorColors.AmberDim,
            )
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(
            value = ask.prompt,
            onValueChange = actions.onAskPromptChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = !ask.inFlight,
            label = { Text("QUESTION", style = MaterialTheme.typography.labelSmall) },
            placeholder = { Text("Who played the villain in that film?", style = MaterialTheme.typography.bodyMedium) },
            textStyle = MaterialTheme.typography.bodyMedium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = OperatorColors.Amber,
                unfocusedBorderColor = OperatorColors.Outline,
                focusedTextColor = OperatorColors.Cream,
                unfocusedTextColor = OperatorColors.Cream,
                cursorColor = OperatorColors.Amber,
                focusedLabelColor = OperatorColors.AmberDim,
                unfocusedLabelColor = OperatorColors.CreamDim,
            ),
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = actions.onAskSend,
                enabled = ask.canSend && !state.operator.muted && !state.speech.busy,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = OperatorColors.Amber, contentColor = OperatorColors.Background),
            ) { Text(if (ask.inFlight) "SENDING…" else "SEND", style = MaterialTheme.typography.labelSmall) }
            OutlinedButton(onClick = actions.onAskClear, enabled = !ask.inFlight && !state.speech.busy && (ask.answer != null || ask.error != null || ask.prompt.isNotEmpty()), modifier = Modifier.weight(1f)) {
                Text("CLEAR", style = MaterialTheme.typography.labelSmall)
            }
        }
        if (ask.inFlight) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = OperatorColors.Amber, trackColor = OperatorColors.Outline)
        }
        ask.answer?.let { answer ->
            Spacer(Modifier.height(12.dp))
            Text("OPERATOR", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
            Text(answer, style = MaterialTheme.typography.bodyMedium, color = OperatorColors.Cream, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = if (state.speech.busy) actions.onStopSpeaking else actions.onSpeakAnswer,
                enabled = state.speech.busy || (!state.operator.muted && answer.isNotBlank()),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.speech.busy) OperatorColors.Alert else OperatorColors.Amber,
                    contentColor = OperatorColors.Background,
                ),
            ) {
                Text(if (state.speech.busy) "STOP SPEAKING" else "SPEAK ANSWER", style = MaterialTheme.typography.labelSmall)
            }
            state.speech.firstAudioMillis?.let { KeyValueRow("Voice first audio", "$it ms", latencyColor(it)) }
            state.speech.totalMillis?.let { KeyValueRow("Voice total", "$it ms") }
            state.speech.route?.let { KeyValueRow("Voice route", it) }
            state.speech.error?.let { KeyValueRow("Voice error", it, OperatorColors.Alert) }

            ask.memoryWritten?.let { written ->
                Spacer(Modifier.height(10.dp))
                KeyValueRow("Memory stored", "${written.type}${if (written.updatedExisting) " (reaffirmed)" else ""}", OperatorColors.Signal)
                Text(written.content, style = MaterialTheme.typography.bodySmall, color = OperatorColors.CreamDim, modifier = Modifier.padding(start = 12.dp))
                KeyValueRow("Embedded", if (written.embedded) "yes" else "no (lexical search only)")
            }

            if (ask.memoriesUsed.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("MEMORIES USED (${ask.memoriesUsed.size})", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
                ask.memoriesUsed.forEach { memory ->
                    Text(
                        "• ${memory.content}",
                        style = MaterialTheme.typography.bodySmall,
                        color = OperatorColors.Cream,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Text(
                        "${memory.type} · ${memory.why}",
                        style = MaterialTheme.typography.bodySmall,
                        color = OperatorColors.CreamDim,
                        modifier = Modifier.padding(start = 12.dp, bottom = 2.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            KeyValueRow("Model", "${ask.model ?: "—"}${ask.upstreamProvider?.let { " · $it" } ?: ""}")
            KeyValueRow("Tier", "${ask.tier ?: "—"}${ask.routingReason?.let { " ($it)" } ?: ""}")
            KeyValueRow("Prompt version", ask.promptVersion ?: "— (none loaded)")
            KeyValueRow("Round trip", ask.roundTripMillis?.let { "$it ms" } ?: "—", latencyColor(ask.roundTripMillis))
            KeyValueRow("Model latency", ask.modelLatencyMillis?.let { "$it ms" } ?: "—")
            KeyValueRow("Tokens in/out", "${ask.inputTokens ?: "—"} / ${ask.outputTokens ?: "—"}")
            ask.retrievalMillis?.let {
                KeyValueRow("Memory retrieval", "$it ms" + if (ask.semanticRetrieval) " · semantic" else " · lexical only")
            }
            ask.retrievalNote?.let { KeyValueRow("Retrieval note", it, OperatorColors.AmberDim) }
            if (ask.transcriptLines > 0) KeyValueRow("Conversation sent", "${ask.transcriptLines} lines")
            ask.costUsd?.let { KeyValueRow("Reported cost", "$%.6f".format(it)) }
        }
        ask.error?.let {
            Spacer(Modifier.height(10.dp))
            KeyValueRow("Error", it, OperatorColors.Alert)
        }
    }
}

@Composable
private fun GlassesAudioPanel(state: OperatorUiState) {
    val input = state.loopback.selection.input
    val output = state.loopback.selection.output
    val bluetoothInput = input?.isBluetooth == true
    val bluetoothOutput = output?.isBluetooth == true
    ConsolePanel("Glasses audio · Milestone 10") {
        Text(
            "Meta exposes no audio API. Operator uses the glasses as a standard Android Bluetooth headset.",
            style = MaterialTheme.typography.bodySmall,
            color = OperatorColors.CreamDim,
        )
        Spacer(Modifier.height(8.dp))
        KeyValueRow("Selected input", input?.summary ?: "system default", if (bluetoothInput) OperatorColors.Signal else OperatorColors.AmberDim)
        KeyValueRow("Actual hearing route", state.listen.route ?: "— (start listening)")
        KeyValueRow("Selected output", output?.summary ?: "system default", if (bluetoothOutput) OperatorColors.Signal else OperatorColors.AmberDim)
        KeyValueRow("Actual voice route", state.speech.route ?: "— (speak an answer)")
        KeyValueRow("Duplex policy", "Listening pauses during speech, then resumes")
        KeyValueRow(
            "Device check",
            if (bluetoothInput && bluetoothOutput) "ready — exercise both paths" else "select Bluetooth input and output below",
            if (bluetoothInput && bluetoothOutput) OperatorColors.Signal else OperatorColors.Amber,
        )
    }
}


@Composable
private fun ListenPanel(state: OperatorUiState, actions: OperatorActions) {
    val listen = state.listen
    ConsolePanel("Listen · Milestone 8") {
        if (state.connection.address == null) {
            Text(
                "No computer yet. Tap the address at the top of the screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = OperatorColors.AmberDim,
            )
            Spacer(Modifier.height(8.dp))
        }
        Text(
            whatIsSent(state),
            style = MaterialTheme.typography.bodySmall,
            color = OperatorColors.CreamDim,
        )
        Spacer(Modifier.height(10.dp))

        KeyValueRow(
            "STATUS",
            listen.status.label,
            valueColor = when (listen.status) {
                ListenStatus.ERROR -> OperatorColors.Alert
                ListenStatus.CAPTURING, ListenStatus.TRANSCRIBING -> OperatorColors.Amber
                else -> OperatorColors.Cream
            },
        )
        listen.route?.let { KeyValueRow("ACTUAL INPUT", it) }
        KeyValueRow("UTTERANCES", listen.utterances.toString())
        if (listen.nameHeard > 0) KeyValueRow("NAME HEARD BY PHONE", listen.nameHeard.toString())
        if (listen.failed > 0) KeyValueRow("NOT WRITTEN DOWN", listen.failed.toString(), valueColor = OperatorColors.Alert)
        if (listen.keptOnPhone > 0) KeyValueRow("KEPT ON PHONE", listen.keptOnPhone.toString())
        if (listen.discardedAsNoise > 0) KeyValueRow("IGNORED AS NOISE", listen.discardedAsNoise.toString())
        if (listen.dropped > 0) KeyValueRow("LOST, NETWORK TOO SLOW", listen.dropped.toString(), valueColor = OperatorColors.Alert)

        if (listen.listening) {
            Spacer(Modifier.height(8.dp))
            Text("LEVEL", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
            LinearProgressIndicator(
                progress = { listen.level.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                color = if (listen.status == ListenStatus.CAPTURING) OperatorColors.Amber else OperatorColors.AmberDim,
                trackColor = OperatorColors.Outline,
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = if (state.inSession) actions.onStopListening else actions.onStartListening,
                enabled = state.inSession || (state.microphonePermissionGranted && !state.operator.muted),
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.inSession) OperatorColors.Alert else OperatorColors.Amber,
                    contentColor = OperatorColors.Background,
                ),
            ) { Text(if (state.inSession) "STOP LISTENING" else "START LISTENING", style = MaterialTheme.typography.labelSmall) }
            OutlinedButton(
                onClick = actions.onClearTranscripts,
                enabled = listen.transcripts.isNotEmpty(),
                modifier = Modifier.weight(1f),
            ) { Text("CLEAR", style = MaterialTheme.typography.labelSmall) }
        }

        if (!state.microphonePermissionGranted) {
            Spacer(Modifier.height(8.dp))
            Text("Microphone permission is required.", style = MaterialTheme.typography.bodySmall, color = OperatorColors.AmberDim)
        }
        if (state.operator.muted) {
            Spacer(Modifier.height(8.dp))
            Text("Muted. Operator does not listen while muted.", style = MaterialTheme.typography.bodySmall, color = OperatorColors.Alert)
        }

        listen.error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = OperatorColors.Alert)
        }

        if (listen.transcripts.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("HEARD (IN MEMORY ONLY)", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
            listen.transcripts.asReversed().forEach { line ->
                Spacer(Modifier.height(6.dp))
                Text(
                    if (line.empty) "(no speech recognised)" else line.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (line.empty) OperatorColors.CreamDim else OperatorColors.Cream,
                )
                val detail = listOfNotNull(
                    line.audioSeconds?.let { "%.1fs audio".format(it) },
                    line.latencyMillis?.let { "${it}ms provider" },
                    line.roundTripMillis?.let { "${it}ms round trip" },
                ).joinToString(" · ")
                if (detail.isNotEmpty()) {
                    Text(detail, style = MaterialTheme.typography.labelSmall, color = latencyColor(line.roundTripMillis))
                }
            }
        }
    }
}


@Composable
private fun TranscriptPanel(state: OperatorUiState, actions: OperatorActions) {
    val lines = state.transcript
    ConsolePanel("Rolling conversation · Milestone 11") {
        Text(
            "The last ${state.config.rollingContextSeconds}s of what was heard, in memory only. " +
                "Nothing is written to disk, and it is sent with a question so Operator can follow along.",
            style = MaterialTheme.typography.bodySmall,
            color = OperatorColors.CreamDim,
        )
        Spacer(Modifier.height(10.dp))

        KeyValueRow("LINES HELD", lines.size.toString())
        if (lines.isNotEmpty()) {
            val span = (lines.last().atMillis - lines.first().atMillis) / 1000
            KeyValueRow("SPAN", "${span}s")
        }

        if (lines.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Nothing heard yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = OperatorColors.CreamDim,
            )
        } else {
            Spacer(Modifier.height(10.dp))
            lines.forEach { entry ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        entry.speaker.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.speaker == Speaker.OPERATOR) OperatorColors.Amber else OperatorColors.AmberDim,
                    )
                    Text(entry.text, style = MaterialTheme.typography.bodyMedium, color = OperatorColors.Cream)
                }
                Spacer(Modifier.height(4.dp))
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = actions.onClearTranscripts,
            enabled = lines.isNotEmpty() || state.listen.transcripts.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("FORGET WHAT WAS SAID", style = MaterialTheme.typography.labelSmall) }
    }
}


@Composable
private fun DecisionPanel(state: OperatorUiState, actions: OperatorActions) {
    val d = state.decision
    ConsolePanel("Decision · Milestone 12") {
        Text(
            "Whether to say anything at all. Silence is the ordinary answer, and most of it is " +
                "decided on the phone's own rules before a model is ever asked.",
            style = MaterialTheme.typography.bodySmall,
            color = OperatorColors.CreamDim,
        )
        Spacer(Modifier.height(10.dp))

        if (d.decisions > 0) {
            KeyValueRow(
                "LAST",
                if (d.shouldSpeak) "SPOKE" else "SILENT",
                valueColor = if (d.shouldSpeak) OperatorColors.Amber else OperatorColors.CreamDim,
            )
            d.reasonCode?.let { KeyValueRow("REASON", it) }
            d.category?.let { KeyValueRow("CATEGORY", it) }
            KeyValueRow(
                "COST",
                if (d.gatedLocally) "free — refused locally" else "model call${d.model?.let { " ($it)" } ?: ""}",
                valueColor = if (d.gatedLocally) OperatorColors.CreamDim else OperatorColors.Cream,
            )
            if (d.suppressedAfterModel) {
                KeyValueRow("OVERRULED", "the model wanted to speak", OperatorColors.AmberDim)
            }
            if (d.modelCalled) {
                KeyValueRow("SCORES", "confidence %.2f · relevance %.2f".format(d.confidence, d.relevance))
                // Whether the answer is grounded in something current or in what the model happens
                // to remember. The difference is invisible in the wording, and matters a lot.
                KeyValueRow(
                    "SOURCE",
                    d.liveSource ?: if (d.searched) "live web search" else "the model's own recollection",
                    if (d.searched) OperatorColors.Amber else OperatorColors.CreamDim,
                )
                KeyValueRow("LATENCY", "${d.latencyMillis} ms", latencyColor(d.latencyMillis))
                // Which half of the wait to blame: the memory lookup, or the model call and any
                // search inside it.
                if (d.retrievalMillis > 0 || d.modelMillis > 0 || d.rewriteMillis > 0) {
                    KeyValueRow(
                        "BREAKDOWN",
                        listOfNotNull(
                            d.rewriteMillis.takeIf { it > 0 }?.let { "$it ms rewrite" },
                            "${d.retrievalMillis} ms memory",
                            "${d.modelMillis} ms model",
                        ).joinToString(" · "),
                    )
                }
            }
            d.waited?.let { KeyValueRow("YOU WAITED", it) }
            KeyValueRow("SPOKEN / DECIDED", "${d.spokenCount} / ${d.decisions}")
            d.spoken?.let {
                Spacer(Modifier.height(10.dp))
                Text("SAID", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
                Text(it, style = MaterialTheme.typography.bodyMedium, color = OperatorColors.Cream)

                // Milestone 14. Only what was actually said can be judged, which is why this sits
                // inside `d.spoken` rather than beside the decision counters.
                Spacer(Modifier.height(8.dp))
                if (d.feedbackSent != null) {
                    Text(
                        when (d.feedbackSent) {
                            "HELPFUL" -> "Marked helpful. Approval does not make Operator speak more."
                            else -> "Noted. Operator will be harder to trigger for a while."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = OperatorColors.AmberDim,
                    )
                } else if (d.reasonCode != Looker.LOOKED) {
                    Text("WAS THAT WORTH SAYING?", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { actions.onSendFeedback("HELPFUL") },
                            modifier = Modifier.weight(1f),
                        ) { Text("HELPFUL", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { actions.onSendFeedback("UNWANTED") },
                            modifier = Modifier.weight(1f),
                        ) { Text("DIDN'T WANT", style = MaterialTheme.typography.labelSmall) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { actions.onSendFeedback("WRONG") },
                            modifier = Modifier.weight(1f),
                        ) { Text("WRONG", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { actions.onSendFeedback("TOO_LATE") },
                            modifier = Modifier.weight(1f),
                        ) { Text("TOO LATE", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        } else {
            Text("Nothing decided yet.", style = MaterialTheme.typography.bodyMedium, color = OperatorColors.CreamDim)
        }

        d.error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = OperatorColors.Alert)
        }

        Spacer(Modifier.height(12.dp))
        Text("ACTIVE OPERATOR · MILESTONE 13", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
        Text(
            "Lets Operator speak up without being asked. To do that it has to hear the room, so everything " +
                "said near you is sent to be transcribed. Off, it only answers to its name.",
            style = MaterialTheme.typography.bodySmall,
            color = OperatorColors.CreamDim,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectorChip(
                label = if (state.ambient.enabled) "ON" else "OFF",
                selected = state.ambient.enabled,
                enabled = !state.operator.muted,
                onClick = { actions.onSetAmbient(!state.ambient.enabled) },
            )
            if (state.ambient.enabled) {
                Text(
                    if (state.ambient.waiting) "waiting for a lull" else "listening",
                    style = MaterialTheme.typography.bodySmall,
                    color = OperatorColors.AmberDim,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }
        if (state.ambient.considered > 0) {
            KeyValueRow("CONSIDERED ON ITS OWN", state.ambient.considered.toString())
        }

        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = actions.onConsiderCommenting,
                enabled = !d.inFlight && !state.operator.muted,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = OperatorColors.Amber, contentColor = OperatorColors.Background),
            ) { Text(if (d.inFlight) "DECIDING…" else "ANYTHING TO SAY?", style = MaterialTheme.typography.labelSmall) }
            OutlinedButton(
                onClick = actions.onClearDecision,
                enabled = d.decisions > 0 || d.error != null,
                modifier = Modifier.weight(1f),
            ) { Text("CLEAR", style = MaterialTheme.typography.labelSmall) }
        }
    }
}

/** Latency targets from the brief: under 1 s ideal, 1–1.5 s good, over 3 s harms conversation. */
private fun latencyColor(millis: Long?) = when {
    millis == null -> OperatorColors.Cream
    millis < 1_000 -> OperatorColors.Signal
    millis < 3_000 -> OperatorColors.Amber
    else -> OperatorColors.Alert
}

@Composable
private fun AudioTestPanel(state: OperatorUiState, actions: OperatorActions) {
    val loop = state.loopback
    val busy = loop.recordingState.isBusy
    ConsolePanel("Audio test · Milestones 1–2") {
        if (!state.microphonePermissionGranted) {
            Text(
                "Microphone permission is required for RECORD TEST.",
                style = MaterialTheme.typography.bodyMedium,
                color = OperatorColors.CreamDim,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = actions.onRequestMicrophone, modifier = Modifier.fillMaxWidth()) {
                Text("GRANT MICROPHONE", style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(8.dp))
        }

        RouteChips("INPUT", state.routes.inputs, loop.selection.input, enabled = !busy, onSelect = actions.onSelectInput)
        Spacer(Modifier.height(6.dp))
        RouteChips("OUTPUT", state.routes.outputs, loop.selection.output, enabled = !busy, onSelect = actions.onSelectOutput)
        if (loop.selection.needsCommunicationLink) {
            Spacer(Modifier.height(4.dp))
            Text(
                if (state.routes.supportsCommunicationDeviceApi) "Bluetooth headset link will be raised via setCommunicationDevice (may take a few seconds)."
                else "Bluetooth headset link needs Android 12+; this device cannot select SCO explicitly.",
                style = MaterialTheme.typography.bodySmall,
                color = OperatorColors.AmberDim,
            )
        }
        Spacer(Modifier.height(10.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = actions.onRecordTest,
                enabled = state.microphonePermissionGranted && !busy && !state.operator.muted,
                modifier = Modifier.weight(1f),
            ) { Text("RECORD TEST", style = MaterialTheme.typography.labelSmall) }
            Button(
                onClick = actions.onPlayTest,
                enabled = loop.hasClip && !busy && !state.operator.muted,
                modifier = Modifier.weight(1f),
            ) { Text("PLAY TEST", style = MaterialTheme.typography.labelSmall) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = actions.onStopAudio, enabled = busy, modifier = Modifier.weight(1f)) {
                Text("STOP", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(onClick = actions.onDiscardClip, enabled = loop.hasClip && !busy, modifier = Modifier.weight(1f)) {
                Text("DISCARD CLIP", style = MaterialTheme.typography.labelSmall)
            }
        }

        if (busy) {
            Spacer(Modifier.height(10.dp))
            val fraction = if (loop.targetMillis > 0) (loop.progressMillis.toFloat() / loop.targetMillis).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth(),
                color = OperatorColors.Amber,
                trackColor = OperatorColors.Outline,
            )
        }

        Spacer(Modifier.height(10.dp))
        val stateColor = when (loop.recordingState) {
            RecordingState.RECORDING, RecordingState.PLAYING -> OperatorColors.Amber
            RecordingState.RECORDED -> OperatorColors.Signal
            RecordingState.ERROR -> OperatorColors.Alert
            RecordingState.IDLE -> OperatorColors.Cream
        }
        KeyValueRow("Recording state", loop.recordingState.label, stateColor)
        KeyValueRow("Progress", "${loop.progressMillis} / ${loop.targetMillis} ms")
        KeyValueRow("Input (selected)", loop.selection.describeInput)
        KeyValueRow("Input (actual)", loop.lastInputRoute?.summary ?: "— (record to detect)")
        loop.lastCaptureNote?.let { KeyValueRow("Capture path", it) }
        KeyValueRow("Output (selected)", loop.selection.describeOutput)
        KeyValueRow("Output (actual)", loop.lastOutputRoute?.summary ?: "— (play to detect)")
        loop.lastPlaybackNote?.let { KeyValueRow("Playback path", it) }
        loop.clipDurationMillis?.let { KeyValueRow("Clip", "${it} ms · peak ${"%.0f".format((loop.clipPeakLevel ?: 0f) * 100)}%") }
        loop.error?.let { KeyValueRow("Error", it, OperatorColors.Alert) }
    }
}

@Composable
private fun BluetoothPanel(state: OperatorUiState, actions: OperatorActions) {
    val routes = state.routes
    ConsolePanel("Bluetooth diagnostics · Milestone 2") {
        if (state.bluetoothPermissionIsRuntime && !state.bluetoothPermissionGranted) {
            Text(
                "BLUETOOTH_CONNECT is needed to list paired devices by name.",
                style = MaterialTheme.typography.bodyMedium,
                color = OperatorColors.CreamDim,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = actions.onRequestBluetooth, modifier = Modifier.fillMaxWidth()) {
                Text("GRANT BLUETOOTH", style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(8.dp))
        }
        KeyValueRow("Adapter", state.bluetooth.summary)
        state.bluetooth.bondedDevices?.forEach { d ->
            KeyValueRow(if (d.isAudio) "  paired · audio" else "  paired", "${d.name} · ${d.address}")
        }
        Spacer(Modifier.height(6.dp))
        KeyValueRow("Audio mode", routes.audioMode)
        KeyValueRow("Communication API", if (routes.supportsCommunicationDeviceApi) "setCommunicationDevice (API 31+)" else "unavailable below API 31")
        KeyValueRow("Active comm device", routes.activeCommunicationDevice?.summary ?: "none")
        KeyValueRow("Comm-capable outputs", routes.communicationDevices.joinToString { it.summary }.ifEmpty { "none" })
        Spacer(Modifier.height(6.dp))
        Text("INPUT DEVICES", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
        if (routes.inputs.isEmpty()) KeyValueRow("—", "none")
        routes.inputs.forEach { r -> KeyValueRow("#${r.id} ${r.summary}", r.capabilities, if (r.isBluetooth) OperatorColors.Amber else OperatorColors.Cream) }
        Spacer(Modifier.height(6.dp))
        Text("OUTPUT DEVICES", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
        if (routes.outputs.isEmpty()) KeyValueRow("—", "none")
        routes.outputs.forEach { r -> KeyValueRow("#${r.id} ${r.summary}", r.capabilities, if (r.isBluetooth) OperatorColors.Amber else OperatorColors.Cream) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = actions.onRefresh, modifier = Modifier.fillMaxWidth()) {
            Text("REFRESH DEVICES", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlassesPanel(state: OperatorUiState, actions: OperatorActions) {
    var asking by remember { mutableStateOf<GlassesAction?>(null) }
    asking?.let { action ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text("Disconnect the glasses' camera?") },
            text = { Text("Operator can't see through the glasses until you register again.") },
            confirmButton = { TextButton(onClick = { asking = null; actions.onGlassesAction(action) }) { Text("Disconnect") } },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Keep") } },
        )
    }
    val g = state.glasses
    ConsolePanel("Glasses · Milestone 3") {
        KeyValueRow("Provider", g.providerName)
        KeyValueRow("SDK", if (g.sdkPresent) "present · v${g.sdkVersion ?: "?"}" else "not compiled in", if (g.sdkPresent) OperatorColors.Cream else OperatorColors.AmberDim)
        if (g.sdkPresent) {
            KeyValueRow("Attestation", when (g.developerModeBuild) { true -> "Developer Mode (0/0)"; false -> "Developer Center credentials"; null -> "—" })
            KeyValueRow("Initialised", if (g.initialized) "yes" else "no")
            KeyValueRow("Registration", g.registration.name)
            KeyValueRow("Session", g.session.name)
            KeyValueRow("Active device", g.activeDeviceId ?: "none")
            KeyValueRow("Camera permission", g.cameraPermission ?: "— (tap CHECK)")
            KeyValueRow("Mock kit", if (g.mockEnabled) "enabled · ${g.mockDeviceCount} mock glasses" else "off")
            Spacer(Modifier.height(6.dp))
            Text("LINKED DEVICES", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
            if (g.devices.isEmpty()) KeyValueRow("—", "none")
            g.devices.forEach { d ->
                KeyValueRow(d.name, "${d.type} · ${d.linkState} · ${d.compatibility}" + (if (d.isDisplayCapable == true) " · display" else ""), if (d.isConnected) OperatorColors.Signal else OperatorColors.CreamDim)
            }
        }
        g.lastError?.let { KeyValueRow("Last error", it, OperatorColors.Alert) }
        if (state.glassesActions.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                state.glassesActions.filter { BuildConfig.DEBUG || it.purpose != GlassesAction.Purpose.MOCK }.forEach { action ->
                    OutlinedButton(onClick = { if (action.purpose == GlassesAction.Purpose.DISCONNECT) asking = action else actions.onGlassesAction(action) }, enabled = action.enabled) {
                        Text(action.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("CAPABILITIES (DAT ${g.sdkVersion ?: "n/a"})", style = MaterialTheme.typography.labelSmall, color = OperatorColors.AmberDim)
        g.capabilities.forEach { c ->
            val color = when (c.support) {
                Support.SUPPORTED -> OperatorColors.Signal
                Support.UNSUPPORTED -> OperatorColors.Alert
                Support.UNKNOWN -> OperatorColors.AmberDim
            }
            KeyValueRow(c.capability, c.support.label, color)
            Text(c.note, style = MaterialTheme.typography.bodySmall, color = OperatorColors.CreamDim, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
        }
    }
}

private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

@Composable
private fun RouteLogPanel(state: OperatorUiState, actions: OperatorActions) {
    ConsolePanel("Route event log") {
        if (state.routeEvents.isEmpty()) {
            Text("No events yet.", style = MaterialTheme.typography.bodySmall, color = OperatorColors.CreamDim)
        } else {
            state.routeEvents.asReversed().take(25).forEach { e ->
                Text(
                    "${timeFormat.format(Date(e.atMillis))}  ${e.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = OperatorColors.Cream,
                    modifier = Modifier.padding(vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = actions.onClearRouteLog, enabled = state.routeEvents.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            Text("CLEAR LOG", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun DiagnosticsPanel(state: OperatorUiState) {
    val c = state.config
    ConsolePanel("Diagnostics") {
        KeyValueRow("App version", state.appVersion)
        KeyValueRow("Mode", state.operator.mode.label)
        KeyValueRow("Wit", state.operator.wit.label)
        KeyValueRow("Muted", if (state.operator.muted) "YES" else "no")
        KeyValueRow("May volunteer", if (state.operator.mayVolunteer) "yes" else "no")
        KeyValueRow("Record test length", "${c.recordTestDurationMillis} ms")
        KeyValueRow("Backend URL", state.connection.address ?: "—")
        KeyValueRow("AI model (last answer)", state.ask.model ?: "— (ask something)")
        KeyValueRow("Decision model", c.decisionModelId ?: "— (falls back to the fast model)")
        KeyValueRow("TTS provider", c.ttsProvider ?: "— (set OPERATOR_TTS_PROVIDER)")
        KeyValueRow("Voice ID", c.elevenLabsVoiceId ?: "— (Milestone 9)")
        KeyValueRow("Glasses", "— (Milestone 3)")
        KeyValueRow("Remote controller", "— (Milestone 15)")
        KeyValueRow("Last event", state.lastEvent ?: "—")
    }
}
