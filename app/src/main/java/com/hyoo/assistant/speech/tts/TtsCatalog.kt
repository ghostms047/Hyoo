package com.hyoo.assistant.speech.tts

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** An installed TTS engine. */
data class TtsEngineOption(
    val name: String,
    val label: String,
    val isDefault: Boolean,
) {
    val display: String get() = if (isDefault) "$label (system default)" else label
}

/** A single voice published by an engine. */
data class TtsVoiceOption(
    val engine: String,
    val engineLabel: String,
    val name: String,
    val localeTag: String,
    val quality: Int,
    val latency: Int,
    val networkRequired: Boolean,
    val installed: Boolean,
) {
    val isPersian: Boolean
        get() = localeTag.startsWith("fa", ignoreCase = true) ||
            localeTag.startsWith("per", ignoreCase = true) ||
            localeTag.startsWith("fas", ignoreCase = true)

    /** Persian name first, then the engine and whether it needs a download. */
    fun label(persian: Boolean): String {
        val qualityText = when {
            quality >= Voice.QUALITY_VERY_HIGH -> if (persian) "عالی" else "very high"
            quality >= Voice.QUALITY_HIGH -> if (persian) "بالا" else "high"
            quality >= Voice.QUALITY_NORMAL -> if (persian) "معمولی" else "normal"
            else -> if (persian) "پایین" else "low"
        }
        val parts = mutableListOf(engineLabel)
        parts += if (persian) "کیفیت $qualityText" else "quality $qualityText"
        if (networkRequired) parts += if (persian) "نیازمند اینترنت" else "needs network"
        if (!installed) parts += if (persian) "دانلود نشده" else "not downloaded"
        return parts.joinToString(" · ")
    }
}

/**
 * Ranking is pure so it can be unit-tested: installed and offline voices win,
 * then audio quality, then the lowest latency.
 */
object TtsRanking {

    fun score(voice: TtsVoiceOption): Int {
        var score = 0
        if (!voice.installed) score -= 50_000
        if (!voice.networkRequired) score += 5_000
        score += voice.quality * 4
        score -= voice.latency
        return score
    }

    fun rank(voices: List<TtsVoiceOption>): List<TtsVoiceOption> =
        voices.sortedWith(
            compareByDescending<TtsVoiceOption> { score(it) }
                .thenBy { it.name },
        )

    fun persian(voices: List<TtsVoiceOption>): List<TtsVoiceOption> =
        rank(voices.filter { it.isPersian })

    fun english(voices: List<TtsVoiceOption>): List<TtsVoiceOption> =
        rank(
            voices.filter {
                it.localeTag.startsWith("en", ignoreCase = true)
            },
        )
}

/**
 * Discovers installed engines and the voices they publish. Everything is done
 * through the official [TextToSpeech] / [Voice] APIs; nothing is hard-coded to
 * one vendor, and a missing engine simply yields an empty list.
 */
class TtsCatalog(private val context: Context) {

    suspend fun engines(): List<TtsEngineOption> = withContext(Dispatchers.IO) {
        val manager = context.packageManager
        val defaultEngine = runCatching {
            Settings.Secure.getString(context.contentResolver, "tts_default_synth")
        }.getOrNull()
        val found = LinkedHashMap<String, TtsEngineOption>()
        val services = manager.queryIntentServices(
            Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE),
            0,
        )
        services.forEach { info ->
            val packageName = info.serviceInfo?.packageName ?: return@forEach
            val label = runCatching {
                manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
            }.getOrDefault(packageName)
            found[packageName] = TtsEngineOption(
                name = packageName,
                label = label,
                isDefault = packageName == defaultEngine,
            )
        }
        // The default engine can be a service that does not advertise itself.
        if (defaultEngine != null && defaultEngine !in found) {
            val label = runCatching {
                manager.getApplicationLabel(manager.getApplicationInfo(defaultEngine, 0)).toString()
            }.getOrDefault(defaultEngine)
            found[defaultEngine] = TtsEngineOption(defaultEngine, label, true)
        }
        found.values.sortedWith(compareByDescending<TtsEngineOption> { it.isDefault }.thenBy { it.label })
    }

    suspend fun voices(engine: String?, engineLabel: String): List<TtsVoiceOption> =
        withContext(Dispatchers.IO) {
            val tts = createEngine(engine) ?: return@withContext emptyList()
            try {
                val voices = runCatching { tts.voices }.getOrNull().orEmpty()
                voices.mapNotNull { voice -> voice.toOption(engine ?: "", engineLabel) }
            } finally {
                runCatching { tts.shutdown() }
            }
        }

    private suspend fun createEngine(engine: String?): TextToSpeech? =
        withTimeoutOrNull(4_000) {
            suspendCancellableCoroutine { continuation ->
                var instance: TextToSpeech? = null
                instance = TextToSpeech(
                    context,
                    { status ->
                        if (continuation.isActive) {
                            continuation.resume(if (status == TextToSpeech.SUCCESS) instance else null)
                        }
                    },
                    engine,
                )
                continuation.invokeOnCancellation { runCatching { instance?.shutdown() } }
            }
        }

    private fun Voice.toOption(engine: String, engineLabel: String): TtsVoiceOption? {
        val tag = runCatching { locale.toLanguageTag() }.getOrDefault("und")
        val missing = runCatching {
            features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
        }.getOrDefault(false)
        return TtsVoiceOption(
            engine = engine,
            engineLabel = engineLabel,
            name = name ?: return null,
            localeTag = tag,
            quality = quality,
            latency = latency,
            networkRequired = isNetworkConnectionRequired,
            installed = !missing,
        )
    }

    companion object {
        fun localeFor(tag: String?): Locale = when {
            tag.isNullOrBlank() -> Locale.getDefault()
            tag.startsWith("fa", true) -> Locale("fa", "IR")
            tag.startsWith("en", true) -> Locale.US
            else -> runCatching { Locale.forLanguageTag(tag) }.getOrDefault(Locale.getDefault())
        }
    }
}
