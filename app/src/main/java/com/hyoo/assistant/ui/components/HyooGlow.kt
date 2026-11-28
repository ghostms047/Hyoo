package com.hyoo.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.hyoo.assistant.ui.theme.HyooError
import com.hyoo.assistant.ui.theme.HyooSuccess
import com.hyoo.assistant.ui.theme.HyooTeal
import com.hyoo.assistant.ui.theme.LocalReduceMotion

/**
 * A soft, small light behind Hyoo.
 *
 * A single radial gradient with an animated alpha — no blur, no bloom, no
 * shader. Idle breathes slowly, listening lifts a little, processing pulses
 * slower and speaking follows the voice rhythm. The glow is capped at a low
 * alpha so it never washes out the app behind.
 */
@Composable
fun HyooGlow(
    state: HyooEyesState = HyooEyesState.IDLE,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val transition = rememberInfiniteTransition(label = "hyoo-glow")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    HyooEyesState.LISTENING -> 1_500
                    HyooEyesState.PROCESSING -> 2_100
                    HyooEyesState.SPEAKING -> 620
                    HyooEyesState.ERROR -> 520
                    else -> 3_800
                },
                easing = LinearEasing,
            ),
            repeatMode = if (state == HyooEyesState.ERROR) RepeatMode.Restart else RepeatMode.Reverse,
        ),
        label = "glow-wave",
    )
    val baseAlpha = when (state) {
        HyooEyesState.IDLE -> 0.07f
        HyooEyesState.LISTENING -> 0.16f
        HyooEyesState.PROCESSING -> 0.12f
        HyooEyesState.SPEAKING -> 0.14f
        HyooEyesState.SUCCESS -> 0.13f
        HyooEyesState.ERROR -> 0.15f
    }
    val alpha = if (reduceMotion) baseAlpha else baseAlpha * (0.78f + wave * 0.35f)
    val color = when (state) {
        HyooEyesState.ERROR -> HyooError
        HyooEyesState.SUCCESS -> HyooSuccess
        else -> HyooTeal
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            color.copy(alpha = alpha),
                            color.copy(alpha = alpha * 0.35f),
                            Color.Transparent,
                        ),
                    ),
                    CircleShape,
                ),
        )
        content()
    }
}
