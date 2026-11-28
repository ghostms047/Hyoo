package com.hyoo.assistant.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hyoo.assistant.domain.model.AiMode
import com.hyoo.assistant.domain.model.AssistantSettings
import com.hyoo.assistant.domain.model.LanguageMode
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.SpeechMode
import com.hyoo.assistant.domain.model.Verbosity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "hyoo_settings")

/**
 * User settings. The AI key is kept in a separate, non-backed-up prefs file so
 * it never lands in a cloud backup; everything else is plain preferences.
 */
class SettingsStore(private val context: Context) {

    private object Keys {
        val languageMode = stringPreferencesKey("language_mode")
        val followSystemLanguage = booleanPreferencesKey("follow_system_language")
        val speechMode = stringPreferencesKey("speech_mode")
        val ttsRate = floatPreferencesKey("tts_rate")
        val ttsPitch = floatPreferencesKey("tts_pitch")
        val ttsVolume = floatPreferencesKey("tts_volume")
        val ttsEngine = stringPreferencesKey("tts_engine")
        val ttsVoiceFa = stringPreferencesKey("tts_voice_fa")
        val ttsVoiceEn = stringPreferencesKey("tts_voice_en")
        val ttsAutoLanguage = booleanPreferencesKey("tts_auto_language")
        val verbosity = stringPreferencesKey("verbosity")
        val autoDismiss = booleanPreferencesKey("auto_dismiss")
        val confirmSensitive = booleanPreferencesKey("confirm_sensitive")
        val historyEnabled = booleanPreferencesKey("history_enabled")
        val highContrast = booleanPreferencesKey("high_contrast")
        val reduceMotion = booleanPreferencesKey("reduce_motion")
        val haptics = booleanPreferencesKey("haptics")
        val floatingBubble = booleanPreferencesKey("floating_bubble")
        val aiMode = stringPreferencesKey("ai_mode")
        val aiEndpoint = stringPreferencesKey("ai_endpoint")
        val aiModel = stringPreferencesKey("ai_model")
        val offlineSpeechOnly = booleanPreferencesKey("offline_speech_only")
        val allowOnlineSpeech = booleanPreferencesKey("allow_online_speech")
        val preferredVpn = stringPreferencesKey("preferred_vpn")
    }

    private val secretPrefs by lazy {
        context.getSharedPreferences("hyoo_ai_secrets", Context.MODE_PRIVATE)
    }

    val settings: Flow<AssistantSettings> = context.dataStore.data.map { prefs ->
        AssistantSettings(
            languageMode = prefs[Keys.languageMode]?.let { runCatching { LanguageMode.valueOf(it) }.getOrNull() }
                ?: LanguageMode.AUTO,
            followSystemLanguage = prefs[Keys.followSystemLanguage] ?: true,
            speechMode = prefs[Keys.speechMode]?.let { runCatching { SpeechMode.valueOf(it) }.getOrNull() }
                ?: SpeechMode.ALWAYS,
            ttsRate = prefs[Keys.ttsRate] ?: 1.0f,
            ttsPitch = prefs[Keys.ttsPitch] ?: 1.0f,
            ttsVolume = prefs[Keys.ttsVolume] ?: 0.9f,
            ttsEngine = prefs[Keys.ttsEngine],
            ttsPersianVoice = prefs[Keys.ttsVoiceFa],
            ttsEnglishVoice = prefs[Keys.ttsVoiceEn],
            ttsAutoLanguage = prefs[Keys.ttsAutoLanguage] ?: true,
            verbosity = prefs[Keys.verbosity]?.let { runCatching { Verbosity.valueOf(it) }.getOrNull() }
                ?: Verbosity.NORMAL,
            autoDismiss = prefs[Keys.autoDismiss] ?: true,
            confirmSensitive = prefs[Keys.confirmSensitive] ?: true,
            historyEnabled = prefs[Keys.historyEnabled] ?: true,
            highContrast = prefs[Keys.highContrast] ?: false,
            reduceMotion = prefs[Keys.reduceMotion] ?: false,
            haptics = prefs[Keys.haptics] ?: true,
            floatingBubble = prefs[Keys.floatingBubble] ?: false,
            aiMode = prefs[Keys.aiMode]?.let { runCatching { AiMode.valueOf(it) }.getOrNull() } ?: AiMode.HYBRID,
            aiEndpoint = prefs[Keys.aiEndpoint] ?: "https://api.openai.com/v1/chat/completions",
            aiModel = prefs[Keys.aiModel] ?: "gpt-4o-mini",
            aiKey = secretPrefs.getString("ai_key", "") ?: "",
            offlineSpeechOnly = prefs[Keys.offlineSpeechOnly] ?: true,
            allowOnlineSpeech = prefs[Keys.allowOnlineSpeech] ?: false,
            preferredVpnPackage = prefs[Keys.preferredVpn],
        )
    }

