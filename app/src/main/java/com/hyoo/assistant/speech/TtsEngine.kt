package com.hyoo.assistant.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.hyoo.assistant.domain.model.Lang
import java.util.Locale
import java.util.UUID

/** Persistent TTS wrapper; falls back gracefully when a Persian voice is absent. */
class TtsEngine(private val context: Context) {

    private data class Request(
        val text: String,
        val lang: Lang,
        val rate: Float,
        val pitch: Float,
        val volume: Float,
    )

    private var tts: TextToSpeech? = null
    private var ready = false
    private var failed = false
    private var pending: Request? = null
    private val queue = ArrayDeque<Request>()

    fun isLanguageAvailable(lang: Lang): Boolean {
        val engine = tts ?: return false
        if (!ready) return false
        val locale = if (lang == Lang.FA) Locale("fa", "IR") else Locale.US
        return engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
    }

    fun speak(text: String, lang: Lang, rate: Float, pitch: Float, volume: Float) {
        if (text.isBlank()) return
        val request = Request(text, lang, rate, pitch, volume)
        ensureEngine()
        if (!ready) {
            pending = request
            return
        }
        if (pending != null) {
            pending = null
            if (queue.size < 2) queue.addLast(request)
        }
        speakNow(engine = tts, request = request)
    }

    fun stop() {
        queue.clear()
        pending = null
        try {
            tts?.stop()
        } catch (error: Exception) {
            // Nothing playing.
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (error: Exception) {
            // Already shut down.
        }
        tts = null
        ready = false
    }

    private fun ensureEngine() {
        if (tts != null || failed) return
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        val next = queue.removeFirstOrNull()
                        if (next != null) speakNow(tts, next)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        val next = queue.removeFirstOrNull()
                        if (next != null) speakNow(tts, next)
                    }
                })
                pending?.let {
                    pending = null
                    speakNow(tts, it)
                }
            } else {
                failed = true
            }
        }
    }

    private fun speakNow(engine: TextToSpeech?, request: Request) {
        if (engine == null) return
        val locale = if (request.lang == Lang.FA) Locale("fa", "IR") else Locale.US
        val availability = engine.setLanguage(locale)
        if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Keep the correct-language request; the engine will use its default
            // voice. The UI tells the user when no Persian voice is installed.
            engine.language = Locale.getDefault()
        }
        engine.setSpeechRate(request.rate.coerceIn(0.5f, 2.0f))
        engine.setPitch(request.pitch.coerceIn(0.5f, 2.0f))
        val params = android.os.Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, request.volume.coerceIn(0f, 1f))
        }
        engine.speak(request.text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
    }
}
