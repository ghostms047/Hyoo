package com.hyoo.assistant.service.notification

import android.service.notification.NotificationListenerService
import com.hyoo.assistant.system.NotificationAccess

/**
 * Only active after the user grants notification access. Used to read/summarise
 * notifications, clear them, and control the active media session.
 */
class HyooNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationAccess.service = this
    }

    override fun onListenerDisconnected() {
        if (NotificationAccess.service === this) NotificationAccess.service = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (NotificationAccess.service === this) NotificationAccess.service = null
        super.onDestroy()
    }
}
