package com.hyoo.assistant.ui.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.speech.tts.TextToSpeech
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.BuildConfig
import com.hyoo.assistant.R
import com.hyoo.assistant.domain.model.AiMode
import com.hyoo.assistant.domain.model.LanguageMode
import com.hyoo.assistant.domain.model.SpeechMode
import com.hyoo.assistant.domain.model.Verbosity
import com.hyoo.assistant.service.assist.AssistantInvocation
import com.hyoo.assistant.service.overlay.FloatingBubbleService
import com.hyoo.assistant.speech.SpeechAvailability
import com.hyoo.assistant.speech.SpeechChannel
import com.hyoo.assistant.ui.AssistantViewModel
import com.hyoo.assistant.ui.AssistUiState
import com.hyoo.assistant.ui.components.PrimaryButton
import com.hyoo.assistant.ui.components.SecondaryButton
import com.hyoo.assistant.ui.components.SettingSlider
import com.hyoo.assistant.ui.components.SettingSwitch
import com.hyoo.assistant.ui.theme.HyooMuted
import com.hyoo.assistant.ui.theme.HyooSuccess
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

        SettingsCard(stringResource(R.string.invocation)) {
            Text(
                text = stringResource(
                    if (state.defaultAssistant) R.string.assistant_is_default else R.string.default_assistant_hint,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.defaultAssistant) HyooTeal else HyooMuted,
            )
            Spacer(Modifier.height(8.dp))
            val paths = remember(state.defaultAssistant) {
                AssistantInvocation.paths(
                    context = context,
                    assistantRoleHeld = state.defaultAssistant,
                    canDrawOverlays = Settings.canDrawOverlays(context),
                )
            }
            paths.forEach { path ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = path.title.get(state.lang),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = path.detail.get(state.lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = HyooMuted,
                        )
                    }
                    Text(
                        text = if (path.available) "✓" else "—",
                        color = if (path.available) HyooTeal else HyooMuted,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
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
                text = AssistantInvocation.powerNote().get(state.lang),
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
            Text(
                text = stringResource(R.string.speech_mode),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            ChipRow(
                options = listOf(
                    stringResource(R.string.mode_always) to SpeechMode.ALWAYS,
                    stringResource(R.string.mode_important) to SpeechMode.IMPORTANT,
                    stringResource(R.string.mode_silent) to SpeechMode.SILENT,
                ),
                selected = settings.speechMode,
                onSelect = viewModel::setSpeechMode,
            )
            SettingSlider(
                title = stringResource(R.string.speech_rate),
                value = settings.ttsRate,
                valueRange = 0.6f..1.6f,
                valueLabel = String.format(java.util.Locale.US, "%.1fx", settings.ttsRate),
                onChange = viewModel::setTtsRate,
            )
            SettingSlider(
                title = stringResource(R.string.pitch),
                value = settings.ttsPitch,
                valueRange = 0.6f..1.4f,
                valueLabel = String.format(java.util.Locale.US, "%.2f", settings.ttsPitch),
                onChange = viewModel::setTtsPitch,
            )
            SettingSlider(
                title = stringResource(R.string.voice_volume),
                value = settings.ttsVolume,
                valueRange = 0f..1f,
                valueLabel = "${(settings.ttsVolume * 100).toInt()}%",
                onChange = viewModel::setTtsVolume,
            )
            SettingSwitch(
                title = stringResource(R.string.auto_language),
                subtitle = stringResource(R.string.auto_language_hint),
                checked = settings.ttsAutoLanguage,
                onCheckedChange = viewModel::setTtsAutoLanguage,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryButton(stringResource(R.string.test_voice)) { viewModel.testVoice() }
                Text(
                    text = when {
                        state.ttsStatus.error != null -> state.ttsStatus.error!!
                        state.ttsStatus.persianAvailable == false ->
                            stringResource(R.string.persian_voice_missing)
                        state.ttsStatus.activeVoice != null -> state.ttsStatus.activeVoice!!
                        else -> stringResource(R.string.voice_not_tested)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.ttsStatus.persianAvailable == false) HyooMuted else HyooMuted,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.tts_engine),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            VoiceRow(
                selected = settings.ttsEngine == null,
                title = stringResource(R.string.system_default_engine),
                subtitle = null,
                onClick = { viewModel.setTtsEngine(null) },
            )
            state.ttsEngines.forEach { engine ->
                VoiceRow(
                    selected = settings.ttsEngine == engine.name,
                    title = engine.label,
                    subtitle = engine.name,
                    onClick = { viewModel.setTtsEngine(engine.name) },
                )
            }
            if (state.voiceLoading) {
                Text(
                    text = stringResource(R.string.loading_voices),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.persian_voice),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (state.persianVoices.isEmpty()) {
                Text(
                    text = stringResource(R.string.persian_voice_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(stringResource(R.string.install_voice_data)) {
                        openTtsIntent(context, TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                    }
                    SecondaryButton(stringResource(R.string.open_tts_settings)) {
                        openTtsIntent(context, "com.android.settings.TTS_SETTINGS")
                    }
                }
            } else {
                state.persianVoices.take(6).forEach { voice ->
                    VoiceRow(
                        selected = settings.ttsPersianVoice == voice.name,
                        title = voice.name,
                        subtitle = voice.label(persian = true),
                        onClick = { viewModel.setTtsPersianVoice(voice.name) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.english_voice),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            state.englishVoices.take(4).forEach { voice ->
                VoiceRow(
                    selected = settings.ttsEnglishVoice == voice.name,
                    title = voice.name,
                    subtitle = voice.label(persian = false),
                    onClick = { viewModel.setTtsEnglishVoice(voice.name) },
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.verbosity),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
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
        }

        SettingsCard(stringResource(R.string.speech_input)) {
            SpeechStatusRow(state.speechStatus)
            Spacer(Modifier.height(6.dp))
            SettingSwitch(
                title = stringResource(R.string.offline_speech_only),
                subtitle = stringResource(R.string.offline_speech_hint),
                checked = settings.offlineSpeechOnly,
                onCheckedChange = viewModel::setOfflineSpeechOnly,
            )
            SettingSwitch(
                title = stringResource(R.string.allow_online_speech),
                subtitle = stringResource(R.string.allow_online_hint),
                checked = settings.allowOnlineSpeech,
                onCheckedChange = viewModel::setAllowOnlineSpeech,
            )
            Text(
                text = stringResource(R.string.mic_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = HyooMuted,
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

/** One selectable engine or voice in the TTS lists. */
@Composable
private fun VoiceRow(
    selected: Boolean,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Text("✓", color = HyooTeal, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Honest badge: offline, system, online or unavailable. */
@Composable
private fun SpeechStatusRow(availability: SpeechAvailability) {
    val (color, label) = when (availability.channel) {
        SpeechChannel.ON_DEVICE -> HyooSuccess to stringResource(R.string.speech_offline)
        SpeechChannel.SYSTEM -> HyooTeal to stringResource(R.string.speech_system)
        SpeechChannel.ONLINE -> HyooTeal to stringResource(R.string.speech_online)
        SpeechChannel.NONE -> HyooMuted to stringResource(R.string.speech_unavailable)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("●", color = color, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = HyooMuted)
    }
    availability.reason?.let { reason ->
        Text(
            text = reason,
            style = MaterialTheme.typography.bodySmall,
            color = HyooMuted,
        )
    }
}

private fun openTtsIntent(context: Context, action: String) {
    val intent = Intent(action)
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
