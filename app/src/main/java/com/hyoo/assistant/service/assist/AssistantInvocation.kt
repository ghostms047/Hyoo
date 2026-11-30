package com.hyoo.assistant.service.assist

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.hyoo.assistant.domain.model.Loc
import com.hyoo.assistant.domain.model.loc

/** One way the user can bring Hyoo up, and whether this phone really has it. */
data class InvocationPath(
    val id: String,
    val title: Loc,
    val available: Boolean,
    val detail: Loc,
)

/**
 * Reports the invocation routes Android actually exposes on this device.
 *
 * Hyoo never intercepts hardware keys. Holding Power, holding Home or the
 * assistant gesture are all delivered by the system to whichever app holds
 * `ROLE_ASSISTANT`; when that role is not held the path is reported as
 * unavailable with the settings step needed to enable it.
 */
object AssistantInvocation {

    const val NAV_MODE_UNKNOWN = -1
    const val NAV_MODE_THREE_BUTTON = 0
    /** 1 = two-button, 2 = gesture navigation (Android 10+). */
    const val NAV_MODE_GESTURE = 2

    fun navigationMode(context: Context): Int =
        runCatching {
            Settings.Secure.getInt(context.contentResolver, "navigation_mode", NAV_MODE_UNKNOWN)
        }.getOrDefault(NAV_MODE_UNKNOWN)

    fun isThreeButton(context: Context): Boolean =
        navigationMode(context) in NAV_MODE_THREE_BUTTON..1

    fun paths(
        context: Context,
        assistantRoleHeld: Boolean,
        canDrawOverlays: Boolean,
    ): List<InvocationPath> {
        val threeButton = isThreeButton(context)
        // Android 12 turned the power long-press into the power menu and stopped
        // routing it to the assistant, whatever role the app holds.
        val powerReachesAssistant = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        return listOf(
            InvocationPath(
                id = "power",
                title = loc("دکمه پاور (نگه‌داشتن)", "Power button (hold)"),
                available = assistantRoleHeld && powerReachesAssistant,
                detail = when {
                    !powerReachesAssistant -> loc(
                        "از اندروید ۱۲ به بعد، نگه‌داشتن دکمه پاور منوی پاور را باز می‌کند و اندروید این کلید را به هیچ برنامه‌ای نمی‌دهد. بجایش دکمه هوم در ناوبری سه‌دکمه‌ای، اشاره‌ی دستیار، حباب شناور یا کاشی تنظیمات سریع را استفاده کن.",
                        "From Android 12 on, holding Power opens the power menu and Android never hands that key to apps. Use holding Home with three-button navigation, the assistant gesture, the floating bubble or the Quick Settings tile instead.",
                    )
                    assistantRoleHeld -> loc(
                        "نگه‌داشتن دکمه پاور دستیار پیش‌فرض را باز می‌کند. اگر سازنده‌ی گوشی آن را به دستیار خودش داده باشد، از اشاره‌ی دستیار استفاده کن.",
                        "Holding Power opens the default assistant. If your manufacturer gives that to its own assistant, use the assistant gesture instead.",
                    )
                    else -> loc(
                        "اول هیو را دستیار پیش‌فرض کن؛ بعد نگه‌داشتن دکمه پاور به هیو می‌رسد.",
                        "Set Hyoo as the default assistant first; then holding Power reaches Hyoo.",
                    )
                },
            ),
            InvocationPath(
                id = if (threeButton) "home" else "gesture",
                title = if (threeButton) {
                    loc("دکمه هوم (نگه‌داشتن)", "Home button (hold)")
                } else {
                    loc("اشاره‌ی دستیار", "Assistant gesture")
                },
                available = assistantRoleHeld,
                detail = if (threeButton) {
                    loc(
                        "در ناوبری سه‌دکمه‌ای، نگه‌داشتن دکمه هوم دستیار پیش‌فرض را باز می‌کند.",
                        "With three-button navigation, holding Home opens the default assistant.",
                    )
                } else {
                    loc(
                        "در ناوبری اشاره‌ای، از گوشه‌ی پایین صفحه به سمت بالا بکش.",
                        "With gesture navigation, swipe up from the bottom corner of the screen.",
                    )
                },
            ),
            InvocationPath(
                id = "bubble",
                title = loc("حباب شناور هیو", "Hyoo floating bubble"),
                available = canDrawOverlays,
                detail = if (canDrawOverlays) {
                    loc("حباب روی هر برنامه‌ای نمایش داده می‌شود؛ با یک ضربه باز می‌شود.", "The bubble sits over any app and opens with one tap.")
                } else {
                    loc("برای نمایش روی برنامه‌ها، اجازه‌ی «نمایش روی برنامه‌های دیگر» را بده.", "Allow “Display over other apps” to use the bubble.")
                },
            ),
            InvocationPath(
                id = "tile",
                title = loc("کاشی تنظیمات سریع", "Quick Settings tile"),
                available = true,
                detail = loc(
                    "کاشی هیو را از پنل تنظیمات سریع اضافه کن.",
                    "Add the Hyoo tile from the Quick Settings panel.",
                ),
            ),
            InvocationPath(
                id = "widget",
                title = loc("ویجت صفحه اصلی", "Home-screen widget"),
                available = true,
                detail = loc("ویجت هیو را به صفحه اصلی اضافه کن.", "Add the Hyoo widget to your home screen."),
            ),
        )
    }

    /** The one-line truth about the power key, used in settings. */
    fun powerNote(): Loc = loc(
        "هیو دکمه‌های سخت‌افزاری را رهگیری نمی‌کند. نگه‌داشتن پاور فقط از راه رسمی دستیار پیش‌فرض کار می‌کند و بعضی سازنده‌ها آن را به دستیار خودشان می‌دهند؛ در آن حالت اشاره‌ی دستیار یا حباب شناور را استفاده کن.",
        "Hyoo does not intercept hardware keys. Holding Power only works through the official default-assistant route, and some manufacturers route it to their own assistant; in that case use the assistant gesture or the floating bubble.",
    )
}
