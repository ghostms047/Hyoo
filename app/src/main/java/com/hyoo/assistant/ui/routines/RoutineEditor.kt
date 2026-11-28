package com.hyoo.assistant.ui.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.automation.AutomationStep
import com.hyoo.assistant.automation.ConditionEvaluator
import com.hyoo.assistant.automation.MatchMode
import com.hyoo.assistant.automation.RoutineReport
import com.hyoo.assistant.automation.StepFailurePolicy
import com.hyoo.assistant.automation.StepKind
import com.hyoo.assistant.automation.StepStatus
import com.hyoo.assistant.data.repo.RoutineStep
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.ui.components.EmptyMessage
import com.hyoo.assistant.ui.components.PrimaryButton
import com.hyoo.assistant.ui.components.SecondaryButton
import com.hyoo.assistant.ui.theme.HyooError
import com.hyoo.assistant.ui.theme.HyooMuted
import com.hyoo.assistant.ui.theme.HyooSuccess
import com.hyoo.assistant.ui.theme.HyooTeal

fun routineText(lang: Lang, fa: String, en: String): String = if (lang == Lang.FA) fa else en

/** Human summary of a step, used in the list and in the test report. */
fun stepSummary(step: RoutineStep, lang: Lang, registryTitle: String? = null): String = when (step.kind) {
    StepKind.COMMAND -> registryTitle ?: step.utterance
    StepKind.OPEN_APP -> "${routineText(lang, "برنامه", "app")}: ${step.target}"
    StepKind.CLICK -> "${routineText(lang, "لمس", "tap")}: ${step.target}"
    StepKind.TYPE -> "${routineText(lang, "نوشتن", "type")}: ${step.input.ifBlank { step.target }}"
    StepKind.WAIT -> "${step.timeoutMs} ms"
    StepKind.WAIT_FOR -> "${routineText(lang, "منتظر", "wait for")}: ${step.target}"
    StepKind.CONDITION -> "${routineText(lang, "منتظر شرط", "wait for")}: ${step.condition}"
    StepKind.IF -> "${routineText(lang, "اگر", "if")} ${step.condition}"
    else -> step.kind.title(lang)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStepSheet(
    container: AppContainer,
    lang: Lang,
    onDismiss: () -> Unit,
    onPickCommand: (CommandSpec) -> Unit,
    onPickAction: (StepKind) -> Unit,
) {
    var tab by remember { mutableStateOf(1) }
    var query by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val commands = remember(query) {
        if (query.isBlank()) {
            container.registry.commands.filter { it.safety != com.hyoo.assistant.domain.model.SafetyLevel.CONFIRM }.take(80)
        } else {
            container.registry.search(query, lang).take(80)
        }
    }
    val actions = listOf(
        StepKind.OPEN_APP, StepKind.WAIT, StepKind.CLICK, StepKind.TYPE, StepKind.WAIT_FOR,
        StepKind.CONDITION, StepKind.BACK, StepKind.HOME, StepKind.SCROLL_FORWARD,
        StepKind.SCROLL_BACKWARD, StepKind.IF, StepKind.ELSE, StepKind.END_IF,
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(
                routineText(lang, "افزودن مرحله", "Add a step"),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TabChip(routineText(lang, "دستور آماده", "Command"), tab == 0) { tab = 0 }
                TabChip(routineText(lang, "کنترل رابط", "Interface"), tab == 1) { tab = 1 }
            }
            Spacer(Modifier.height(10.dp))
            if (tab == 0) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(routineText(lang, "جستجوی دستورها", "Search commands")) },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                    items(commands, key = { it.id }) { spec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPickCommand(spec) }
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
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                    items(actions) { kind ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPickAction(kind) }
                                .padding(vertical = 11.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = kind.title(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = kindHint(kind, lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = HyooMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun kindHint(kind: StepKind, lang: Lang): String = when (kind) {
    StepKind.OPEN_APP -> routineText(lang, "با جستجوی هوشمند", "fuzzy name")
    StepKind.WAIT -> routineText(lang, "میلی‌ثانیه", "milliseconds")
    StepKind.CLICK -> routineText(lang, "متن یا توضیح عنصر", "element label")
    StepKind.TYPE -> routineText(lang, "کادر متنی صفحه", "text field")
    StepKind.WAIT_FOR -> routineText(lang, "تا ظاهر شدن عنصر", "until element")
    StepKind.CONDITION -> routineText(lang, "باتری، وای‌فای، VPN…", "battery, wifi, vpn…")
    StepKind.IF -> routineText(lang, "شاخه شرطی", "conditional branch")
    else -> ""
}

@Composable
fun AutomationStepDialog(
    lang: Lang,
    kind: StepKind,
    existing: RoutineStep?,
    onDismiss: () -> Unit,
    onSave: (AutomationStepDraft) -> Unit,
) {
    var target by remember { mutableStateOf(existing?.target.orEmpty()) }
    var input by remember { mutableStateOf(existing?.input.orEmpty()) }
    var timeout by remember { mutableStateOf((existing?.timeoutMs ?: if (kind == StepKind.WAIT) 1000 else 6000).toString()) }
    var retries by remember { mutableStateOf((existing?.retries ?: 0).toString()) }
    var condition by remember { mutableStateOf(existing?.condition.orEmpty()) }
    var mode by remember { mutableStateOf(existing?.matchMode ?: MatchMode.ANY) }
    var policy by remember { mutableStateOf(existing?.onFailure ?: StepFailurePolicy.STOP) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(kind.title(lang)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (kind) {
                    StepKind.OPEN_APP -> Field(target, { target = it }, routineText(lang, "نام برنامه", "App name"), lang)
                    StepKind.CLICK, StepKind.WAIT_FOR -> {
                        Field(target, { target = it }, routineText(lang, "متن یا توضیح عنصر", "Element text"), lang)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MatchMode.entries.forEach { entry ->
                                TabChip(entry.name, mode == entry) { mode = entry }
                            }
                        }
                    }
                    StepKind.TYPE -> {
                        Field(input, { input = it }, routineText(lang, "متنی که نوشته شود", "Text to type"), lang)
                        Field(target, { target = it }, routineText(lang, "کادر هدف (خالی = خودکار)", "Target field (blank = auto)"), lang)
                    }
                    StepKind.WAIT -> Field(timeout, { timeout = it }, routineText(lang, "میلی‌ثانیه", "Milliseconds"), lang)
                    StepKind.IF, StepKind.CONDITION -> {
                        Field(condition, { condition = it }, routineText(lang, "شرط", "Condition"), lang)
                        Text(
                            routineText(lang, "نمونه‌ها", "Presets"),
                            style = MaterialTheme.typography.labelSmall,
                            color = HyooMuted,
                        )
                        ConditionEvaluator.presets().forEach { preset ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { condition = preset }
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Text(preset, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Field(
                            condition,
                            { condition = it },
                            routineText(lang, "مثلاً ۲۰ > battery یا vpn == on", "e.g. battery < 20 or vpn == on"),
                            lang,
                        )
                    }
                    else -> Unit
                }
                if (kind != StepKind.WAIT && kind != StepKind.ELSE && kind != StepKind.END_IF) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field(
                            timeout,
                            { timeout = it },
                            routineText(lang, "مهلت (ms)", "Timeout (ms)"),
                            lang,
                            Modifier.weight(1f),
                        )
                        Field(
                            retries,
                            { retries = it },
                            routineText(lang, "تلاش دوباره", "Retries"),
                            lang,
                            Modifier.weight(1f),
                        )
                    }
                    Text(
                        routineText(lang, "اگر این مرحله نشد", "If this step fails"),
                        style = MaterialTheme.typography.labelSmall,
                        color = HyooMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TabChip(routineText(lang, "متوقف کن", "Stop"), policy == StepFailurePolicy.STOP) {
                            policy = StepFailurePolicy.STOP
                        }
                        TabChip(routineText(lang, "ادامه بده", "Continue"), policy == StepFailurePolicy.CONTINUE) {
                            policy = StepFailurePolicy.CONTINUE
                        }
                    }
                }
                if (kind != StepKind.IF && kind != StepKind.CONDITION && !kind.isBlockMarker) {
                    Field(condition, { condition = it }, routineText(lang, "اجرا فقط اگر (اختیاری)", "Only if (optional)"), lang)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    AutomationStepDraft(
                        kind = kind,
                        target = target.trim(),
                        input = input.trim(),
                        matchMode = mode,
                        timeoutMs = timeout.toIntOrNull()?.coerceIn(100, 120_000) ?: 6000,
                        retries = retries.toIntOrNull()?.coerceIn(0, 5) ?: 0,
                        onFailure = policy,
                        condition = condition.trim(),
                    ),
                )
            }) { Text(routineText(lang, "ذخیره", "Save"), color = HyooTeal) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(routineText(lang, "لغو", "Cancel"), color = HyooMuted) }
        },
    )
}

data class AutomationStepDraft(
    val kind: StepKind,
    val target: String,
    val input: String,
    val matchMode: MatchMode,
    val timeoutMs: Int,
    val retries: Int,
    val onFailure: StepFailurePolicy,
    val condition: String,
)

@Composable
fun RoutineReportDialog(report: RoutineReport, lang: Lang, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(routineText(lang, "نتیجه اجرا", "Run report")) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(report.routineName, style = MaterialTheme.typography.titleSmall)
                if (report.outcomes.isEmpty()) {
                    EmptyMessage(routineText(lang, "مرحله‌ای اجرا نشد.", "No steps ran."))
                }
                report.outcomes.forEach { outcome ->
                    val color = when (outcome.status) {
                        StepStatus.PASS -> HyooSuccess
                        StepStatus.FAIL -> HyooError
                        StepStatus.SKIPPED -> HyooMuted
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = when (outcome.status) {
                                StepStatus.PASS -> "✓"
                                StepStatus.FAIL -> "✕"
                                StepStatus.SKIPPED -> "–"
                            },
                            color = color,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${outcome.position}. ${outcome.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            outcome.detail?.takeIf { it.isNotBlank() }?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = HyooMuted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(routineText(lang, "بستن", "Close"), color = HyooTeal) }
        },
    )
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    lang: Lang,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) androidx.compose.ui.graphics.Color(0xFF06201B) else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) HyooTeal else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}
