package com.hyoo.assistant.service

import android.content.Context
import android.content.Intent
import com.hyoo.assistant.ui.assist.AssistActivity

/** Single entry point for every way the floating assistant can be opened. */
object AssistLauncher {

    const val EXTRA_AUTO_LISTEN = "com.hyoo.assistant.extra.AUTO_LISTEN"
    const val EXTRA_TEXT = "com.hyoo.assistant.extra.TEXT"
    const val ACTION_ASSIST = "com.hyoo.assistant.action.ASSIST"

    fun intent(context: Context, autoListen: Boolean = true, text: String? = null): Intent =
        Intent(context, AssistActivity::class.java).apply {
            action = ACTION_ASSIST
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(EXTRA_AUTO_LISTEN, autoListen)
            if (text != null) putExtra(EXTRA_TEXT, text)
        }

    fun start(context: Context, autoListen: Boolean = true, text: String? = null): Boolean = try {
        context.startActivity(intent(context, autoListen, text))
        true
    } catch (error: Exception) {
        false
    }
}
