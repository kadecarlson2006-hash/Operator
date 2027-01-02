package com.operator.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.operator.app.R
import com.operator.app.decision.DecisionState
import com.operator.app.front.Face
import com.operator.app.front.Now
import com.operator.app.front.Tap
import com.operator.app.ui.theme.OperatorColors
import kotlinx.coroutines.delay

/** What the front screen can ask for. */
data class HomeActions(
    val onStart: () -> Unit = {},
    val onAsk: () -> Unit = {},
    val onStopSpeaking: () -> Unit = {},
    val onStopListening: () -> Unit = {},
    val onToggleMute: () -> Unit = {},
    val onVerdict: (String) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onPhoneSettings: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onUsePhone: () -> Unit = {},
    val onCancel: () -> Unit = {},
)

internal fun HomeActions.tap(now: Now) = when (now.tap) {
    Tap.START -> if (now.microphoneBlocked) onPhoneSettings() else onStart()
    Tap.ASK -> onAsk()
    Tap.STOP -> onStopSpeaking()
    Tap.UNMUTE -> onToggleMute()
    Tap.RETRY -> onRetry()
    Tap.USE_PHONE -> onUsePhone()
    Tap.CANCEL -> onCancel()
    Tap.NOTHING -> Unit
}

/** The one screen: the orb, one line of words, and what was last said. */
@Composable
internal fun HomeScreen(now: Now, level: () -> Float, last: DecisionState, still: Boolean, actions: HomeActions, refused: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxSize().background(OperatorColors.Background).safeDrawingPadding()) {
        val tall = maxHeight
        val orb = minOf(maxWidth * 0.72f, maxHeight * 0.42f, 300.dp)
        // Scrolls only when large text needs more room than there is. Stop and Settings never scroll away.
        Column(
            Modifier.fillMaxWidth().padding(bottom = BOTTOM).verticalScroll(rememberScrollState()).heightIn(min = tall - BOTTOM).padding(horizontal = 20.dp).padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            val mute = @Composable { if (now.inSession && now.face != Face.ON_CALL) MuteButton(now.muted, actions.onToggleMute) }
            // In large text there is no room for the two of them side by side.
            if (LocalDensity.current.fontScale >= LARGE_TEXT) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { GlassesChip(now.glasses); mute() }
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                GlassesChip(now.glasses, Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(12.dp))
                mute()
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 16.dp)) {
                Orb(now, level, still, onTap = { actions.tap(now) }, onLongPress = actions.onStopListening, size = orb)
                WordsLine(now, still, Modifier.padding(top = 20.dp))
            }
            Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // Room is kept for it, so that the orb stays where it is when an answer comes.
                Box(Modifier.fillMaxWidth().heightIn(min = 130.dp), contentAlignment = Alignment.BottomCenter) { LastExchange(last.said ?: last, actions.onVerdict) }
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(min = BOTTOM), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            if (now.inSession) Quiet("Stop listening", "stop", actions.onStopListening)
            // Somebody who never opens Settings would otherwise never learn that the phone refused something.
            Quiet(if (refused) "Settings · needs a permission" else "Settings", "settings", actions.onOpenSettings, marked = refused)
        }
    }
}

private val BOTTOM = 64.dp
private const val LARGE_TEXT = 1.5f

@Composable
private fun Quiet(label: String, tag: String, onClick: () -> Unit, marked: Boolean = false) = TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp).testTag(tag)) {
    Text(label, style = MaterialTheme.typography.bodyLarge, color = if (marked) OperatorColors.Amber else OperatorColors.CreamDim, maxLines = 1)
}

/** The one line under the orb. It changes with the orb, on the same curve. */
@Composable
internal fun WordsLine(now: Now, still: Boolean, modifier: Modifier = Modifier) {
    Crossfade(now.words to now.face, modifier, animationSpec = changing(still), label = "words") { (words, face) ->
        Text(
            words,
            style = MaterialTheme.typography.headlineSmall,
            color = if (face == Face.TROUBLE) OperatorColors.Amber else OperatorColors.Cream,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("words"),
        )
    }
}

@Composable
private fun GlassesChip(name: String?, modifier: Modifier = Modifier) {
    Row(
        modifier.background(OperatorColors.Surface, RoundedCornerShape(24.dp)).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp).testTag("glasses"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size(10.dp).background(if (name != null) OperatorColors.Amber else OperatorColors.Outline, CircleShape))
        Text(name ?: "No glasses", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, color = if (name != null) OperatorColors.Cream else OperatorColors.CreamDim, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun MuteButton(muted: Boolean, onToggle: () -> Unit) {
    Button(
        onClick = onToggle,
        modifier = Modifier.heightIn(min = 48.dp).testTag("mute"),
        border = if (muted) null else BorderStroke(1.dp, OperatorColors.CreamDim),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (muted) OperatorColors.Cream else OperatorColors.SurfaceRaised,
            contentColor = if (muted) OperatorColors.Background else OperatorColors.Cream,
        ),
    ) {
        Icon(painterResource(if (muted) R.drawable.ic_mic_off else R.drawable.ic_listening), contentDescription = null, modifier = Modifier.size(20.dp))
        Text(if (muted) "Unmute" else "Mute", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}

/** What was asked and what was said, for a minute. */
@Composable
private fun LastExchange(last: DecisionState, onVerdict: (String) -> Unit) {
    // By the clock, so turning the phone or coming back to the screen does not begin the minute again.
    fun left() = last.spokenAt + CAPTION_MILLIS - System.currentTimeMillis()
    var faded by remember(last.spokenAt) { mutableStateOf(left() <= 0) }
    LaunchedEffect(last.spokenAt) { delay(left().coerceAtLeast(0)); faded = true }
    AnimatedVisibility(visible = last.spoken != null && !faded, enter = fadeIn(), exit = fadeOut()) {
        Column(Modifier.fillMaxWidth().background(OperatorColors.Surface, RoundedCornerShape(16.dp)).padding(16.dp).testTag("captions")) {
            last.asked?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = OperatorColors.CreamDim) }
            Text(last.spoken.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = OperatorColors.Cream, modifier = Modifier.padding(top = 4.dp))
            if (!last.judgeable) return@Column
            if (last.feedbackSent != null) {
                Text("Thanks.", style = MaterialTheme.typography.bodyMedium, color = OperatorColors.CreamDim, modifier = Modifier.padding(top = 8.dp))
            } else {
                Row(Modifier.align(Alignment.End)) {
                    IconButton(onClick = { onVerdict("HELPFUL") }, modifier = Modifier.size(48.dp).testTag("good")) { Icon(painterResource(R.drawable.ic_thumb_up), "Good answer", tint = OperatorColors.CreamDim) }
                    IconButton(onClick = { onVerdict(if (last.asked == null) "UNWANTED" else "WRONG") }, modifier = Modifier.size(48.dp).testTag("bad")) { Icon(painterResource(R.drawable.ic_thumb_down), "Bad answer", tint = OperatorColors.CreamDim) }
                }
            }
        }
    }
}

private const val CAPTION_MILLIS = 60_000L
