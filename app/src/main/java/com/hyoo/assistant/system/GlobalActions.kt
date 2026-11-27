package com.hyoo.assistant.system

import android.accessibilityservice.AccessibilityService
import android.os.Build
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.GlobalAction
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.service.accessibility.HyooAccessibilityService

/**
 * Back/home/recents/quick-settings/lock through the optional accessibility
 * service. That is the only public way for a third-party app to do these.
 */
object GlobalActions {

    fun perform(action: GlobalAction): ActionResult {
        val service = HyooAccessibilityService.instance
            ?: return ActionResult.NeedsPermission(
                Capability.ACCESSIBILITY,
                loc(
                    "برای این کار باید سرویس دسترس‌پذیری هیو را روشن کنی.",
                    "Turn on Hyoo's accessibility service to do that.",
                ),
            )
        val code = when (action) {
            GlobalAction.BACK -> AccessibilityService.GLOBAL_ACTION_BACK
            GlobalAction.HOME -> AccessibilityService.GLOBAL_ACTION_HOME
            GlobalAction.RECENTS -> AccessibilityService.GLOBAL_ACTION_RECENTS
            GlobalAction.NOTIFICATIONS -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
            GlobalAction.QUICK_SETTINGS -> AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
            GlobalAction.POWER_DIALOG -> AccessibilityService.GLOBAL_ACTION_POWER_DIALOG
            GlobalAction.LOCK -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
            } else {
                return ActionResult.Unsupported(
                    loc("قفل صفحه با دسترس‌پذیری از اندروید ۹ به بعد ممکن است.", "Locking by accessibility needs Android 9+."),
                )
            }
        }
        val performed = try {
            service.performGlobalAction(code)
        } catch (error: Exception) {
            false
        }
        val (fa, en) = when (action) {
            GlobalAction.BACK -> "بازگشت انجام شد." to "Went back."
            GlobalAction.HOME -> "به صفحه خانه رفتیم." to "Went home."
            GlobalAction.RECENTS -> "برنامه‌های اخیر باز شد." to "Opened recent apps."
            GlobalAction.NOTIFICATIONS -> "پنل اعلان باز شد." to "Opened the notification shade."
            GlobalAction.QUICK_SETTINGS -> "تنظیمات سریع باز شد." to "Opened quick settings."
            GlobalAction.POWER_DIALOG -> "منوی پاور باز شد." to "Opened the power menu."
            GlobalAction.LOCK -> "صفحه قفل شد." to "Locked the screen."
        }
        return if (performed) {
            ActionResult.Success(loc(fa, en))
        } else {
            ActionResult.Failure(loc("این کار انجام نشد.", "That action didn't go through."))
        }
    }
}
