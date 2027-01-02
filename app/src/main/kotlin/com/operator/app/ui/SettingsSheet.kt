package com.operator.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.operator.app.R
import com.operator.app.backend.Connection
import com.operator.app.backend.Reach
import com.operator.app.backend.SavedMemory
import com.operator.app.front.Personality
import com.operator.app.front.Talk
import com.operator.app.front.privacy
import com.operator.app.front.privacyInBrief
import com.operator.app.ui.theme.OperatorColors
import com.operator.core.glasses.GlassesAction
import com.operator.core.voice.Teaching
import com.operator.core.voice.VoicePrints
import com.operator.core.voice.VoiceTeacher

/** What is remembered, as far as it is known. */
data class MemoryList(val items: List<SavedMemory>? = null, val error: String? = null)

data class SettingsState(
    val talk: Talk = Talk.WHEN_ASKED,
    val personality: Personality = Personality.DRY,
    val spotsName: Boolean = true,
    val memories: MemoryList = MemoryList(),
    val connection: Connection = Connection(null),
    val glasses: String? = null,
    /** Connecting the glasses' camera, where that is still to be done. */
    val glassesSteps: List<GlassesAction> = emptyList(),
    /** Why the voice could not be heard just now, when it could not. */
    val whyNoVoice: String? = null,
    /** See [com.operator.app.front.refused]. */
    val refused: List<String> = emptyList(),
    val version: String = "",
    /** A build for testing, where Diagnostics opens at a touch. */
    val testing: Boolean = true,
    val voices: VoicesState = VoicesState(),
)

/** Whose voices the phone has been taught, and a lesson if one is going on. */
data class VoicesState(
    val known: List<String> = emptyList(),
    val teaching: Teaching = Teaching.Idle,
    /** Operator is listening, which a lesson needs. */
    val listening: Boolean = true,
)

data class SettingsActions(
    val onTalk: (Talk) -> Unit = {},
    val onPersonality: (Personality) -> Unit = {},
    val onHearVoice: () -> Unit = {},
    val onLoadMemories: () -> Unit = {},
    val onForget: (SavedMemory) -> Unit = {},
    val onSetAddress: (String) -> Boolean = { true },
    val onGlassesStep: (GlassesAction) -> Unit = {},
    val onDiagnostics: () -> Unit = {},
    val onPhoneSettings: () -> Unit = {},
    val onTeachVoice: () -> Unit = {},
    val onStopTeaching: () -> Unit = {},
    val onForgetVoice: (String) -> Unit = {},
)

