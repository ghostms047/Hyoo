package com.hyoo.assistant.ui.assist

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.R
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Choice
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.ui.AssistStage
import com.hyoo.assistant.ui.AssistUiState
import com.hyoo.assistant.ui.components.HyooTextField
import com.hyoo.assistant.ui.components.MicButton
import com.hyoo.assistant.ui.components.StatusPill
import com.hyoo.assistant.ui.theme.HyooMuted
import com.hyoo.assistant.ui.theme.HyooTeal
import kotlin.math.roundToInt

/**
 * The floating assistant: a draggable bottom panel over the current app. The
 * screen behind stays visible; nothing dims or takes over the display.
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
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val offset by animateFloatAsState(targetValue = dragOffset, label = "panel-offset")
    var text by remember { mutableStateOf("") }
    val lang = state.lang
    val listening = state.stage is AssistStage.Listening || state.micActive
    val hasContent = state.stage !is AssistStage.Idle || text.isNotEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .offset { IntOffset(0, offset.roundToInt()) }
                .statusBarsPadding(),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 18.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                            .pointerInput(Unit) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    val next = (dragOffset + dragAmount).coerceIn(-260f, 520f)
                                    dragOffset = if (next > 300f) 520f else next
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outline),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(HyooTeal, MaterialTheme.colorScheme.secondary)),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = androidx.compose.ui.graphics.Color(0xFF06201B),
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("Hyoo", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                text = stringResource(
                                    if (listening) R.string.listening else R.string.status_ready,
                                ),
                                active = listening,
                            )
                            IconButton(onClick = onClose) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 430.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (state.stage is AssistStage.Idle && !listening) {
                            Text(
                                text = stringResource(R.string.greeting),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        StageContent(
                            state = state,
                            onSubmit = onSubmit,
                            onConfirm = onConfirm,
                            onCancel = onCancel,
                            onChoose = onChoose,
                            onRunSpec = onRunSpec,
                            onOpenPermission = onOpenPermission,
                        )
                        if (state.stage is AssistStage.Idle && !hasContent) {
                            Text(
                                text = stringResource(R.string.tap_to_speak),
                                style = MaterialTheme.typography.bodySmall,
                                color = HyooMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        MicButton(
                            active = listening,
                            enabled = true,
                            onClick = onMic,
                            size = 66,
                        )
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = HyooMuted,
                                modifier = Modifier.size(11.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.listening_privacy),
                                style = MaterialTheme.typography.labelSmall,
                                color = HyooMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}
