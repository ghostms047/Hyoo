package com.hyoo.assistant.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.BuildConfig
import com.hyoo.assistant.R
import com.hyoo.assistant.domain.model.AiMode
import com.hyoo.assistant.domain.model.LanguageMode
import com.hyoo.assistant.domain.model.Verbosity
import com.hyoo.assistant.service.overlay.FloatingBubbleService
import com.hyoo.assistant.ui.AssistantViewModel
import com.hyoo.assistant.ui.AssistUiState
import com.hyoo.assistant.ui.components.PrimaryButton
import com.hyoo.assistant.ui.components.SecondaryButton
import com.hyoo.assistant.ui.components.SettingSlider
import com.hyoo.assistant.ui.components.SettingSwitch
import com.hyoo.assistant.ui.theme.HyooMuted
import com.hyoo.assistant.ui.theme.HyooTeal

@Composable
fun SettingsScreen(
    state: AssistUiState,
    container: AppContainer,
    viewModel: AssistantViewModel,
    onOpenPermissions: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    val context = LocalContext.current
    val settings = state.settings
    var endpoint by remember(settings.aiEndpoint) { mutableStateOf(settings.aiEndpoint) }
    var model by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }
    var key by remember { mutableStateOf("") }

    val overlayLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (Settings.canDrawOverlays(context)) {
            FloatingBubbleService.start(context)
            viewModel.setFloatingBubble(true)
        } else {
            viewModel.setFloatingBubble(false)
        }
        viewModel.refreshPermissions()
    }
    val assistantLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.refreshPermissions() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        SettingsCard(stringResource(R.string.default_assistant)) {
            Text(
                text = stringResource(
                    if (state.defaultAssistant) R.string.assistant_is_default else R.string.default_assistant_hint,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.defaultAssistant) HyooTeal else HyooMuted,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = stringResource(R.string.set_as_assistant),
                    enabled = !state.defaultAssistant,
                    onClick = {
                        val intent = container.permissions.roleRequestIntent()
                            ?: Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
                        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        assistantLauncher.launch(intent)
                    },
                )
                SecondaryButton(stringResource(R.string.open_settings)) {
                    val intent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
                    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    assistantLauncher.launch(intent)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.power_button_note),
                style = MaterialTheme.typography.bodySmall,
                color = HyooMuted,
            )
        }

        SettingsCard(stringResource(R.string.floating_assistant)) {
            SettingSwitch(
                title = stringResource(
                    if (settings.floatingBubble) R.string.hide_floating else R.string.show_floating,
                ),
                subtitle = stringResource(R.string.floating_hint),
                checked = settings.floatingBubble,
                onCheckedChange = { enabled ->
                    if (!enabled) {
                        FloatingBubbleService.stop(context)
                        viewModel.setFloatingBubble(false)
                    } else if (Settings.canDrawOverlays(context)) {
                        FloatingBubbleService.start(context)
                        viewModel.setFloatingBubble(true)
                    } else {
                        overlayLauncher.launch(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    }
                },
            )
            Text(
                text = stringResource(R.string.notification_access_hint),
                style = MaterialTheme.typography.bodySmall,
                color = HyooMuted,
            )
        }

        SettingsCard(stringResource(R.string.vpn_preferred)) {
            Text(
                text = stringResource(R.string.vpn_preferred_hint),
                style = MaterialTheme.typography.bodySmall,
                color = HyooMuted,
            )
            Spacer(Modifier.height(6.dp))
            val vpnApps = remember(settings.preferredVpnPackage, state.statuses) {
                container.vpnController.installedVpnApps()
            }
            if (vpnApps.isEmpty()) {
                Text(
                    text = stringResource(R.string.vpn_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
            } else {
                vpnApps.forEach { app ->
                    val selected = settings.preferredVpnPackage == app.packageName
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.setPreferredVpn(app.packageName) }
                            .padding(vertical = 9.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Text("✓", color = HyooTeal, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            TextButton(onClick = { container.vpnController.openVpnSettings() }) {
                Text(stringResource(R.string.open_vpn_settings), color = HyooTeal)
            }
        }

        SettingsCard(stringResource(R.string.interface_automation)) {
            Text(
                text = stringResource(R.string.interface_automation_hint),
                style = MaterialTheme.typography.bodySmall,
                color = HyooMuted,
            )
            Spacer(Modifier.height(6.dp))
            val providers = remember(state.statuses) { container.quickTiles.providers() }
            Text(
                text = if (providers.isEmpty()) {
                    stringResource(R.string.tile_providers_none)
                } else {
                    stringResource(R.string.tile_providers) + ": " + providers.joinToString("، ") { it.label }
                },
                style = MaterialTheme.typography.bodySmall,
                color = HyooMuted,
            )
        }

        SettingsCard(stringResource(R.string.language)) {
            ChipRow(
                options = listOf(
                    stringResource(R.string.language_system) to LanguageMode.AUTO,
                    stringResource(R.string.persian) to LanguageMode.FA,
                    "English" to LanguageMode.EN,
                ),
                selected = settings.languageMode,
                onSelect = viewModel::setLanguageMode,
            )
        }

        SettingsCard(stringResource(R.string.voice)) {
            SettingSwitch(
                title = stringResource(R.string.voice_replies),
                subtitle = stringResource(R.string.voice),
                checked = settings.ttsEnabled,
                onCheckedChange = viewModel::setTtsEnabled,
            )
            SettingSlider(
                title = stringResource(R.string.speech_rate),
                value = settings.ttsRate,
                valueRange = 0.6f..1.6f,
                valueLabel = String.format(java.util.Locale.US, "%.1fx", settings.ttsRate),
                onChange = viewModel::setTtsRate,
            )
            SettingSlider(
                title = stringResource(R.string.voice_volume),
                value = settings.ttsVolume,
                valueRange = 0f..1f,
                valueLabel = "${(settings.ttsVolume * 100).toInt()}%",
                onChange = viewModel::setTtsVolume,
            )
            Text(
                text = stringResource(R.string.verbosity),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 6.dp),
            )
            ChipRow(
                options = listOf(
                    stringResource(R.string.verbosity_short) to Verbosity.SHORT,
                    stringResource(R.string.verbosity_normal) to Verbosity.NORMAL,
                    stringResource(R.string.verbosity_detailed) to Verbosity.DETAILED,
                ),
                selected = settings.verbosity,
                onSelect = viewModel::setVerbosity,
            )
            SettingSwitch(
                title = stringResource(R.string.prefer_offline),
                subtitle = stringResource(R.string.offline_hint),
                checked = settings.preferOfflineSpeech,
                onCheckedChange = viewModel::setPreferOfflineSpeech,
            )
        }

        SettingsCard(stringResource(R.string.confirm_title)) {
            SettingSwitch(
                title = stringResource(R.string.confirm_sensitive),
                checked = settings.confirmSensitive,
                onCheckedChange = viewModel::setConfirmSensitive,
            )
            SettingSwitch(
                title = stringResource(R.string.auto_dismiss),
                checked = settings.autoDismiss,
                onCheckedChange = viewModel::setAutoDismiss,
            )
            SettingSwitch(
                title = stringResource(R.string.history_setting),
                subtitle = stringResource(R.string.history_hint),
                checked = settings.historyEnabled,
                onCheckedChange = viewModel::setHistoryEnabled,
            )
        }

        SettingsCard(stringResource(R.string.appearance)) {
            SettingSwitch(
                title = stringResource(R.string.high_contrast),
                checked = settings.highContrast,
                onCheckedChange = viewModel::setHighContrast,
            )
            SettingSwitch(
                title = stringResource(R.string.reduce_motion),
                checked = settings.reduceMotion,
                onCheckedChange = viewModel::setReduceMotion,
            )
            SettingSwitch(
                title = stringResource(R.string.haptics),
                checked = settings.haptics,
                onCheckedChange = viewModel::setHaptics,
            )
        }

        SettingsCard(stringResource(R.string.ai_layer)) {
            ChipRow(
                options = listOf(
                    stringResource(R.string.ai_off) to AiMode.OFF,
                    stringResource(R.string.ai_hybrid) to AiMode.HYBRID,
                    stringResource(R.string.ai_only) to AiMode.ALWAYS,
                ),
                selected = settings.aiMode,
                onSelect = viewModel::setAiMode,
            )
            Text(
                text = stringResource(R.string.ai_note),
                style = MaterialTheme.typography.bodySmall,
                color = HyooMuted,
            )
            Spacer(Modifier.height(8.dp))
            SmallField(endpoint, { endpoint = it }, stringResource(R.string.ai_endpoint))
            SmallField(model, { model = it }, stringResource(R.string.ai_model))
            SmallField(
                value = key,
                onValueChange = { key = it },
                placeholder = stringResource(R.string.ai_key),
                isPassword = true,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(stringResource(R.string.save)) {
                    viewModel.setAiEndpoint(endpoint)
                    viewModel.setAiModel(model)
                    if (key.isNotBlank()) {
                        viewModel.setAiKey(key)
                        key = ""
                    }
                }
                Text(
                    text = if (settings.aiKey.isBlank()) "Local only" else "Key saved",
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            Text(
                text = stringResource(R.string.ai_key_hint),
                style = MaterialTheme.typography.bodySmall,
                color = HyooMuted,
            )
        }

        SettingsCard(stringResource(R.string.privacy)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(stringResource(R.string.review_permissions), onClick = onOpenPermissions)
                SecondaryButton(stringResource(R.string.privacy), onClick = onOpenPrivacy)
            }
        }

        SettingsCard(stringResource(R.string.about)) {
            Text(
                text = "${stringResource(R.string.version)} ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Hyoo Assistant · on-device commands · Android ${android.os.Build.VERSION.RELEASE}",
                style = MaterialTheme.typography.bodySmall,
                color = HyooMuted,
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = HyooMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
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
                content()
            }
        }
    }
}

@Composable
private fun <T> ChipRow(
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (label, value) ->
            val isSelected = value == selected
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) HyooTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isSelected) HyooTeal.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                    )
                    .clickable { onSelect(value) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun SmallField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean = false,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodySmall,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = HyooTeal,
        ),
    )
}
