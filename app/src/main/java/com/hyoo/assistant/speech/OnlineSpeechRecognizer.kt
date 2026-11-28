package com.hyoo.assistant.speech

import android.content.Context
import android.speech.SpeechRecognizer

/**
 * Cloud-capable recognition. It is only ever constructed when the user turned
 * on "Allow online recognition" in settings; Hyoo never falls back to it on its
 * own when offline recognition fails.
 */
class OnlineSpeechRecognizer : SpeechBackend(SpeechChannel.ONLINE) {

    override fun isAvailable(context: Context): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    override val prefersOffline: Boolean = false

    override fun create(context: Context): SpeechRecognizer? =
        runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
}