/** Six rows, one open at a time. [openFirst] is for tests. */
@Composable
internal fun SettingsContent(state: SettingsState, actions: SettingsActions, still: Boolean = false, openFirst: String? = null) {
    LaunchedEffect(Unit) { actions.onLoadMemories() }
    var open by rememberSaveable { mutableStateOf(openFirst) }

    @Composable
    fun section(title: String, now: String, content: @Composable () -> Unit) {
        val isOpen = open == title
        Column(Modifier.fillMaxWidth().animateContentSize(changing(still))) {
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { open = if (isOpen) null else title }
                    .semantics { stateDescription = if (isOpen) "Open" else "Closed" }.heightIn(min = 56.dp).padding(vertical = 8.dp).testTag("row-$title"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = OperatorColors.Cream, modifier = Modifier.weight(1f))
                Text(now, style = MaterialTheme.typography.bodyMedium, color = OperatorColors.CreamDim, textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = OperatorColors.CreamDim, modifier = Modifier.size(20.dp).rotate(if (isOpen) 180f else 0f))
            }
            if (isOpen) Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) { content() }
            HorizontalDivider(color = OperatorColors.Outline)
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        if (state.refused.isNotEmpty()) {
            state.refused.forEach { Words(it) }
            Button(onClick = actions.onPhoneSettings, modifier = Modifier.heightIn(min = 48.dp).testTag("allow-refused")) { Text("Open phone settings") }
        }
        section("How talkative", state.talk.label) {
            Column(Modifier.selectableGroup()) { Talk.entries.forEach { t -> Choice(t.label, t.detail, t == state.talk) { actions.onTalk(t) } } }
        }
        section("Personality", state.personality.label) {
            Column(Modifier.selectableGroup()) { Personality.entries.forEach { p -> Choice(p.label, null, p == state.personality) { actions.onPersonality(p) } } }
        }
        section("Voice", "Set on your computer") {
            Words("Operator speaks in the voice that was set up on your computer. It can't be changed from the phone.")
            state.whyNoVoice?.let { Words(it) } ?: Button(onClick = actions.onHearVoice, modifier = Modifier.heightIn(min = 48.dp)) { Text("Hear it") }
            Text("Your voice", style = MaterialTheme.typography.bodyLarge, color = OperatorColors.Cream, modifier = Modifier.padding(top = 20.dp))
            Voices(state.voices, state.glasses, actions)
        }
        section("Privacy", privacyInBrief(state.talk, state.spotsName)) {
            privacy(state.talk, state.spotsName).forEach { (title, text) ->
                Text(title, style = MaterialTheme.typography.bodyLarge, color = OperatorColors.Cream, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
                Words(text)
            }
        }
        section("Memory", state.memories.items?.size?.let { if (it == 0) "Nothing yet" else if (it == 1) "One thing" else "$it things" } ?: if (state.memories.error != null) "Can't be read now" else "Looking…") { Memories(state.memories, actions) }
        section("Connection", if (state.connection.reach == Reach.CONNECTED) "Connected" else "Not connected") {
            Words(state.glasses?.let { "Listening and speaking through $it." } ?: "No glasses in use, so Operator listens through the phone. Connect them in the Meta AI app, as you would for music.")
            state.glassesSteps.forEach { step ->
                Button(onClick = { actions.onGlassesStep(step) }, modifier = Modifier.heightIn(min = 48.dp).padding(bottom = 8.dp)) {
                    Text(if (step.purpose == GlassesAction.Purpose.CAMERA) "Allow the glasses' camera" else "Connect the glasses' camera")
                }
            }
            Address(state.connection, actions.onSetAddress)
        }
        Text("About", style = MaterialTheme.typography.bodyLarge, color = OperatorColors.Cream, modifier = Modifier.padding(top = 20.dp))
        Words("Operator ${state.version}")
        var warned by rememberSaveable { mutableStateOf(false) }
        if (warned) Words("Diagnostics is for testing. What you change there can undo your choices here.")
        TextButton(onClick = { if (warned || state.testing) actions.onDiagnostics() else warned = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("diagnostics")) { Text("Diagnostics", style = MaterialTheme.typography.bodyMedium, color = OperatorColors.CreamDim) }
    }
}

@Composable
private fun Words(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = OperatorColors.CreamDim, modifier = Modifier.padding(vertical = 6.dp))

@Composable
private fun Choice(label: String, detail: String?, chosen: Boolean, onChoose: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(chosen, role = Role.RadioButton, onClick = onChoose).heightIn(min = 56.dp).testTag("choice-$label"), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = chosen, onClick = null)
        Column(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = OperatorColors.Cream)
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = OperatorColors.CreamDim) }
        }
    }
}

@Composable
private fun Memories(list: MemoryList, actions: SettingsActions) {
    var asking by remember { mutableStateOf<SavedMemory?>(null) }
    val items = list.items
    when {
        list.error != null -> Words(list.error)
        items == null -> Words("Looking…")
        items.isEmpty() -> Words("Nothing yet. Say: Operator, remember that…")
        else -> items.forEach { memory ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(memory.content, style = MaterialTheme.typography.bodyMedium, color = OperatorColors.Cream, modifier = Modifier.weight(1f))
                TextButton(onClick = { asking = memory }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Forget", color = OperatorColors.Amber) }
            }
        }
    }
    asking?.let { memory ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text("Forget this?") },
            text = { Text(memory.content + "\n\nIt can't be brought back.") },
            confirmButton = { TextButton(onClick = { asking = null; actions.onForget(memory) }) { Text("Forget") } },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Keep") } },
        )
    }
}

