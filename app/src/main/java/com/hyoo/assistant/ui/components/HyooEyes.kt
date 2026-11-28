package com.hyoo.assistant.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.random.Random

/** What Hyoo is doing right now, expressed by the two eyes. */
enum class HyooEyesState { IDLE, LISTENING, PROCESSING, SPEAKING, SUCCESS, ERROR }

/**
 * Hyoo's face: two green eyes that behave like a small, calm assistant.
 *
 * Everything is drawn on one [Canvas] and driven by three cheap animations —
 * a randomized blink loop, a slow gaze loop and one pulse — so it stays smooth
 * on mid-range phones. When reduced motion is requested, on battery saver or
 * while the window is hidden (`active = false`), the eyes settle into a static
 * resting expression instead of animating.
 */
@Composable
fun HyooEyes(
    state: HyooEyesState = HyooEyesState.IDLE,
    modifier: Modifier = Modifier,
    size: Int = 44,
    active: Boolean = true,
) {
    val reduceMotion = LocalReduceMotion.current
    val animate = active && !reduceMotion

    val blink = remember { Animatable(0f) }
    val gazeX = remember { Animatable(0f) }
    val gazeY = remember { Animatable(0f) }
    val transition = rememberInfiniteTransition(label = "hyoo-eyes")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    HyooEyesState.PROCESSING -> 900
                    HyooEyesState.SPEAKING -> 380
                    HyooEyesState.LISTENING -> 1_400
                    else -> 3_200
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eye-pulse",
    )
    val breath = if (animate) pulse else 0f

    // Natural, bounded blinking — never a fixed robotic rhythm.
    LaunchedEffect(state, animate) {
        if (!animate) {
            blink.snapTo(0f)
            return@LaunchedEffect
        }
        if (state == HyooEyesState.SUCCESS) {
            blink.animateTo(0.75f, tween(110))
            delay(90)
            blink.animateTo(0f, tween(200))
        }
        while (isActive) {
            delay(Random.nextLong(2_300, 6_900))
            blink.animateTo(1f, tween(70, easing = LinearEasing))
            delay(Random.nextLong(40, 110))
            blink.animateTo(0f, tween(150, easing = LinearEasing))
        }
    }

    // Subtle looking around; each state has its own range and tempo.
    LaunchedEffect(state, animate) {
        if (!animate) {
            gazeX.snapTo(0f)
            gazeY.snapTo(0f)
            return@LaunchedEffect
        }
        while (isActive) {
            val rangeX = when (state) {
                HyooEyesState.PROCESSING -> 0.55f
                HyooEyesState.SPEAKING -> 0.2f
                HyooEyesState.LISTENING -> 0.22f
                HyooEyesState.ERROR -> 0.08f
                else -> 0.3f
            }
            val rangeY = if (state == HyooEyesState.ERROR) 0.35f else 0.18f
            val targetX = (Random.nextFloat() * 2f - 1f) * rangeX
            val targetY = (Random.nextFloat() * 2f - 1f) * rangeY +
                if (state == HyooEyesState.LISTENING) -0.12f else 0f
            gazeX.animateTo(targetX, tween(Random.nextInt(380, 720), easing = FastOutSlowInEasing))
            gazeY.animateTo(targetY, tween(Random.nextInt(380, 720), easing = FastOutSlowInEasing))
            delay(Random.nextLong(1_300, 4_200))
        }
    }

    val color = when (state) {
        HyooEyesState.ERROR -> HyooError
        HyooEyesState.SUCCESS -> HyooSuccess
        else -> HyooTeal
    }

    Canvas(modifier = modifier.size(size.dp)) {
        val eyeWidth = this.size.width * 0.26f
        val maxHeight = this.size.height * 0.46f
        val open = 1f - blink.value.coerceIn(0f, 1f)
        val baseHeight = when (state) {
            HyooEyesState.LISTENING -> maxHeight * 1.04f
            HyooEyesState.PROCESSING -> maxHeight * (0.78f + breath * 0.06f)
            HyooEyesState.SPEAKING -> maxHeight * (0.82f + breath * 0.16f)
            HyooEyesState.SUCCESS -> maxHeight * 0.9f
            HyooEyesState.ERROR -> maxHeight * 0.6f
            HyooEyesState.IDLE -> maxHeight * (1f + breath * 0.02f)
        }
        // A closed eyelid is a thin line, not a gap.
        val height = (baseHeight * (0.18f + 0.82f * open)).coerceAtLeast(eyeWidth * 0.14f)
        val gap = this.size.width * 0.15f
        val totalWidth = eyeWidth * 2 + gap
        val centerX = this.size.width / 2f
        val centerY = this.size.height / 2f
        val shiftX = gazeX.value * eyeWidth * 0.24f
        val shiftY = gazeY.value * baseHeight * 0.18f
        val startX = centerX - totalWidth / 2f + shiftX
        val top = centerY - height / 2f + shiftY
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

        // A soft darker iris makes the gaze readable without a cartoon look.
        if (open > 0.35f && height > eyeWidth * 0.5f) {
            val irisWidth = eyeWidth * 0.34f
            val irisHeight = height * 0.46f
            val irisColor = Color(0xFF06201B).copy(alpha = 0.42f)
            val irisRadius = CornerRadius(irisWidth / 2f, irisWidth / 2f)
            drawRoundRect(
                color = irisColor,
                topLeft = Offset(
                    startX + eyeWidth / 2f - irisWidth / 2f + shiftX * 0.5f,
                    top + height / 2f - irisHeight / 2f,
                ),
                size = Size(irisWidth, irisHeight),
                cornerRadius = irisRadius,
            )
            drawRoundRect(
                color = irisColor,
                topLeft = Offset(
                    startX + eyeWidth + gap + eyeWidth / 2f - irisWidth / 2f + shiftX * 0.5f,
                    top + height / 2f - irisHeight / 2f,
                ),
                size = Size(irisWidth, irisHeight),
                cornerRadius = irisRadius,
            )
        }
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
