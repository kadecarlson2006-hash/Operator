package com.operator.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.operator.app.backend.Connection
import com.operator.app.backend.Reach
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

/** Three steps on the same screen as afterwards: the orb, a line about it, and one button that stays put. [answered] once the user has heard a reply. */
@Composable
internal fun FirstRun(
    step: Step, now: Now, level: () -> Float, still: Boolean, answered: Boolean, spotsName: Boolean, home: HomeActions, actions: FirstRunActions,
    connection: Connection = Connection(null), onSetAddress: (String) -> Boolean = { true },
) {
    val lost = step == Step.SAY_IT && !answered && now.inSession && (now.reach == Reach.NOT_FOUND || now.reach == Reach.NOT_PAIRED)
    // Nothing said now would be answered, so it does not ask for anything to be said.
    val busy = now.face == Face.THINKING || now.face == Face.LISTENING && (now.settling || now.reach == Reach.LOOKING || now.reach == Reach.UNKNOWN)
    val title = when (step) {
        Step.MICROPHONE -> "Let Operator hear you"
        Step.GLASSES -> if (now.glasses != null) "Your glasses are on" else "Put your glasses on"
        Step.SAY_IT -> when {
            answered -> "You're all set"
            lost -> "Find your computer"
            !now.inSession -> if (now.microphoneBlocked) "Operator can't hear you yet" else "Tap the circle to start"
            busy -> now.words
            now.face == Face.MUTED -> "Operator is muted"
            now.face == Face.ON_CALL -> "You're on a call"
            now.face == Face.TROUBLE -> "Operator can't hear you yet"
            else -> "Say “Hey Operator, can you hear me?”"
        }
    }
    val text = when (step) {
        Step.MICROPHONE ->
            if (now.microphoneBlocked) "Your phone won't ask about the microphone again. Allow it in the phone's settings, under Permissions."
            else "It listens for its name through your glasses. ${untilNamed(spotsName)}\n\nYour phone will ask about the microphone, nearby devices and notifications."
        Step.GLASSES -> now.glasses?.let { "$it is connected." } ?: "They connect to your phone by themselves, as they do for music and calls. This screen will notice.\n\nWithout them Operator uses the phone, and answers out loud."
        Step.SAY_IT -> when {
            answered -> "That was Operator. From here on, just say its name."
            lost || now.face == Face.TROUBLE -> now.words
            now.face == Face.LISTENING && now.glasses != null && !now.settling -> "Out loud, as you would to a person."
            !now.inSession -> if (now.microphoneBlocked) "The microphone is off for Operator. Tap the circle, and allow it in your phone's settings." else ""
            busy -> ""
            else -> now.words
        }
    }
    // Before the last step the orb only shows how far along things are.
    val shown = when (step) {
        Step.MICROPHONE -> Now()
        Step.GLASSES -> Now(glasses = now.glasses)
        Step.SAY_IT -> now
    }
    Column(Modifier.fillMaxSize().background(OperatorColors.Background).safeDrawingPadding()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val tall = maxHeight
            val orb = minOf(maxWidth * 0.6f, maxHeight * 0.38f, 260.dp)
            val scroll = rememberScrollState()
            Column(
                Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = tall).padding(24.dp),
                // The dots and the orb stay where they are from step to step; only the words change.
                verticalArrangement = Arrangement.spacedBy(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.clearAndSetSemantics { contentDescription = "Step ${step.ordinal + 1} of ${Step.entries.size}" }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Step.entries.forEach { Spacer(Modifier.size(width = if (it == step) 24.dp else 8.dp, height = 8.dp).background(if (it.ordinal <= step.ordinal) OperatorColors.Amber else OperatorColors.Outline, CircleShape)) }
                }
                if (step == Step.SAY_IT) Orb(shown, level, still, onTap = { home.tap(now) }, onLongPress = home.onStopListening, size = orb)
                else Box(Modifier.clearAndSetSemantics { }) { Orb(shown, { 0f }, still, onTap = {}, onLongPress = {}, size = orb) }
                Crossfade(title to text, animationSpec = changing(still), label = "step") { (said, more) ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(said, style = MaterialTheme.typography.headlineSmall, color = OperatorColors.Cream, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
                        if (more.isNotEmpty()) Text(more, style = MaterialTheme.typography.bodyLarge, color = OperatorColors.CreamDim, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                    }
                }
                if (lost) Column(Modifier.fillMaxWidth()) { Address(connection, onSetAddress) }
            }
            // The words fade out at the edge while there are more of them below it.
            if (scroll.canScrollForward) Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(48.dp).background(Brush.verticalGradient(listOf(Color.Transparent, OperatorColors.Background))))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).heightIn(min = 140.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
            when (step) {
                Step.MICROPHONE -> if (now.microphoneBlocked) Main("Open phone settings", actions.onPhoneSettings) else Main("Allow", actions.onAllow)
                Step.GLASSES -> if (now.glasses != null) Main("Next", actions.onNext) else {
                    Main("Open Bluetooth settings", actions.onBluetoothSettings)
                    Second("Use the phone for now", actions.onNext)
                }
                Step.SAY_IT -> if (answered) Main("Done", actions.onDone) else {
                    if (lost) Main("Try again", home.onRetry)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        if (now.inSession) Second("Stop listening", home.onStopListening, tag = "stop")
                        Second("Skip", actions.onDone)
                    }
                }
            }
        }
    }
}

@Composable
private fun Main(label: String, onClick: () -> Unit) =
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("main")) { Text(label, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }

@Composable
private fun Second(label: String, onClick: () -> Unit, tag: String = "second") =
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp).testTag(tag)) { Text(label, style = MaterialTheme.typography.bodyLarge, color = OperatorColors.CreamDim) }
