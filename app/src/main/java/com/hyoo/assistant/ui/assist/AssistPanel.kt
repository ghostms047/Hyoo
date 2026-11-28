package com.hyoo.assistant.ui.assist

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.R
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Choice
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.speech.SpeechAvailability
import com.hyoo.assistant.speech.SpeechChannel
import com.hyoo.assistant.ui.AssistStage
import com.hyoo.assistant.ui.AssistUiState
import com.hyoo.assistant.ui.components.HyooEyes
import com.hyoo.assistant.ui.components.HyooEyesState
import com.hyoo.assistant.ui.components.HyooGlow
import com.hyoo.assistant.ui.components.HyooTextField
import com.hyoo.assistant.ui.theme.HyooMuted
import com.hyoo.assistant.ui.theme.HyooSuccess
import com.hyoo.assistant.ui.theme.HyooTeal
import com.hyoo.assistant.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch

/**
 * The floating assistant: a small card that materialises over the current app.
 *
 * Nothing fills the screen. The card only grows when it has something to show
 * (a confirmation, a choice, a permission request), and the eyes plus the glow
 * always reflect the real assistant state.
 */
@Composable
fun AssistPanel(
    state: AssistUiState,
    onSubmit: (String) -> Unit,
    onMic: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onChoose: (Choice) -> Unit,
    onRunSpec: (CommandSpec) -> Unit,
    onOpenPermission: (Capability) -> Unit,
    onClose: () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var drag by remember { mutableFloatStateOf(0f) }
    val dragAnimated by animateFloatAsState(drag, label = "assistant-drag")
    val entrance = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }

    fun dismiss() {
        if (closing) return
        closing = true
        scope.launch {
            if (reduceMotion) entrance.snapTo(0f) else entrance.animateTo(0f, tween(170))
            onClose()
        }
    }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            entrance.snapTo(1f)
        } else {
            entrance.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
    }

    val stage = state.stage
    val listening = stage is AssistStage.Listening || state.micActive
    val eyes = when {
        state.speaking -> HyooEyesState.SPEAKING
        stage is AssistStage.Listening -> HyooEyesState.LISTENING
        stage is AssistStage.Working -> HyooEyesState.PROCESSING
        stage is AssistStage.Responding -> if (stage.success) HyooEyesState.SUCCESS else HyooEyesState.ERROR
        stage is AssistStage.NeedsPermission || stage is AssistStage.Unknown -> HyooEyesState.ERROR
        else -> HyooEyesState.IDLE
    }

    val title = when (stage) {
        is AssistStage.Listening -> stringResource(R.string.listening)
        is AssistStage.Working -> stringResource(R.string.assistant_working)
        is AssistStage.Responding -> stage.message.get(state.lang)
        is AssistStage.AskingConfirm -> stringResource(R.string.confirm_title)
        is AssistStage.AskingParam -> stage.prompt.get(state.lang)
        is AssistStage.AskingChoice -> stage.prompt.get(state.lang)
        is AssistStage.NeedsPermission -> stringResource(R.string.permission_needed)
        is AssistStage.Unknown -> stringResource(R.string.error_no_command)
        AssistStage.Idle -> "Hyoo"
    }

    val subtitle = when (stage) {
        is AssistStage.Listening ->
            stage.partial.ifBlank { stringResource(R.string.say_command) }
        is AssistStage.Working -> stage.label?.get(state.lang)
        is AssistStage.Responding -> stage.detail?.get(state.lang)
        else -> null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Tapping the app behind dismisses Hyoo; the app itself stays visible.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { dismiss() },
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = entrance.value
                    val scale = 0.86f + 0.14f * entrance.value
                    scaleX = scale
                    scaleY = scale
                    translationY = (1f - entrance.value) * 30.dp.toPx() + dragAnimated
                },
        ) {
            HyooGlow(state = eyes, modifier = Modifier.fillMaxWidth()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    shape = RoundedCornerShape(30.dp),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                    ),
                    shadowElevation = 18.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 4.dp)
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragEnd = {
                                            if (drag > 140f) dismiss() else drag = 0f
                                        },
                                        onDragCancel = { drag = 0f },
                                    ) { _, amount ->
                                        drag = (drag + amount).coerceAtLeast(0f)
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HyooGlow(state = eyes, modifier = Modifier.size(56.dp)) {
                                HyooEyes(state = eyes, size = 38)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HyooMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                } else if (stage is AssistStage.Idle || listening) {
                                    SpeechBadge(state.speechStatus, state.lang)
                                }
                            }
                            IconButton(onClick = onMic) {
                                Icon(
                                    imageVector = if (listening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = stringResource(
                                        if (listening) R.string.mic_stop else R.string.mic_label,
                                    ),
                                    tint = if (listening) HyooTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { dismiss() }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        val interactive = stage !is AssistStage.Idle &&
                            stage !is AssistStage.Listening &&
                            stage !is AssistStage.Responding
                        if (interactive) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 300.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StageContent(
                                    state = state,
                                    onSubmit = onSubmit,
                                    onConfirm = onConfirm,
                                    onCancel = onCancel,
                                    onChoose = onChoose,
                                    onRunSpec = onRunSpec,
                                    onOpenPermission = onOpenPermission,
                                )
                            }
                        }

                        if (stage is AssistStage.Idle || stage is AssistStage.Listening) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HyooTextField(
                                    value = text,
                                    onValueChange = { text = it },
                                    placeholder = stringResource(R.string.type_instead),
                                    onSend = {
                                        if (text.isNotBlank()) {
                                            onSubmit(text)
                                            text = ""
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (listening) {
                                Text(
                                    text = stringResource(R.string.listening_privacy),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HyooMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 10.dp),
                                )
                            } else {
                                Spacer(Modifier.padding(bottom = 6.dp))
                            }
                        } else {
                            Spacer(Modifier.padding(bottom = 10.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Small, honest indicator of where recognition is happening. */
@Composable
private fun SpeechBadge(availability: SpeechAvailability, lang: Lang) {
    val (color, label) = when (availability.channel) {
        SpeechChannel.ON_DEVICE -> HyooSuccess to stringResource(R.string.speech_offline)
        SpeechChannel.SYSTEM -> HyooTeal to stringResource(R.string.speech_system)
        SpeechChannel.ONLINE -> HyooTeal to stringResource(R.string.speech_online)
        SpeechChannel.NONE -> HyooMuted to stringResource(R.string.speech_unavailable)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = HyooMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
