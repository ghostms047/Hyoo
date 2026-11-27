package com.hyoo.assistant.system

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.MediaAction
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.service.notification.HyooNotificationListener

/** Bridge to the notification listener instance for media and notification data. */
object NotificationAccess {
    @Volatile
    var service: HyooNotificationListener? = null
}

class MediaSessionBridge(private val context: Context) {

    private fun componentName() = ComponentName(context, HyooNotificationListener::class.java)

    fun activeController(): MediaController? {
        if (!NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)) return null
        return try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            manager.getActiveSessions(componentName()).firstOrNull { it.playbackState != null }
        } catch (error: Exception) {
            null
        }
    }

    fun control(action: MediaAction): ActionResult {
        val controller = activeController()
            ?: return ActionResult.Unsupported(
                loc(
                    "پخش‌کننده فعالی پیدا نشد. اگر برنامه‌ای در حال پخش است، دسترسی اعلان‌ها را روشن کن.",
                    "No active player found. If something is playing, enable notification access.",
                ),
            )
        val transport = controller.transportControls
        return try {
            when (action) {
                MediaAction.PLAY -> transport.play()
                MediaAction.PAUSE -> transport.pause()
                MediaAction.PLAY_PAUSE -> {
                    if (controller.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING) {
                        transport.pause()
                    } else {
                        transport.play()
                    }
                }
                MediaAction.NEXT -> transport.skipToNext()
                MediaAction.PREVIOUS -> transport.skipToPrevious()
                MediaAction.STOP -> transport.stop()
            }
            val metadata = controller.metadata
            val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            val description = when {
                !title.isNullOrBlank() && !artist.isNullOrBlank() -> "$title — $artist"
                !title.isNullOrBlank() -> title
                else -> null
            }
            val actionFa = when (action) {
                MediaAction.PLAY -> "پخش شد"
                MediaAction.PAUSE -> "مکث شد"
                MediaAction.PLAY_PAUSE -> "پخش تغییر کرد"
                MediaAction.NEXT -> "آهنگ بعدی"
                MediaAction.PREVIOUS -> "آهنگ قبلی"
                MediaAction.STOP -> "پخش متوقف شد"
            }
            val actionEn = when (action) {
                MediaAction.PLAY -> "Playing"
                MediaAction.PAUSE -> "Paused"
                MediaAction.PLAY_PAUSE -> "Playback toggled"
                MediaAction.NEXT -> "Next track"
                MediaAction.PREVIOUS -> "Previous track"
                MediaAction.STOP -> "Playback stopped"
            }
            ActionResult.Success(
                loc(
                    if (description != null) "$actionFa: $description" else "$actionFa.",
                    if (description != null) "$actionEn: $description" else "$actionEn.",
                ),
            )
        } catch (error: Exception) {
            ActionResult.Failure(loc("کنترل پخش ممکن نشد.", "Couldn't control playback."))
        }
    }
}

class NotificationStore(
    private val context: Context,
    private val permissions: PermissionManager,
) {

    private fun service(): HyooNotificationListener? =
        if (permissions.has(Capability.NOTIFICATION_LISTENER)) NotificationAccess.service else null

    fun activeNotifications(): List<StatusBarNotification> =
        try {
            service()?.activeNotifications?.toList() ?: emptyList()
        } catch (error: Exception) {
            emptyList()
        }

    fun list(lang: Lang, limit: Int = 5): ActionResult {
        val notifications = activeNotifications()
        if (notifications.isEmpty()) {
            return ActionResult.Success(
                loc(
                    if (permissions.has(Capability.NOTIFICATION_LISTENER)) "اعلان جدیدی نداری." else "برای خواندن اعلان‌ها دسترسی اعلان لازم است.",
                    if (permissions.has(Capability.NOTIFICATION_LISTENER)) "You have no notifications." else "Notification access is needed to read notifications.",
                ),
            )
        }
        val grouped = notifications.groupBy { packageLabel(it.packageName) }
        val summary = grouped.entries
            .sortedByDescending { it.value.size }
            .take(limit)
            .joinToString(lang.separator()) { "${it.key} (${it.value.size})" }
        return ActionResult.Success(
            loc(
                "$summary — در کل ${notifications.size} اعلان.",
                "$summary — ${notifications.size} total.",
            ),
            detail = notifications.firstOrNull()?.let { notification ->
                loc(
                    notification.notification.extras.getCharSequence("android.title")?.toString() ?: "",
                    notification.notification.extras.getCharSequence("android.title")?.toString() ?: "",
                )
            },
        )
    }

    fun summarize(lang: Lang): ActionResult {
        val notifications = activeNotifications()
        if (notifications.isEmpty()) return list(lang)
        val grouped = notifications.groupBy { packageLabel(it.packageName) }
        val top = grouped.entries.sortedByDescending { it.value.size }
            .take(3)
            .joinToString(", ") { "${it.key} ×${it.value.size}" }
        return ActionResult.Success(
            loc(
                "${notifications.size} اعلان از ${grouped.size} برنامه: $top.",
                "${notifications.size} notifications from ${grouped.size} apps: $top.",
            ),
        )
    }

    fun clearAll(): ActionResult {
        val listener = service()
            ?: return ActionResult.NeedsPermission(
                Capability.NOTIFICATION_LISTENER,
                loc("برای پاک کردن اعلان‌ها به دسترسی اعلان نیاز دارم.", "I need notification access to clear notifications."),
            )
        val count = activeNotifications().size
        return try {
            listener.cancelAllNotifications()
            ActionResult.Success(
                loc("$count اعلان پاک شد.", "$count notifications cleared."),
            )
        } catch (error: Exception) {
            ActionResult.Failure(loc("اعلان‌ها پاک نشدند.", "Couldn't clear notifications."))
        }
    }

    fun openLast(): ActionResult {
        val notification = activeNotifications().firstOrNull()
            ?: return ActionResult.Success(loc("اعلانی وجود ندارد.", "There are no notifications."))
        val pending = notification.notification.contentIntent
            ?: return ActionResult.Unsupported(loc("این اعلان بازشدنی نیست.", "That notification can't be opened."))
        return try {
            pending.send()
            ActionResult.Success(loc("آخرین اعلان باز شد.", "Opened the latest notification."))
        } catch (error: Exception) {
            ActionResult.Failure(loc("اعلان باز نشد.", "Couldn't open the notification."))
        }
    }

    private fun packageLabel(packageName: String): String = try {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    } catch (error: Exception) {
        packageName
    }

    private fun Lang.separator(): String = if (this == Lang.FA) "، " else ", "
}

/** Guards API level checks for notification listener calls. */
fun supportsNotificationFilter(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
