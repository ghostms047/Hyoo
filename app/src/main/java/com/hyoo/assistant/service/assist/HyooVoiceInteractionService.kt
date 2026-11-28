package com.hyoo.assistant.service.assist

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import com.hyoo.assistant.service.AssistLauncher

/**
 * Makes Hyoo eligible for Android's default-assistant role.
 *
 * Once the role is held, the system routes the assistant gesture, the power
 * long-press (where the OEM keeps it on the assistant) and the lock-screen
 * shortcut here. The session never draws a full-screen UI: it hands off to the
 * small floating panel and hides itself.
 */
class HyooVoiceInteractionService : VoiceInteractionService() {

    override fun onReady() {
        super.onReady()
    }

    override fun onShutdown() {
        super.onShutdown()
    }
}

class HyooVoiceInteractionSessionService : VoiceInteractionSessionService() {

    override fun onNewSession(args: Bundle): VoiceInteractionSession {
        return object : VoiceInteractionSession(this) {
            override fun onShow(args: Bundle?, showFlags: Int) {
                super.onShow(args, showFlags)
                AssistantLauncherChannel.open(this@HyooVoiceInteractionSessionService)
                hide()
            }

            /** Assistant shortcut from the lock screen, handled by the system. */
            override fun onLockscreenShown() {
                super.onLockscreenShown()
                AssistantLauncherChannel.open(this@HyooVoiceInteractionSessionService)
                hide()
            }
        }
    }
}

/**
 * Small seam so the session does not need to know how the panel is started and
 * so a failure to open it is never reported as a successful invocation.
 */
private object AssistantLauncherChannel {
    fun open(service: VoiceInteractionSessionService) {
        val started = AssistLauncher.start(service, autoListen = true)
        if (!started) {
            // Fall back to the assistant activity through the system, which is
            // allowed for an assistant session even when background starts are
            // otherwise restricted.
            runCatching {
                service.startActivity(
                    Intent(Intent.ACTION_ASSIST).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
}
