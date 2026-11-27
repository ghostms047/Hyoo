package com.hyoo.assistant.service.assist

import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import com.hyoo.assistant.service.AssistLauncher

/**
 * Makes Hyoo eligible for the Android default-assistant role. When the system
 * gesture (long-press home / assistant button / lock-screen shortcut) fires,
 * Hyoo shows its floating panel instead of a full-screen activity.
 */
class HyooVoiceInteractionService : VoiceInteractionService() {

    override fun onReady() {
        super.onReady()
    }
}

class HyooVoiceInteractionSessionService : VoiceInteractionSessionService() {

    override fun onNewSession(args: Bundle): VoiceInteractionSession {
        return object : VoiceInteractionSession(this) {
            override fun onShow(args: Bundle?, showFlags: Int) {
                super.onShow(args, showFlags)
                AssistLauncher.start(context, autoListen = true)
                hide()
            }
        }
    }
}
