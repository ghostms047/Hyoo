package com.hyoo.assistant.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.hyoo.assistant.domain.model.Lang

sealed interface SpeechEvent {
    data object Ready : SpeechEvent
    data class RmsChanged(val rms: Float) : SpeechEvent
    data class Partial(val text: String) : SpeechEvent
    data class Final(val text: String, val confidence: Float) : SpeechEvent
    data class Failed(val code: Int, val permanent: Boolean) : SpeechEvent
    data object End : SpeechEvent
}

/**
 * Thin, lifecycle-safe wrapper over the system SpeechRecognizer. Persian is
 * requested as fa-IR; the engine also accepts mixed Persian/English because the
 * system recogniser returns both scripts.
 */
class SpeechEngine(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null

    @Volatile
    var listening: Boolean = false
        private set

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(lang: Lang, preferOffline: Boolean, onEvent: (SpeechEvent) -> Unit): Boolean {
        if (!hasPermission() || !isAvailable()) {
            onEvent(SpeechEvent.Failed(SpeechRecognizer.ERROR_CLIENT, true))
            return false
        }
        val engine = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
        engine.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = onEvent(SpeechEvent.Ready)
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = onEvent(SpeechEvent.RmsChanged(rmsdB))
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                listening = false
                onEvent(SpeechEvent.End)
            }

            override fun onError(error: Int) {
                listening = false
                val permanent = error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                onEvent(SpeechEvent.Failed(error, permanent))
            }

            override fun onResults(results: Bundle?) {
                listening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                val text = matches?.firstOrNull()?.trim().orEmpty()
                val confidence = scores?.firstOrNull() ?: if (text.isNotBlank()) 0.85f else 0f
                if (text.isBlank()) {
                    onEvent(SpeechEvent.Failed(SpeechRecognizer.ERROR_NO_MATCH, false))
                } else {
                    onEvent(SpeechEvent.Final(text, confidence.coerceIn(0f, 1f)))
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!text.isNullOrBlank()) onEvent(SpeechEvent.Partial(text))
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.tag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L)
            if (preferOffline) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        return try {
            engine.startListening(intent)
            listening = true
            true
        } catch (error: Exception) {
            listening = false
            onEvent(SpeechEvent.Failed(SpeechRecognizer.ERROR_CLIENT, true))
            false
        }
    }

    fun stop() {
        if (!listening) return
        listening = false
        try {
            recognizer?.stopListening()
        } catch (error: Exception) {
            // Recogniser already stopped.
        }
    }

    fun cancel() {
        listening = false
        try {
            recognizer?.cancel()
        } catch (error: Exception) {
            // Nothing to cancel.
        }
    }

    fun destroy() {
        listening = false
        try {
            recognizer?.destroy()
        } catch (error: Exception) {
            // Already released.
        }
        recognizer = null
    }
}
