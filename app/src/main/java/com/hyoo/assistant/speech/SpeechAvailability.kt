package com.hyoo.assistant.speech

/** Which recogniser is actually doing the work. */
enum class SpeechChannel {
    /** Guaranteed on-device recognition (Android 12+ on-device service). */
    ON_DEVICE,

    /** The system recogniser with offline preferred; the service decides. */
    SYSTEM,

    /** Cloud recognition, only after the user turned it on explicitly. */
    ONLINE,

    /** Nothing usable on this device. */
    NONE,
}

/** Honest description of what voice input can do right now. */
data class SpeechAvailability(
    val channel: SpeechChannel = SpeechChannel.NONE,
    val recognizerInstalled: Boolean = false,
    val onDeviceSupported: Boolean = false,
    val offlineOnly: Boolean = true,
    val onlineAllowed: Boolean = false,
    val reason: String? = null,
) {
    val isAvailable: Boolean get() = channel != SpeechChannel.NONE
    val isGuaranteedOffline: Boolean get() = channel == SpeechChannel.ON_DEVICE

    /** Short machine-readable state for the UI badge. */
    val indicator: String
        get() = when (channel) {
            SpeechChannel.ON_DEVICE -> "offline"
            SpeechChannel.SYSTEM -> "system"
            SpeechChannel.ONLINE -> "online"
            SpeechChannel.NONE -> "unavailable"
        }
}
