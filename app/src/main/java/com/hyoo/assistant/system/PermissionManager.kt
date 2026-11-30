package com.hyoo.assistant.system

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Loc
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.service.accessibility.HyooAccessibilityService

data class PermissionStatus(
    val capability: Capability,
    val label: Loc,
    val granted: Boolean,
    val runtime: Boolean,
    val note: Loc? = null,
)

/** Single source of truth for what Hyoo may actually do on this device. */
class PermissionManager(private val context: Context) {

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun has(capability: Capability): Boolean = when (capability) {
        Capability.MICROPHONE -> granted(Manifest.permission.RECORD_AUDIO)
        Capability.CAMERA -> granted(Manifest.permission.CAMERA)
        Capability.FLASHLIGHT -> true
        Capability.WRITE_SETTINGS -> Settings.System.canWrite(context)
        Capability.SYSTEM_ALERT_WINDOW -> Settings.canDrawOverlays(context)
        Capability.CONTACTS -> granted(Manifest.permission.READ_CONTACTS)
        Capability.CALL -> granted(Manifest.permission.CALL_PHONE)
        Capability.SMS -> granted(Manifest.permission.SEND_SMS)
        Capability.CALENDAR_READ -> granted(Manifest.permission.READ_CALENDAR)
        Capability.CALENDAR_WRITE -> granted(Manifest.permission.WRITE_CALENDAR)
        Capability.LOCATION ->
            granted(Manifest.permission.ACCESS_COARSE_LOCATION) || granted(Manifest.permission.ACCESS_FINE_LOCATION)
        Capability.MEDIA_IMAGES -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                granted(Manifest.permission.READ_MEDIA_IMAGES)
            } else {
                granted(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        Capability.MEDIA_AUDIO -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                granted(Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                granted(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        Capability.NOTIFICATION_LISTENER ->
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        Capability.ACCESSIBILITY -> isAccessibilityEnabled()
        Capability.DND_ACCESS -> {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.isNotificationPolicyAccessGranted
        }
        Capability.DEFAULT_ASSISTANT -> isDefaultAssistant()
        Capability.NOTIFICATIONS_POST -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                granted(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                true
            }
        }
    }

    fun runtimePermission(capability: Capability): String? = when (capability) {
        Capability.MICROPHONE -> Manifest.permission.RECORD_AUDIO
        Capability.CAMERA, Capability.FLASHLIGHT -> Manifest.permission.CAMERA
        Capability.CONTACTS -> Manifest.permission.READ_CONTACTS
        Capability.CALL -> Manifest.permission.CALL_PHONE
        Capability.SMS -> Manifest.permission.SEND_SMS
        Capability.CALENDAR_READ -> Manifest.permission.READ_CALENDAR
        Capability.CALENDAR_WRITE -> Manifest.permission.WRITE_CALENDAR
        Capability.LOCATION -> Manifest.permission.ACCESS_FINE_LOCATION
        Capability.MEDIA_IMAGES -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        Capability.MEDIA_AUDIO -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        Capability.NOTIFICATIONS_POST -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.POST_NOTIFICATIONS
        } else {
            null
        }
        else -> null
    }

    /** Intent that opens the right system screen for a special capability. */
    fun settingsIntent(capability: Capability): Intent? {
        val packageUri = Uri.parse("package:${context.packageName}")
        return when (capability) {
            Capability.WRITE_SETTINGS ->
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, packageUri)
            Capability.SYSTEM_ALERT_WINDOW ->
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri)
            Capability.DND_ACCESS ->
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            Capability.NOTIFICATION_LISTENER ->
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            Capability.ACCESSIBILITY ->
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            Capability.DEFAULT_ASSISTANT -> roleRequestIntent()
                ?: Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
            Capability.NOTIFICATIONS_POST ->
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            else -> null
        }
    }

    fun roleRequestIntent(): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return null
        if (!roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) return null
        return roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
    }

    fun isDefaultAssistant(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
            }
        }
        val assistant = Settings.Secure.getString(context.contentResolver, "assistant")
        return assistant?.contains(context.packageName) == true
    }

    fun isAccessibilityEnabled(): Boolean {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
        if (!manager.isEnabled) return false
        return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == context.packageName }
    }

    fun label(capability: Capability): Loc = when (capability) {
        Capability.MICROPHONE -> loc("میکروفون", "Microphone")
        Capability.CAMERA -> loc("دوربین", "Camera")
        Capability.FLASHLIGHT -> loc("چراغ قوه", "Flashlight")
        Capability.WRITE_SETTINGS -> loc("تغییر تنظیمات سیستم", "Modify system settings")
        Capability.SYSTEM_ALERT_WINDOW -> loc("نمایش روی برنامه‌ها", "Display over other apps")
        Capability.CONTACTS -> loc("مخاطبین", "Contacts")
        Capability.CALL -> loc("تماس تلفنی", "Phone calls")
        Capability.SMS -> loc("پیامک", "Messages")
        Capability.CALENDAR_READ -> loc("خواندن تقویم", "Read calendar")
        Capability.CALENDAR_WRITE -> loc("نوشتن در تقویم", "Write calendar")
        Capability.LOCATION -> loc("موقعیت مکانی", "Location")
        Capability.MEDIA_IMAGES -> loc("عکس‌ها و ویدیو", "Photos and video")
        Capability.MEDIA_AUDIO -> loc("فایل‌های صوتی", "Audio files")
        Capability.NOTIFICATION_LISTENER -> loc("دسترسی اعلان‌ها", "Notification access")
        Capability.ACCESSIBILITY -> loc("سرویس دسترس‌پذیری", "Accessibility service")
        Capability.DND_ACCESS -> loc("کنترل مزاحم نشوید", "Do not disturb access")
        Capability.DEFAULT_ASSISTANT -> loc("دستیار پیش‌فرض", "Default assistant")
        Capability.NOTIFICATIONS_POST -> loc("ارسال اعلان", "Post notifications")
    }

    fun statuses(): List<PermissionStatus> {
        val capabilities = listOf(
            Capability.MICROPHONE,
            Capability.CAMERA,
            Capability.CONTACTS,
            Capability.CALL,
            Capability.SMS,
            Capability.CALENDAR_READ,
            Capability.CALENDAR_WRITE,
            Capability.MEDIA_IMAGES,
            Capability.MEDIA_AUDIO,
            Capability.LOCATION,
            Capability.WRITE_SETTINGS,
            Capability.SYSTEM_ALERT_WINDOW,
            Capability.DND_ACCESS,
            Capability.NOTIFICATION_LISTENER,
            Capability.ACCESSIBILITY,
            Capability.NOTIFICATIONS_POST,
            Capability.DEFAULT_ASSISTANT,
        )
        return capabilities.map { capability ->
            PermissionStatus(
                capability = capability,
                label = label(capability),
                granted = has(capability),
                runtime = runtimePermission(capability) != null,
            )
        }
    }
}
