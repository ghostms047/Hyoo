package com.hyoo.assistant.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.hyoo.assistant.domain.model.Lang

/**
 * One recognition in flight. Owns the [SpeechRecognizer] instance so every
 * backend (on-device, system, online) shares identical event handling and
 * cleanup.
 */
class SpeechSession(
    private val recognizer: SpeechRecognizer,
    private val onEvent: (SpeechEvent) -> Unit,
) {

    @Volatile
    var listening: Boolean = false
        private set

    init {
        recognizer.setRecognitionListener(object : RecognitionListener {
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
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                    error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                onEvent(SpeechEvent.Failed(error, permanent))
            }

            override fun onResults(results: Bundle?) {
                listening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                val raw = matches?.firstOrNull()?.trim().orEmpty()
                val text = SpeechTextCorrector.correct(raw)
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
                if (!text.isNullOrBlank()) onEvent(SpeechEvent.Partial(SpeechTextCorrector.correct(text)))
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
    }

    fun start(intent: Intent): Boolean = try {
        recognizer.startListening(intent)
        listening = true
        true
    } catch (error: Exception) {
        listening = false
        onEvent(SpeechEvent.Failed(SpeechRecognizer.ERROR_CLIENT, true))
        false
    }

    fun stop() {
        if (!listening) return
        listening = false
        runCatching { recognizer.stopListening() }
    }

    fun cancel() {
        listening = false
        runCatching { recognizer.cancel() }
    }

    fun destroy() {
        listening = false
        runCatching { recognizer.destroy() }
    }
}

/**
 * A selectable recognition strategy. [create] returns null when the device has
 * no service for that strategy, which is reported to the user instead of being
 * papered over.
 */
abstract class SpeechBackend(val channel: SpeechChannel) {

    abstract fun isAvailable(context: Context): Boolean

    /** Whether this backend asks the service to keep audio on the device. */
    abstract val prefersOffline: Boolean

    abstract fun create(context: Context): SpeechRecognizer?

    fun intent(context: Context, lang: Lang): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.tag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, prefersOffline)
        }
}
