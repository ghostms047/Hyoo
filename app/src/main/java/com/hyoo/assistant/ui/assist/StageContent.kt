package com.hyoo.assistant.ui.assist

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.R
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Choice
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.ui.AssistStage
import com.hyoo.assistant.ui.AssistUiState
import com.hyoo.assistant.ui.components.HyooTextField
import com.hyoo.assistant.ui.components.PrimaryButton
import com.hyoo.assistant.ui.components.SecondaryButton
import com.hyoo.assistant.ui.components.StageIcon
import com.hyoo.assistant.ui.components.WorkingIndicator
import com.hyoo.assistant.ui.theme.HyooError
import com.hyoo.assistant.ui.theme.HyooMuted
import com.hyoo.assistant.ui.theme.HyooTeal

/**
 * Renders whatever the pipeline is currently doing. Shared by the full home
 * screen and the floating panel so behaviour and wording stay identical.
 */
@Composable
fun StageContent(
    state: AssistUiState,
    onSubmit: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onChoose: (Choice) -> Unit,
    onRunSpec: (CommandSpec) -> Unit,
    onOpenPermission: (Capability) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = state.lang
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (val stage = state.stage) {
            AssistStage.Idle -> Unit
            is AssistStage.Listening -> {
                Text(
                    text = stage.partial.ifBlank { stringResource(R.string.listening) },
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (stage.partial.isBlank()) HyooMuted else MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = HyooTeal,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.listening_privacy),
                        style = MaterialTheme.typography.bodySmall,
                        color = HyooMuted,
                    )
                }
            }
            is AssistStage.Working -> {
                WorkingIndicator()
                Text(
                    text = stage.label?.get(lang) ?: stringResource(R.string.assistant_working),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is AssistStage.Responding -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StageIcon(stage.success)
                    Column {
                        Text(
                            text = stage.message.get(lang),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        stage.detail?.get(lang)?.takeIf { it.isNotBlank() }?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            is AssistStage.AskingConfirm -> {
                Text(
                    text = stringResource(R.string.confirm_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stage.prompt.get(lang),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                stage.detail?.get(lang)?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = HyooMuted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(stringResource(R.string.confirm), onClick = onConfirm)
                    SecondaryButton(stringResource(R.string.cancel), onClick = onCancel)
                }
            }
            is AssistStage.AskingParam -> {
                Text(
                    text = stage.prompt.get(lang),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                var answer by remember(stage) { mutableStateOf("") }
                HyooTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    placeholder = stringResource(R.string.type_command),
                    onSend = {
                        if (answer.isNotBlank()) {
                            onSubmit(answer)
                            answer = ""
                        }
                    },
                )
            }
            is AssistStage.AskingChoice -> {
                Text(
                    text = stage.prompt.get(lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                stage.choices.take(6).forEach { choice ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .clickable { onChoose(choice) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = choice.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            choice.secondary?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = HyooMuted)
                            }
                        }
                        Text("›", color = HyooTeal, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            is AssistStage.NeedsPermission -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(HyooError.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = HyooError,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = stage.message.get(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(stringResource(R.string.open_settings)) {
                        onOpenPermission(stage.capability)
                    }
                    SecondaryButton(stringResource(R.string.not_now), onClick = onCancel)
                }
            }
            is AssistStage.Unknown -> {
                Text(
                    text = stringResource(R.string.error_no_command),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (stage.suggestions.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.try_these),
                        style = MaterialTheme.typography.bodySmall,
                        color = HyooMuted,
                    )
                    stage.suggestions.forEach { spec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onRunSpec(spec) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = spec.title.get(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = HyooTeal,
                            )
                        }
                    }
                }
            }
        }
    }
}