@Composable
private fun Voices(voices: VoicesState, glasses: String?, actions: SettingsActions) {
    val knowsOwner = VoicePrints.OWNER in voices.known
    var asking by remember { mutableStateOf(false) }
    Words("Operator can learn the sound of your voice, so that it can tell you from other people. It is worked out and kept on this phone, and never sent anywhere. It is a guess, so Operator still waits for its name.")
    when (val lesson = voices.teaching) {
        is Teaching.Hearing -> {
            Text("Say each of these, with a pause between them:", style = MaterialTheme.typography.bodyLarge, color = OperatorColors.Cream, modifier = Modifier.padding(top = 8.dp))
            VoiceTeacher.SENTENCES.forEachIndexed { i, sentence ->
                Text(
                    (if (i < lesson.heard) "✓ " else "${i + 1}. ") + sentence,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (i < lesson.heard) OperatorColors.CreamDim else OperatorColors.Cream,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            Words("Heard ${lesson.heard} of ${lesson.of}. Nothing you say now is sent, and Operator won't answer until this is done.")
            TextButton(onClick = actions.onStopTeaching, modifier = Modifier.heightIn(min = 48.dp).testTag("voice-stop")) { Text("Stop", color = OperatorColors.Amber) }
        }
        else -> {
            if (lesson is Teaching.Learned) Words("Learned. Lines you say will be marked \"You\" in Diagnostics.")
            if (lesson is Teaching.Failed) Words(lesson.why)
            if (!voices.listening) {
                Words("Start Operator listening first, then come back here.")
            } else {
                Words("Be somewhere quiet, and alone: whoever speaks during the lesson is learned as you. Operator listens through ${glasses ?: "the phone"} for up to two minutes, and won't answer meanwhile.")
                Button(onClick = actions.onTeachVoice, modifier = Modifier.heightIn(min = 48.dp).testTag("voice-teach")) { Text(if (knowsOwner) "Teach it again" else "Teach Operator your voice") }
            }
            if (knowsOwner) TextButton(onClick = { asking = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("voice-forget")) { Text("Forget my voice", color = OperatorColors.Amber) }
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Forget your voice?") },
            text = { Text("Operator will stop telling you from other people until you teach it again.") },
            confirmButton = { TextButton(onClick = { asking = false; actions.onForgetVoice(VoicePrints.OWNER) }, modifier = Modifier.testTag("voice-forget-yes")) { Text("Forget") } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Keep") } },
        )
    }
}

@Composable
internal fun Address(connection: Connection, onSave: (String) -> Boolean) {
    Words(
        when (connection.reach) {
            Reach.CONNECTED -> "Connected to your computer."
            Reach.NOT_PAIRED -> "Your computer answered, but doesn't know this phone. Put the app on again from there."
            Reach.NOT_FOUND if connection.tunnelOff -> "Tailscale may be off on this phone. Turn it on to reach your computer away from home."
            else -> "Your computer is looked for by itself. If it isn't found, type the address it shows when Operator starts."
        },
    )
    val shown = (connection.typed ?: connection.address).orEmpty().removePrefix("http://")
    if (connection.typed != null && connection.address != connection.typed) Words("Using ${connection.address?.removePrefix("http://")} for now.")
    var typed by rememberSaveable(shown) { mutableStateOf(shown) }
    var wrong by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = typed,
        onValueChange = { typed = it; wrong = false },
        singleLine = true,
        isError = wrong,
        label = { Text("Your computer's address", fontFamily = FontFamily.SansSerif) },
        supportingText = if (wrong) { { Text("That doesn't look like an address.") } } else null,
        modifier = Modifier.fillMaxWidth().testTag("address-box"),
    )
    TextButton(onClick = { 
        // One that was found is not one that was typed, just because Save was pressed.
        wrong = !(connection.typed == null && typed == shown || onSave(typed))
    }, modifier = Modifier.heightIn(min = 48.dp).testTag("address-save")) { Text("Save", color = OperatorColors.Amber) }
}
