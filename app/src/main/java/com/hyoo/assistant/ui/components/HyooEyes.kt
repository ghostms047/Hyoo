package com.hyoo.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.ui.theme.HyooError
import com.hyoo.assistant.ui.theme.HyooSuccess
import com.hyoo.assistant.ui.theme.HyooTeal
import com.hyoo.assistant.ui.theme.LocalReduceMotion

/** What Hyoo is doing, expressed by the two eyes. */
enum class HyooEyesState { IDLE, LISTENING, PROCESSING, SPEAKING, SUCCESS, ERROR }

/**
 * Hyoo's visual identity: two simple green eyes. Restrained on purpose — no
 * glow, no sci-fi chrome. The shape carries the state: wide while listening,
 * narrow while working, a slow blink when idle.
 */
@Composable
fun HyooEyes(
    state: HyooEyesState = HyooEyesState.IDLE,
    modifier: Modifier = Modifier,
    size: Int = 44,
) {
    val reduceMotion = LocalReduceMotion.current
    val transition = rememberInfiniteTransition(label = "hyoo-eyes")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == HyooEyesState.PROCESSING) 520 else 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eye-pulse",
    )
    val blinkAmount = if (reduceMotion) 0f else pulse

    val color = when (state) {
        HyooEyesState.ERROR -> HyooError
        HyooEyesState.SUCCESS -> HyooSuccess
        else -> HyooTeal
    }

    Canvas(modifier = modifier.size(size.dp)) {
        val eyeWidth = this.size.width * 0.24f
        val baseHeight = this.size.height * 0.42f
        val height = when (state) {
            HyooEyesState.LISTENING -> baseHeight * 1.08f
            HyooEyesState.PROCESSING -> baseHeight * (0.55f + blinkAmount * 0.12f)
            HyooEyesState.SPEAKING -> baseHeight * (0.85f + blinkAmount * 0.2f)
            HyooEyesState.SUCCESS -> baseHeight * 0.8f
            HyooEyesState.ERROR -> baseHeight * 0.62f
            HyooEyesState.IDLE -> baseHeight * (1f - blinkAmount * 0.1f)
        }
        val gap = this.size.width * 0.14f
        val totalWidth = eyeWidth * 2 + gap
        val startX = (this.size.width - totalWidth) / 2f
        val top = (this.size.height - height) / 2f
        val radius = CornerRadius(eyeWidth / 2f, eyeWidth / 2f)
        drawRoundRect(
            color = color,
            topLeft = Offset(startX, top),
            size = Size(eyeWidth, height),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(startX + eyeWidth + gap, top),
            size = Size(eyeWidth, height),
            cornerRadius = radius,
        )
    }
}

/** Maps an assistant stage name to an eye state, for callers that only have a label. */
fun hyooEyesFor(stage: String?): HyooEyesState = when (stage) {
    "listening" -> HyooEyesState.LISTENING
    "working" -> HyooEyesState.PROCESSING
    "speaking" -> HyooEyesState.SPEAKING
    "success" -> HyooEyesState.SUCCESS
    "error" -> HyooEyesState.ERROR
    else -> HyooEyesState.IDLE
}