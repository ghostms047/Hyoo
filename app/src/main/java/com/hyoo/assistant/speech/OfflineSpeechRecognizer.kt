package com.hyoo.assistant.speech

import android.content.Context
import android.os.Build
import android.speech.SpeechRecognizer

/**
 * Android's on-device recogniser (API 31+). Audio is processed by the local
 * speech service, so Persian commands keep working without a connection when
 * the system has the language downloaded.
 *
 * There is no public API to ask "is fa-IR installed?" without recording, so
 * Hyoo reports the honest states it can check and maps language errors from the
 * service, instead of claiming a model it cannot see.
 */
class OfflineSpeechRecognizer : SpeechBackend(SpeechChannel.ON_DEVICE) {

    override fun isAvailable(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

    override val prefersOffline: Boolean = true

    override fun create(context: Context): SpeechRecognizer? {
        if (!isAvailable(context)) return null
        return runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
    }
}
