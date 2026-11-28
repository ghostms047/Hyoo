package com.hyoo.assistant.speech

import android.content.Context
import android.speech.SpeechRecognizer

/**
 * The phone's configured recognition service, asked to prefer offline
 * processing ([android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE]).
 *
 * This is the documented offline path on Android versions without the
 * on-device recogniser API. The final decision belongs to the speech service,
 * which is why Hyoo labels this channel as "system" rather than "offline".
 */
class AndroidSpeechRecognizer : SpeechBackend(SpeechChannel.SYSTEM) {

    override fun isAvailable(context: Context): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    override val prefersOffline: Boolean = true

    override fun create(context: Context): SpeechRecognizer? =
        runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
}
