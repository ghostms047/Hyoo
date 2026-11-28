package com.hyoo.assistant.ui.routines

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.R
import com.hyoo.assistant.automation.StepKind
import com.hyoo.assistant.data.repo.Routine
import com.hyoo.assistant.data.repo.RoutineStep
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.ui.AssistUiState
import com.hyoo.assistant.ui.AssistantViewModel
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
    viewModel: AssistantViewModel,
    onRun: (Routine) -> Unit,
) {
    val lang = state.lang
    var showCreate by remember { mutableStateOf(false) }
    var addStepFor by remember { mutableStateOf<Routine?>(null) }
    var editStep by remember { mutableStateOf<RoutineStep?>(null) }
    var actionStep by remember { mutableStateOf<Pair<Routine, StepKind>?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var phrase by rememberSaveable { mutableStateOf("") }
    var recordName by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.routines), style = MaterialTheme.typography.headlineSmall)
                Text(
                    routineText(
                        lang,
                        "مراحل واقعی دستگاه، با شرط و کنترل رابط",
                        "Real device steps, with conditions and UI control",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
            }
            SecondaryButton(
                text = if (state.recording) {
                    routineText(lang, "پایان ضبط", "Stop")
                } else {
                    routineText(lang, "ضبط", "Record")
                },
            ) {
                if (state.recording) recordName = "" else viewModel.startRecording()
            }
            PrimaryButton(stringResource(R.string.new_routine)) { showCreate = true }
        }

        if (state.recording) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                color = HyooTeal.copy(alpha = 0.10f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, HyooTeal.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            routineText(
                                lang,
                                "در حال ضبط — ${state.recordedSteps} مرحله",
                                "Recording — ${state.recordedSteps} steps",
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(
                        routineText(
                            lang,
                            "حالا از هیو بیرون برو، کارها را انجام بده و برگرد. رمزها و متن‌های خصوصی ضبط نمی‌شوند.",
                            "Leave Hyoo, perform the actions, then come back. Passwords and typed text are never recorded.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = HyooMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(routineText(lang, "ذخیره روتین", "Save routine")) {
                            viewModel.stopRecording(
                                if (recordName.isBlank()) {
                                    routineText(lang, "روتین ضبط‌شده", "Recorded routine")
                                } else {
                                    recordName
                                },
                            )
                        }
                        SecondaryButton(routineText(lang, "لغو ضبط", "Discard")) { viewModel.cancelRecording() }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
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
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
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
                                    onCheckedChange = { viewModel.setRoutineEnabled(routine.id, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF06201B),
                                        checkedTrackColor = HyooTeal,
                                    ),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            routine.steps.forEachIndexed { index, step ->
                                val title = if (step.kind == StepKind.COMMAND) {
                                    container.registry.get(step.commandId)?.title?.get(lang) ?: step.commandId
                                } else {
                                    stepSummary(step, lang)
                                }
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
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { editStep = step },
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (step.enabled) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                HyooMuted
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = step.kind.title(lang) +
                                                if (step.condition.isNotBlank()) " · ${step.condition}" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HyooMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.moveRoutineStep(step.id, true) },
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
                                        onClick = { viewModel.moveRoutineStep(step.id, false) },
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
                                        onCheckedChange = { viewModel.toggleRoutineStep(step.id, it) },
                                        modifier = Modifier.size(34.dp),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color(0xFF06201B),
                                            checkedTrackColor = HyooTeal,
                                        ),
                                    )
                                    IconButton(
                                        onClick = { editStep = step },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = routineText(lang, "ویرایش", "Edit"),
                                            tint = HyooMuted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    IconButton(onClick = { viewModel.removeRoutineStep(step.id) }) {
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
                                SecondaryButton(routineText(lang, "تست", "Test")) { viewModel.testRoutine(routine) }
                                SecondaryButton(stringResource(R.string.add_step)) { addStepFor = routine }
                                IconButton(onClick = { viewModel.duplicateRoutine(routine.id) }) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = routineText(lang, "کپی", "Duplicate"),
                                        tint = HyooMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteRoutine(routine.id) }) {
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
                            viewModel.createRoutine(name, phrase)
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
            lang = lang,
            onDismiss = { addStepFor = null },
            onPickCommand = { spec: CommandSpec ->
                viewModel.addRoutineStep(routine.id, spec)
                addStepFor = null
            },
            onPickAction = { kind: StepKind ->
                addStepFor = null
                actionStep = routine to kind
            },
        )
    }

    actionStep?.let { (routine, kind) ->
        AutomationStepDialog(
            lang = lang,
            kind = kind,
            existing = null,
            onDismiss = { actionStep = null },
            onSave = { draft ->
                viewModel.addAutomationStep(
                    routineId = routine.id,
                    kind = draft.kind,
                    target = draft.target,
                    matchMode = draft.matchMode,
                    input = draft.input,
                    timeoutMs = draft.timeoutMs,
                    retries = draft.retries,
                    onFailure = draft.onFailure,
                    condition = draft.condition,
                )
                actionStep = null
            },
        )
    }

    editStep?.let { step ->
        AutomationStepDialog(
            lang = lang,
            kind = step.kind,
            existing = step,
            onDismiss = { editStep = null },
            onSave = { draft ->
                viewModel.updateRoutineStep(
                    step.copy(
                        target = draft.target,
                        input = draft.input,
                        matchMode = draft.matchMode,
                        timeoutMs = draft.timeoutMs,
                        retries = draft.retries,
                        onFailure = draft.onFailure,
                        condition = draft.condition,
                    ),
                )
                editStep = null
            },
        )
    }

    state.routineReport?.let { report ->
        RoutineReportDialog(report = report, lang = lang) { viewModel.clearRoutineReport() }
    }
}