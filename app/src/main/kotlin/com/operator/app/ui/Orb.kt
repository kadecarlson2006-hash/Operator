package com.operator.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.operator.app.R
import com.operator.app.front.Face
import com.operator.app.front.Now
import com.operator.app.front.Tap
import com.operator.app.ui.theme.OperatorColors

/** One curve for every change of state. */
private val Ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val CHANGE_MILLIS = 220
private val Grey = Color(0xFF6E6A61)

/**
 * Operator on the screen: what it is doing, and the way to start, ask and stop.
 *
 * [level] is how loud the microphone hears things, 0 to 1, so the user can see they are heard.
 * [still] draws it without moving, for people who have turned animations off.
 */
@Composable
internal fun Orb(now: Now, level: () -> Float, still: Boolean, onTap: () -> Unit, onLongPress: () -> Unit, modifier: Modifier = Modifier, size: Dp = 260.dp) {
    val face = now.face
    val color by animateColorAsState(
        when (face) {
            Face.ASLEEP -> OperatorColors.AmberDim.copy(alpha = 0.55f)
            Face.MUTED -> Grey
            else -> OperatorColors.Amber
        },
        tween(if (still) 0 else CHANGE_MILLIS, easing = Ease), label = "color",
    )
    val core by animateFloatAsState(
        when (face) {
            Face.ASLEEP, Face.MUTED -> 0.50f
            Face.HEARD -> 0.44f
            Face.SPEAKING -> 0.62f
            else -> 0.54f
        } + if (face == Face.LISTENING || face == Face.HEARD) level().coerceIn(0f, 1f) * 0.22f else 0f,
        tween(if (still) 0 else CHANGE_MILLIS, easing = Ease), label = "core",
    )
    // Only what is happening moves: nothing does while asleep, muted or in trouble.
    val moves = !still && face in setOf(Face.LISTENING, Face.THINKING, Face.SPEAKING)
    val wave = if (!moves) 0f else {
        val transition = rememberInfiniteTransition(label = "orb")
        val w by transition.animateFloat(
            0f, 1f,
            when (face) {
                Face.THINKING -> infiniteRepeatable(tween(2_400, easing = LinearEasing))
                Face.SPEAKING -> infiniteRepeatable(tween(420, easing = Ease), RepeatMode.Reverse)
                else -> infiniteRepeatable(tween(3_200, easing = Ease), RepeatMode.Reverse)
            },
            label = "wave",
        )
        w
    }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = now.tap.label.ifEmpty { null },
                onLongClickLabel = if (now.inSession) "Stop listening" else null,
                onLongClick = if (now.inSession) onLongPress else null,
                onClick = { if (now.tap != Tap.NOTHING) onTap() },
            )
            .semantics { contentDescription = "Operator"; stateDescription = now.words }
            .testTag("orb"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val whole = this.size.minDimension / 2
            val swell = when (face) { Face.LISTENING -> wave * 0.03f; Face.SPEAKING -> wave * 0.10f; else -> 0f }
            val inner = whole * (core + swell)
            val glow = when (face) { Face.ASLEEP, Face.MUTED -> 0.10f; Face.HEARD -> 0.55f; Face.SPEAKING -> 0.45f; else -> 0.28f }
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = glow), Color.Transparent), radius = whole), whole)
            drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = if (face == Face.HEARD) 0.9f else 0.55f)), radius = inner), inner)
            when (face) {
                Face.THINKING -> rotate(wave * 360f) {
                    drawCircle(Brush.sweepGradient(listOf(Color.Transparent, OperatorColors.Cream, Color.Transparent)), inner * 1.16f, style = Stroke(whole * 0.035f))
                }
                Face.HEARD -> drawCircle(OperatorColors.Cream, inner * 1.12f, style = Stroke(whole * 0.03f))
                Face.TROUBLE -> drawCircle(OperatorColors.Amber, whole * 0.86f, style = Stroke(whole * 0.05f))
                else -> Unit
            }
        }
        if (face == Face.MUTED) Icon(painterResource(R.drawable.ic_mic_off), contentDescription = null, tint = Color.Black, modifier = Modifier.size(size / 4))
    }
}
