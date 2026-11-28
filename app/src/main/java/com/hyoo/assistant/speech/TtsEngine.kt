package com.hyoo.assistant.speech

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.speech.tts.SpeechTextNormalizer
import com.hyoo.assistant.speech.tts.TtsRanking
import com.hyoo.assistant.speech.tts.TtsVoiceOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/** What the UI needs to know about the current TTS setup. */
data class TtsStatus(
    val ready: Boolean = false,
    val engineName: String? = null,
    val activeVoice: String? = null,
    /** null until the engine has reported availability. */
    val persianAvailable: Boolean? = null,
    val error: String? = null,
)

/**
 * Persistent TTS wrapper that prefers a real Persian voice.
 *
 * The engine is chosen by the user (or the system default). Within an engine
 * the best installed, offline, high-quality Persian voice is selected through
 * [TtsRanking]; if no Persian voice exists the engine still speaks with its
 * default language and [TtsStatus.persianAvailable] turns false so the UI can
 * say so instead of pretending the voice is Persian.
 */
class TtsEngine(private val context: Context) {

    private data class Request(
        val text: String,
        val lang: Lang,
        val rate: Float,
        val pitch: Float,
        val volume: Float,
    )

    private var tts: TextToSpeech? = null
    private var engineName: String? = null
    private var initializing = false
    private var failed = false
    private var ready = false

    private var persianVoice: String? = null
    private var englishVoice: String? = null
    private var autoLanguage = true

    private var pending: Request? = null
    private val queue = ArrayDeque<Request>()

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    private val _status = MutableStateFlow(TtsStatus())
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    /**
     * Applies the user's engine/voice choices. Rebuilding is only done when the
     * engine itself changes, so changing a slider never restarts TTS.
     */
    fun configure(engine: String?, persianVoiceName: String?, englishVoiceName: String?, autoLang: Boolean) {
        val engineChanged = engine != engineName
        this.persianVoice = persianVoiceName
        this.englishVoice = englishVoiceName
        this.autoLanguage = autoLang
        if (tts == null || engineChanged) {
            engineName = engine
            startEngine(engine)
        } else if (ready) {
            updateVoiceStatus()
        }
    }

    fun isLanguageAvailable(lang: Lang): Boolean {
        val engine = tts ?: return false
        if (!ready) return false
        val locale = localeFor(lang)
        return runCatching { engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE }.getOrDefault(false)
    }

    fun speak(
        text: String,
        lang: Lang,
        rate: Float,
        pitch: Float,
        volume: Float,
        autoLanguage: Boolean = this.autoLanguage,
    ) {
        val normalized = SpeechTextNormalizer.normalize(text, lang)
        if (normalized.isBlank()) return
        val spokenLang = SpeechTextNormalizer.speechLanguageFor(normalized, lang, autoLanguage)
        val request = Request(normalized, spokenLang, rate, pitch, volume)
        if (tts == null) startEngine(engineName)
        if (!ready) {
            // Keep only the newest request until the engine reports ready.
            pending = request
            return
        }
        speakNow(request)
    }

    fun stop() {
        synchronized(this) {
            queue.clear()
            pending = null
        }
        _speaking.value = false
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
        initializing = false
        failed = false
        _speaking.value = false
        _status.value = TtsStatus()
    }

    // ------------------------------------------------------------- internals

    private fun startEngine(engine: String?) {
        if (initializing) return
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
        failed = false
        initializing = true
        _status.value = TtsStatus(engineName = engine)
        tts = TextToSpeech(
            context,
            { status ->
                initializing = false
                if (status == TextToSpeech.SUCCESS) {
                    ready = true
                    tts?.setOnUtteranceProgressListener(progressListener())
                    updateVoiceStatus()
                    val next = synchronized(this) {
                        val queued = pending
                        pending = null
                        queued
                    }
                    if (next != null) speakNow(next)
                } else {
                    failed = true
                    _status.value = TtsStatus(
                        ready = false,
                        engineName = engine,
                        error = "The selected text-to-speech engine could not start.",
                    )
                }
            },
            engine,
        )
    }

    private fun progressListener() = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            _speaking.value = true
        }

        override fun onDone(utteranceId: String?) {
            val next = synchronized(this@TtsEngine) { queue.removeFirstOrNull() }
            if (next != null) {
                speakNow(next)
            } else {
                _speaking.value = false
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            val next = synchronized(this@TtsEngine) { queue.removeFirstOrNull() }
            if (next != null) {
                speakNow(next)
            } else {
                _speaking.value = false
            }
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            _speaking.value = false
        }
    }

    private fun speakNow(request: Request) {
        val engine = tts ?: return
        val voiceApplied = selectVoice(engine, request.lang)
        if (!voiceApplied && request.lang == Lang.FA) {
            // Persian was requested but this engine has no Persian voice. Speak
            // with the engine default rather than going silent; the status flow
            // already tells the UI the Persian voice is missing.
            runCatching { engine.language = Locale.getDefault() }
        }
        runCatching { engine.setSpeechRate(request.rate.coerceIn(0.5f, 2.0f)) }
        runCatching { engine.setPitch(request.pitch.coerceIn(0.5f, 2.0f)) }
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, request.volume.coerceIn(0f, 1f))
        }
        val id = UUID.randomUUID().toString()
        _speaking.value = true
        val result = runCatching {
            engine.speak(request.text, TextToSpeech.QUEUE_FLUSH, params, id)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.ERROR) _speaking.value = false
    }

    /** Returns true when a voice for [lang] was actually applied. */
    private fun selectVoice(engine: TextToSpeech, lang: Lang): Boolean {
        val locale = localeFor(lang)
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val wantedName = if (lang == Lang.FA) persianVoice else englishVoice
        val wanted = wantedName?.let { name -> voices.firstOrNull { it.name == name } }
        if (wanted != null) {
            val ok = runCatching { engine.voice = wanted }.isSuccess
            if (ok) {
                _status.value = _status.value.copy(activeVoice = wanted.name)
                return true
            }
        }
        val availability = runCatching { engine.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (availability < TextToSpeech.LANG_AVAILABLE) {
            if (lang == Lang.FA) {
                _status.value = _status.value.copy(persianAvailable = false, activeVoice = null)
            }
            return false
        }
        val best = TtsRanking.rank(
            voices.mapNotNull { voice ->
                runCatching {
                    TtsVoiceOption(
                        engine = engineName.orEmpty(),
                        engineLabel = "",
                        name = voice.name,
                        localeTag = voice.locale.toLanguageTag(),
                        quality = voice.quality,
                        latency = voice.latency,
                        networkRequired = voice.isNetworkConnectionRequired,
                        installed = voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true,
                    )
                }.getOrNull()
            }.filter { it.localeTag.equals(locale.toLanguageTag(), true) },
        ).firstOrNull()
        if (best != null) {
            runCatching { engine.voice = voices.first { it.name == best.name } }
            _status.value = _status.value.copy(activeVoice = best.name)
        }
        return true
    }

    private fun updateVoiceStatus() {
        val engine = tts ?: return
        val faLocale = Locale("fa", "IR")
        val faStatus = runCatching { engine.isLanguageAvailable(faLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val hasPersianVoice = voices.any { voice ->
            runCatching { voice.locale.language.equals("fa", true) }.getOrDefault(false)
        }
        _status.value = _status.value.copy(
            ready = ready,
            engineName = engineName,
            persianAvailable = faStatus >= TextToSpeech.LANG_AVAILABLE || hasPersianVoice,
            error = null,
        )
    }

    private fun localeFor(lang: Lang): Locale =
        if (lang == Lang.FA) Locale("fa", "IR") else Locale.US
}