    fun currentAiKey(): String = secretPrefs.getString("ai_key", "") ?: ""

    suspend fun setLanguageMode(mode: LanguageMode) = put { it[Keys.languageMode] = mode.name }
    suspend fun setFollowSystemLanguage(value: Boolean) = put { it[Keys.followSystemLanguage] = value }
    suspend fun setSpeechMode(value: SpeechMode) = put { it[Keys.speechMode] = value.name }
    suspend fun setTtsRate(value: Float) = put { it[Keys.ttsRate] = value }
    suspend fun setTtsPitch(value: Float) = put { it[Keys.ttsPitch] = value }
    suspend fun setTtsVolume(value: Float) = put { it[Keys.ttsVolume] = value }
    suspend fun setTtsEngine(value: String?) = put {
        if (value.isNullOrBlank()) it.remove(Keys.ttsEngine) else it[Keys.ttsEngine] = value
    }
    suspend fun setTtsPersianVoice(value: String?) = put {
        if (value.isNullOrBlank()) it.remove(Keys.ttsVoiceFa) else it[Keys.ttsVoiceFa] = value
    }
    suspend fun setTtsEnglishVoice(value: String?) = put {
        if (value.isNullOrBlank()) it.remove(Keys.ttsVoiceEn) else it[Keys.ttsVoiceEn] = value
    }
    suspend fun setTtsAutoLanguage(value: Boolean) = put { it[Keys.ttsAutoLanguage] = value }
    suspend fun setVerbosity(value: Verbosity) = put { it[Keys.verbosity] = value.name }
    suspend fun setAutoDismiss(value: Boolean) = put { it[Keys.autoDismiss] = value }
    suspend fun setConfirmSensitive(value: Boolean) = put { it[Keys.confirmSensitive] = value }
    suspend fun setHistoryEnabled(value: Boolean) = put { it[Keys.historyEnabled] = value }
    suspend fun setHighContrast(value: Boolean) = put { it[Keys.highContrast] = value }
    suspend fun setReduceMotion(value: Boolean) = put { it[Keys.reduceMotion] = value }
    suspend fun setHaptics(value: Boolean) = put { it[Keys.haptics] = value }
    suspend fun setFloatingBubble(value: Boolean) = put { it[Keys.floatingBubble] = value }
    suspend fun setAiMode(value: AiMode) = put { it[Keys.aiMode] = value.name }
    suspend fun setAiEndpoint(value: String) = put { it[Keys.aiEndpoint] = value.trim() }
    suspend fun setAiModel(value: String) = put { it[Keys.aiModel] = value.trim() }
    suspend fun setOfflineSpeechOnly(value: Boolean) = put { it[Keys.offlineSpeechOnly] = value }
    suspend fun setAllowOnlineSpeech(value: Boolean) = put { it[Keys.allowOnlineSpeech] = value }
    suspend fun setPreferredVpn(packageName: String) = put { it[Keys.preferredVpn] = packageName }

    fun setAiKey(value: String) {
        secretPrefs.edit().putString("ai_key", value.trim()).apply()
    }

    fun languageForSystem(fallback: Lang): Lang {
        val locale = context.resources.configuration.locales[0]
        return if (locale.language == "fa") Lang.FA else fallback
    }

    private suspend fun put(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
