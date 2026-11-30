package com.hyoo.assistant.service.assist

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
                AssistantLauncherChannel.open(this)
                hide()
            }

            /** Assistant shortcut from the lock screen, handled by the system. */
            override fun onLockscreenShown() {
                super.onLockscreenShown()
                AssistantLauncherChannel.open(this)
                hide()
            }
        }
    }
}

/**
 * Hands the session over to the floating panel.
 *
 * A session lives inside a bound service, so a plain `startActivity` from it is
 * a background activity start and Android silently drops it — which is why
 * holding Home or the assistant gesture did nothing. `startVoiceActivity` is
 * the one launch route the system allows for an assistant session, and it also
 * works from the lock screen. The session UI is then hidden so the panel is not
 * covered by the (empty) assistant window.
 */
private object AssistantLauncherChannel {
    fun open(session: VoiceInteractionSession) {
        val context = session.context ?: return
        val panel = AssistLauncher.intent(context, autoListen = true)
        val launched = runCatching { session.startVoiceActivity(panel) }.isSuccess
        if (!launched) {
            AssistLauncher.start(context, autoListen = true)
        }
    }
}
