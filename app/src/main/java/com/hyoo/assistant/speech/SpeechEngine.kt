package com.hyoo.assistant.speech

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.hyoo.assistant.domain.model.Lang
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SpeechEvent {
    data object Ready : SpeechEvent
    data class RmsChanged(val rms: Float) : SpeechEvent
    data class Partial(val text: String) : SpeechEvent
    data class Final(val text: String, val confidence: Float) : SpeechEvent
    data class Failed(val code: Int, val permanent: Boolean) : SpeechEvent
    data class Unavailable(val availability: SpeechAvailability) : SpeechEvent
    data object End : SpeechEvent
}

/**
 * Offline-first speech input.
 *
 * Priority is fixed and visible to the user:
 *   1. Android's on-device recogniser (never leaves the phone)
 *   2. the system recogniser with offline preferred
 *   3. cloud recognition, only if the user explicitly enabled it
 *
 * When none of the usable channels exist the engine reports
 * [SpeechEvent.Unavailable] instead of quietly switching to the network.
 */
class SpeechEngine(private val context: Context) {

    private val onDevice = OfflineSpeechRecognizer()
    private val system = AndroidSpeechRecognizer()
    private val online = OnlineSpeechRecognizer()

    private var session: SpeechSession? = null

    private val _availability = MutableStateFlow(SpeechAvailability())
    val availability: StateFlow<SpeechAvailability> = _availability.asStateFlow()

    @Volatile
    var listening: Boolean = false
        private set

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun isAvailable(): Boolean = _availability.value.isAvailable || checkAvailability(true, false).isAvailable

    /** Resolves the channel that would be used for the current settings. */
    fun checkAvailability(offlineOnly: Boolean, onlineAllowed: Boolean): SpeechAvailability {
        val installed = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
        val onDeviceSupported = onDevice.isAvailable(context)
        val channel = when {
            onDeviceSupported -> SpeechChannel.ON_DEVICE
            !installed -> SpeechChannel.NONE
            !offlineOnly && onlineAllowed -> SpeechChannel.ONLINE
            else -> SpeechChannel.SYSTEM
        }
        val reason = when (channel) {
            SpeechChannel.NONE -> "No speech recognition service is installed."
            SpeechChannel.SYSTEM -> "System recogniser with offline preferred; the speech service may use the network."
            SpeechChannel.ONLINE -> "Cloud recognition is enabled by the user."
            SpeechChannel.ON_DEVICE -> "On-device recognition."
        }
        return SpeechAvailability(
            channel = channel,
            recognizerInstalled = installed,
            onDeviceSupported = onDeviceSupported,
            offlineOnly = offlineOnly,
            onlineAllowed = onlineAllowed,
            reason = reason,
        )
    }

    fun refreshAvailability(offlineOnly: Boolean, onlineAllowed: Boolean): SpeechAvailability {
        val availability = checkAvailability(offlineOnly, onlineAllowed)
        _availability.value = availability
        return availability
    }

    fun start(
        lang: Lang,
        offlineOnly: Boolean,
        onlineAllowed: Boolean,
        onEvent: (SpeechEvent) -> Unit,
    ): Boolean {
        if (!hasPermission()) {
            onEvent(SpeechEvent.Failed(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, true))
            return false
        }
        val availability = refreshAvailability(offlineOnly, onlineAllowed)
        val backend = when (availability.channel) {
            SpeechChannel.ON_DEVICE -> onDevice
            SpeechChannel.SYSTEM -> system
            SpeechChannel.ONLINE -> online
            SpeechChannel.NONE -> null
        }
        if (backend == null) {
            onEvent(SpeechEvent.Unavailable(availability))
            return false
        }
        val recognizer = backend.create(context)
        if (recognizer == null) {
            onEvent(SpeechEvent.Unavailable(availability))
            return false
        }
        cancel()
        val active = SpeechSession(recognizer, onEvent)
        session = active
        val started = active.start(backend.intent(context, lang))
        listening = active.listening
        if (!started) {
            active.destroy()
            session = null
        }
        return started
    }

    fun stop() {
        listening = false
        session?.stop()
    }

    fun cancel() {
        listening = false
        val active = session ?: return
        session = null
        active.cancel()
        active.destroy()
    }

    fun destroy() {
        listening = false
        session?.destroy()
        session = null
    }

    companion object {
        /** Maps a [SpeechRecognizer] error to a short, honest sentence. */
        fun messageFor(code: Int, lang: Lang): Pair<String, String> = when (code) {
            SpeechRecognizer.ERROR_NO_MATCH -> "صدایی نشنیدم." to "I didn't catch that."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "حرفی نشنیدم." to "I didn't hear anything."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "برای تشخیص گفتار به اینترنت نیاز شد؛ تشخیص آفلاین در دسترس نبود." to
                    "Recognition needed the network; offline recognition wasn't available."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                "مدل زبان فارسی روی دستگاه نصب نیست." to "The Persian offline language model isn't installed."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "برای شنیدن به اجازه میکروفون نیاز دارم." to "I need microphone permission to listen."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                "تشخیص گفتار مشغول است." to "The recogniser is busy."
            else -> "تشخیص گفتار در دسترس نیست؛ می‌توانی تایپ کنی." to
                "Speech recognition is unavailable; you can type instead."
        }
    }
}
