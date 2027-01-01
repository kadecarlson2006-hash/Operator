package com.operator.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.operator.app.front.Face
import com.operator.app.front.Now
import com.operator.app.front.untilNamed
import com.operator.app.ui.theme.OperatorColors

enum class Step { MICROPHONE, GLASSES, SAY_IT }

data class FirstRunActions(
    val onAllow: () -> Unit = {},
    val onPhoneSettings: () -> Unit = {},
    val onBluetoothSettings: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onDone: () -> Unit = {},
)

/** Three steps, one button each. [answered] once the user has heard a reply. */
@Composable
internal fun FirstRun(step: Step, now: Now, level: () -> Float, still: Boolean, answered: Boolean, spotsName: Boolean, home: HomeActions, actions: FirstRunActions) {
    BoxWithConstraints(Modifier.fillMaxSize().background(OperatorColors.Background).safeDrawingPadding()) {
        val tall = maxHeight
        val orb = minOf(maxWidth * 0.6f, maxHeight * 0.34f, 240.dp)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = tall).padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (step) {
                Step.MICROPHONE -> {
                    Explain("Let Operator hear you", "It listens for its name through your glasses. ${untilNamed(spotsName)}\n\nYour phone will ask about the microphone, nearby devices and notifications.")
                    if (now.microphoneBlocked) Explain("", "Your phone won't ask about the microphone again. Allow it in the phone's settings, under Permissions.")
                    if (now.microphoneBlocked) Main("Open phone settings", actions.onPhoneSettings) else Main("Allow", actions.onAllow)
                }
                Step.GLASSES -> {
                    Explain("Put your glasses on", now.glasses?.let { "$it is connected." } ?: "They should connect to your phone by themselves, as they do for music and calls. This screen will notice.")
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (now.glasses != null) Main("Next", actions.onNext) else {
                            Main("Open Bluetooth settings", actions.onBluetoothSettings)
                            Second("Use the phone for now", actions.onNext)
                        }
                    }
                }
                Step.SAY_IT -> {
                    Explain("Say “Hey Operator, can you hear me?”", if (answered) "That works. You're all set." else if (now.face == Face.LISTENING) "Say it out loud, as you would to a person." else if (now.inSession) now.words else "Tap the circle to start.")
                    Orb(now, level, still, onTap = { home.tap(now) }, onLongPress = home.onStopListening, size = orb)
                    if (answered) Main("Done", actions.onDone) else Second("Skip", actions.onDone)
                }
            }
        }
    }
}

@Composable
private fun Explain(title: String, text: String) = Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
    if (title.isNotEmpty()) Text(title, style = MaterialTheme.typography.headlineSmall, color = OperatorColors.Cream, modifier = Modifier.semantics { heading() })
    Text(text, style = MaterialTheme.typography.bodyLarge, color = OperatorColors.CreamDim, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun Main(label: String, onClick: () -> Unit) =
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("main")) { Text(label, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }

@Composable
private fun Second(label: String, onClick: () -> Unit) =
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp).testTag("second")) { Text(label, style = MaterialTheme.typography.bodyLarge, color = OperatorColors.CreamDim) }
