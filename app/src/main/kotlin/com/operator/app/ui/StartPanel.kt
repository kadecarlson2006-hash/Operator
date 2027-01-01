package com.operator.app.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.operator.app.backend.Reach
import com.operator.app.ui.components.ConsolePanel
import com.operator.app.ui.theme.OperatorColors

/** The one button that matters, and in plain words, anything standing in its way. */
@Composable
internal fun StartPanel(state: OperatorUiState, actions: OperatorActions) {
    ConsolePanel("Operator") {
        Button(
            onClick = if (state.inSession) actions.onStopListening else actions.onStart,
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).testTag("start"),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.inSession) OperatorColors.Alert else OperatorColors.Amber,
                contentColor = OperatorColors.Background,
            ),
        ) { Text(if (state.inSession) "STOP" else "START", style = MaterialTheme.typography.titleMedium) }
        Spacer(Modifier.height(10.dp))
        Text(readiness(state), style = MaterialTheme.typography.bodyMedium, color = OperatorColors.Cream, modifier = Modifier.testTag("readiness"))
        ComputerAddress(state, actions)
    }
}

/** One line: what is wrong if anything is, or else what to do next. */
internal fun readiness(state: OperatorUiState): String = when {
    state.connection.reach == Reach.NOT_PAIRED -> "This phone is not paired. Install the app again from your computer."
    state.connection.reach == Reach.NOT_FOUND -> "Can't find your computer. Check that Operator is running on it and that both are on the same Wi-Fi."
    !state.inSession && !state.microphonePermissionGranted -> "Tap START and allow the microphone."
    !state.inSession -> "Put the glasses on and tap START."
    state.operator.muted -> "Muted."
    state.listen.error != null -> state.listen.error
    state.connection.reach == Reach.LOOKING -> "Looking for your computer."
    else -> "Say \"Hey Operator\"" + (state.listen.route?.let { ". Listening through $it. " } ?: ". ") + whatIsSent(state)
}

/** Which of the two is happening to what is said nearby. */
internal fun whatIsSent(state: OperatorUiState): String = when {
    state.ambient.enabled -> "Active Operator is on, so what is said around you is sent to be transcribed."
    state.namesSpottedOnPhone -> "Nothing you say leaves the phone until it hears \"Operator\"."
    else -> "This phone cannot listen for the name itself, so what is said around you is sent to be transcribed."
}

@Composable
private fun ComputerAddress(state: OperatorUiState, actions: OperatorActions) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }
    if (!editing) {
        TextButton(onClick = { typed = (state.connection.typed ?: state.connection.address).orEmpty(); editing = true }, modifier = Modifier.testTag("address")) {
            Text("Computer: ${state.connection.address ?: "not found yet"}", style = MaterialTheme.typography.bodySmall, color = OperatorColors.CreamDim)
        }
        return
    }
    OutlinedTextField(
        value = typed,
        onValueChange = { typed = it },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("address-box"),
        label = { Text("Address shown by start-operator") },
        placeholder = { Text("192.168.1.20") },
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = OperatorColors.Cream),
    )
    TextButton(onClick = { if (state.connection.typed == null && typed == state.connection.address || actions.onSetAddress(typed)) editing = false }, modifier = Modifier.testTag("address-save")) {
        Text("SAVE", color = OperatorColors.Amber)
    }
}
