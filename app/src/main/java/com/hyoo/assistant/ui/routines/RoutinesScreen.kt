package com.hyoo.assistant.ui.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.R
import com.hyoo.assistant.data.repo.Routine
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.ui.AssistUiState
import com.hyoo.assistant.ui.components.EmptyMessage
import com.hyoo.assistant.ui.components.PrimaryButton
import com.hyoo.assistant.ui.components.SecondaryButton
import com.hyoo.assistant.ui.theme.HyooMuted
import com.hyoo.assistant.ui.theme.HyooTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesScreen(
    state: AssistUiState,
    routines: List<Routine>,
    container: AppContainer,
    onRun: (Routine) -> Unit,
    onCreate: (String, String) -> Unit,
    onAddStep: (Long, CommandSpec) -> Unit,
    onRemoveStep: (Long) -> Unit,
    onMoveStep: (Long, Boolean) -> Unit,
    onToggleStep: (Long, Boolean) -> Unit,
    onSetEnabled: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val lang = state.lang
    var showCreate by remember { mutableStateOf(false) }
    var addStepFor by remember { mutableStateOf<Routine?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var phrase by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.routines),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
            }
            PrimaryButton(stringResource(R.string.new_routine)) { showCreate = true }
        }

        if (routines.isEmpty()) {
            EmptyMessage(stringResource(R.string.no_routines), modifier = Modifier.padding(horizontal = 20.dp))
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                routines.forEach { routine ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        ),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(routine.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "«${routine.phrase}»",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HyooMuted,
                                    )
                                }
                                Switch(
                                    checked = routine.enabled,
                                    onCheckedChange = { onSetEnabled(routine.id, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF06201B),
                                        checkedTrackColor = HyooTeal,
                                    ),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            routine.steps.forEachIndexed { index, step ->
                                val title = container.registry.get(step.commandId)?.title?.get(lang) ?: step.commandId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${index + 1}.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HyooMuted,
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(
                                        text = title,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (step.enabled) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            HyooMuted
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    IconButton(
                                        onClick = { onMoveStep(step.id, true) },
                                        modifier = Modifier.size(26.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.ArrowUpward,
                                            contentDescription = stringResource(R.string.move_up),
                                            tint = HyooMuted,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveStep(step.id, false) },
                                        modifier = Modifier.size(26.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.ArrowDownward,
                                            contentDescription = stringResource(R.string.move_down),
                                            tint = HyooMuted,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    Switch(
                                        checked = step.enabled,
                                        onCheckedChange = { onToggleStep(step.id, it) },
                                        modifier = Modifier.size(34.dp),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color(0xFF06201B),
                                            checkedTrackColor = HyooTeal,
                                        ),
                                    )
                                    IconButton(onClick = { onRemoveStep(step.id) }) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.delete),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton(stringResource(R.string.run)) { onRun(routine) }
                                SecondaryButton(stringResource(R.string.add_step)) { addStepFor = routine }
                                IconButton(onClick = { onDelete(routine.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.delete),
                                        tint = HyooMuted,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.new_routine)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text(stringResource(R.string.routine_name)) },
                        singleLine = true,
                    )
                    TextField(
                        value = phrase,
                        onValueChange = { phrase = it },
                        placeholder = { Text(stringResource(R.string.routine_phrase)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreate(name, phrase)
                            name = ""
                            phrase = ""
                            showCreate = false
                        }
                    },
                ) { Text(stringResource(R.string.save), color = HyooTeal) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) {
                    Text(stringResource(R.string.cancel), color = HyooMuted)
                }
            },
        )
    }

    addStepFor?.let { routine ->
        AddStepSheet(
            container = container,
            state = state,
            onDismiss = { addStepFor = null },
            onPick = { spec ->
                onAddStep(routine.id, spec)
                addStepFor = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddStepSheet(
    container: AppContainer,
    state: AssistUiState,
    onDismiss: () -> Unit,
    onPick: (CommandSpec) -> Unit,
) {
    val lang = state.lang
    var query by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val results = remember(query) {
        if (query.isBlank()) {
            container.registry.commands.filter { it.safety != com.hyoo.assistant.domain.model.SafetyLevel.CONFIRM }.take(60)
        } else {
            container.registry.search(query, lang).take(60)
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Text(stringResource(R.string.pick_command), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.search_commands)) },
                singleLine = true,
                shape = RoundedCornerShape(50),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                items(results, key = { it.id }) { spec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPick(spec) }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                    ) {
                        Text(
                            text = spec.title.get(lang),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
