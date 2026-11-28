package com.hyoo.assistant.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.R
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Choice
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.ui.AssistStage
import com.hyoo.assistant.ui.AssistUiState
import com.hyoo.assistant.ui.assist.StageContent
import com.hyoo.assistant.ui.components.EmptyMessage
import com.hyoo.assistant.ui.components.HistoryRow
import com.hyoo.assistant.ui.components.HyooTextField
import com.hyoo.assistant.ui.components.MicButton
import com.hyoo.assistant.ui.components.QuickChip
import com.hyoo.assistant.ui.components.SectionTitle
import com.hyoo.assistant.ui.components.StatusPill
import com.hyoo.assistant.ui.components.SuggestionCard
import com.hyoo.assistant.ui.theme.HyooMuted

@Composable
fun HomeScreen(
    state: AssistUiState,
    quickActions: List<CommandSpec>,
    commandCount: Int,
    onMic: () -> Unit,
    onSubmit: (String) -> Unit,
    onSuggestion: (CommandSpec) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onChoose: (Choice) -> Unit,
    onOpenPermission: (Capability) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val lang = state.lang
    var text by remember { mutableStateOf("") }
    val listening = state.stage is AssistStage.Listening || state.micActive
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Hyoo", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                    text = stringResource(
                        if (!state.micGranted) R.string.status_needs_setup else R.string.status_ready,
                    ),
                    active = state.micGranted,
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.greeting),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MicButton(
                active = listening,
                enabled = true,
                onClick = onMic,
                size = 96,
                eyesState = when (val stage = state.stage) {
                    is AssistStage.Listening -> com.hyoo.assistant.ui.components.HyooEyesState.LISTENING
                    is AssistStage.Working -> com.hyoo.assistant.ui.components.HyooEyesState.PROCESSING
                    is AssistStage.Responding -> if (stage.success) {
                        com.hyoo.assistant.ui.components.HyooEyesState.SUCCESS
                    } else {
                        com.hyoo.assistant.ui.components.HyooEyesState.ERROR
                    }
                    else -> com.hyoo.assistant.ui.components.HyooEyesState.IDLE
                },
            )
            Text(
                text = when (state.stage) {
                    is AssistStage.Listening -> stringResource(R.string.listening)
                    is AssistStage.Working -> stringResource(R.string.thinking)
                    else -> stringResource(R.string.tap_to_speak)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (listening) MaterialTheme.colorScheme.primary else HyooMuted,
                textAlign = TextAlign.Center,
            )
        }

        if (state.stage !is AssistStage.Idle) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 0.dp,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                ),
            ) {
                StageContent(
                    state = state,
                    onSubmit = onSubmit,
                    onConfirm = onConfirm,
                    onCancel = onCancel,
                    onChoose = onChoose,
                    onRunSpec = onSuggestion,
                    onOpenPermission = onOpenPermission,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        HyooTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = stringResource(R.string.type_command),
            onSend = {
                if (text.isNotBlank()) {
                    onSubmit(text)
                    text = ""
                }
            },
        )

        if (quickActions.isNotEmpty()) {
            SectionTitle(stringResource(R.string.quick_actions))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickActions) { spec ->
                    val icon = when {
                        spec.id.contains("flashlight") -> Icons.Rounded.FlashlightOn
                        spec.id.contains("wifi") -> Icons.Rounded.WifiOff
                        spec.id.contains("timer") -> Icons.Rounded.Timer
                        else -> Icons.Rounded.BatteryChargingFull
                    }
                    QuickChip(label = spec.title.get(lang), icon = icon) { onSuggestion(spec) }
                }
            }
        }

        SectionTitle(
            text = stringResource(R.string.suggestions),
            action = stringResource(R.string.command_library),
            onAction = onOpenLibrary,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.suggestions) { spec ->
                SuggestionCard(spec = spec, lang = lang, onClick = { onSuggestion(spec) })
            }
        }

        SectionTitle(text = stringResource(R.string.recent))
        Column(modifier = Modifier.fillMaxWidth()) {
            if (state.history.isEmpty()) {
                EmptyMessage(stringResource(R.string.no_results))
            } else {
                state.history.take(6).forEach { item ->
                    HistoryRow(item = item, lang = lang)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Rounded.BatteryChargingFull,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.commands_supported, commandCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.history_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        Spacer(Modifier.height(12.dp))
    }
}
