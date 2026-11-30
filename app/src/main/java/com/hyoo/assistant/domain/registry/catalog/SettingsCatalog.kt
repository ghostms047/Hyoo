package com.hyoo.assistant.domain.registry.catalog

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.SettingsPage
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.spec

/**
 * Every Android settings screen Hyoo can open. These are the documented
 * `android.settings.*` actions, so no privileged access is required.
 */
object SettingsCatalog {

    private data class PageDef(
        val page: SettingsPage,
        val faTitle: String,
        val enTitle: String,
        val fa: String,
        val en: String,
    )

    private val pages = listOf(
        PageDef(SettingsPage.MAIN, "تنظیمات", "Settings", "تنظیمات گوشی|تنظیمات|settings", "settings|phone settings"),
        PageDef(SettingsPage.WIFI, "تنظیمات وای‌فای", "Wi-Fi settings", "تنظیمات وای فای|تنظیمات wifi|wifi settings", "wifi settings|wi-fi settings"),
        PageDef(SettingsPage.NETWORK, "تنظیمات شبکه", "Network settings", "تنظیمات شبکه|شبکه|network settings|wireless settings", "network settings|wireless settings"),
        PageDef(SettingsPage.DATA_USAGE, "مصرف داده", "Data usage", "مصرف داده|مصرف اینترنت|data usage|data usage settings", "data usage|data usage settings"),
        PageDef(SettingsPage.ROAMING, "رومینگ داده", "Data roaming", "رومینگ|data roaming|roaming settings", "data roaming|roaming settings"),
        PageDef(SettingsPage.BLUETOOTH, "تنظیمات بلوتوث", "Bluetooth settings", "تنظیمات بلوتوث|bluetooth settings", "bluetooth settings"),
        PageDef(SettingsPage.AIRPLANE, "تنظیمات حالت پرواز", "Airplane mode settings", "تنظیمات حالت پرواز|airplane mode settings", "airplane mode settings"),
        PageDef(SettingsPage.NFC, "تنظیمات NFC", "NFC settings", "تنظیمات nfc|nfc settings", "nfc settings"),
        PageDef(SettingsPage.NFC_PAYMENT, "پرداخت NFC", "NFC payment", "پرداخت nfc|nfc payment|tap and pay", "nfc payment|tap and pay"),
        PageDef(SettingsPage.LOCATION, "تنظیمات موقعیت مکانی", "Location settings", "تنظیمات موقعیت مکانی|تنظیمات مکان|location settings|location services", "location settings|location services"),
        PageDef(SettingsPage.SECURITY, "تنظیمات امنیتی", "Security settings", "تنظیمات امنیتی|امنیت|security settings|security", "security settings|security"),
        PageDef(SettingsPage.PRIVACY, "تنظیمات حریم خصوصی", "Privacy settings", "تنظیمات حریم خصوصی|privacy settings|privacy", "privacy settings|privacy dashboard"),
        PageDef(SettingsPage.APPS, "تنظیمات برنامه‌ها", "App settings", "تنظیمات برنامه‌ها|app settings|apps settings", "app settings"),
        PageDef(SettingsPage.MANAGE_APPS, "مدیریت برنامه‌ها", "Manage apps", "مدیریت برنامه‌ها|manage apps|installed apps settings", "manage apps|installed apps"),
        PageDef(SettingsPage.ALL_APPS, "همه برنامه‌ها", "All apps", "همه برنامه‌ها|لیست برنامه‌ها|all apps", "all apps|app list"),
        PageDef(SettingsPage.DEFAULT_APPS, "برنامه‌های پیش‌فرض", "Default apps", "برنامه‌های پیش‌فرض|default apps", "default apps"),
        PageDef(SettingsPage.SPECIAL_ACCESS, "دسترسی‌های ویژه", "Special app access", "دسترسی‌های ویژه|special app access", "special app access|special access"),
        PageDef(SettingsPage.NOTIFICATIONS, "تنظیمات اعلان‌ها", "Notification settings", "تنظیمات اعلان‌ها|تنظیمات نوتیفیکیشن|notification settings", "notification settings"),
        PageDef(SettingsPage.NOTIFICATION_HISTORY, "تاریخچه اعلان‌ها", "Notification history", "تاریخچه اعلان‌ها|notification history", "notification history"),
        PageDef(SettingsPage.NOTIFICATION_ACCESS, "دسترسی اعلان‌ها", "Notification access", "دسترسی اعلان‌ها|notification access|notification listener settings", "notification access"),
        PageDef(SettingsPage.NOTIFICATION_POLICY, "دسترسی مزاحم نشوید", "Do not disturb access", "دسترسی مزاحم نشوید|do not disturb access|dnd access", "do not disturb access|dnd access"),
        PageDef(SettingsPage.DND, "تنظیمات مزاحم نشوید", "Do not disturb settings", "تنظیمات مزاحم نشوید|do not disturb settings|dnd settings", "do not disturb settings"),
        PageDef(SettingsPage.SOUND, "تنظیمات صدا", "Sound settings", "تنظیمات صدا|sound settings|volume settings", "sound settings|sound"),
        PageDef(SettingsPage.DISPLAY, "تنظیمات نمایش", "Display settings", "تنظیمات نمایش|تنظیمات صفحه|display settings", "display settings|display"),
        PageDef(SettingsPage.NIGHT_DISPLAY, "نور شب", "Night light", "نور شب|night light|night display", "night light|night display"),
        PageDef(SettingsPage.BATTERY, "تنظیمات باتری", "Battery settings", "تنظیمات باتری|battery settings", "battery settings"),
        PageDef(SettingsPage.BATTERY_OPTIMIZATION, "بهینه‌سازی باتری", "Battery optimization", "بهینه‌سازی باتری|battery optimization", "battery optimization"),
        PageDef(SettingsPage.DEVICE_INFO, "درباره گوشی", "About phone", "درباره گوشی|about phone|مشخصات گوشی|device information", "about phone|device info"),
        PageDef(SettingsPage.SYSTEM_UPDATE, "به‌روزرسانی سیستم", "System update", "به‌روزرسانی سیستم|آپدیت سیستم|system update|software update", "system update|software update"),
        PageDef(SettingsPage.MEMORY_CARD, "تنظیمات کارت حافظه", "SD card settings", "کارت حافظه|sd card settings|memory card", "sd card|memory card settings"),
        PageDef(SettingsPage.STORAGE, "تنظیمات حافظه", "Storage settings", "تنظیمات حافظه|storage settings|حافظه داخلی", "storage settings|storage"),
        PageDef(SettingsPage.ACCESSIBILITY, "دسترس‌پذیری", "Accessibility settings", "دسترس‌پذیری|accessibility settings|accessibility", "accessibility settings|accessibility"),
        PageDef(SettingsPage.LANGUAGE, "زبان دستگاه", "Language settings", "زبان دستگاه|تنظیمات زبان|language settings|locale", "language settings|language"),
        PageDef(SettingsPage.INPUT_METHOD, "تنظیمات کیبورد", "Keyboard settings", "تنظیمات کیبورد|keyboard settings|input method", "keyboard settings|input method"),
        PageDef(SettingsPage.INPUT_SUBTYPE, "زبان کیبورد", "Keyboard languages", "زبان کیبورد|keyboard languages|input subtype", "keyboard languages"),
        PageDef(SettingsPage.HARD_KEYBOARD, "کیبورد فیزیکی", "Physical keyboard", "کیبورد فیزیکی|physical keyboard|hard keyboard", "physical keyboard|hard keyboard"),
        PageDef(SettingsPage.DATE, "تنظیمات تاریخ", "Date settings", "تنظیمات تاریخ|date settings|تاریخ سیستم", "date settings|date"),
        PageDef(SettingsPage.TIME, "تنظیمات ساعت", "Time settings", "تنظیمات ساعت|time settings|ساعت سیستم", "time settings|time"),
        PageDef(SettingsPage.VOICE_INPUT, "ورودی صوتی", "Voice input", "ورودی صوتی|voice input|speech settings|دستیار صوتی", "voice input|speech settings|assistant settings"),
        PageDef(SettingsPage.SEARCH, "تنظیمات جستجو", "Search settings", "تنظیمات جستجو|search settings", "search settings|search"),
        PageDef(SettingsPage.SYNC, "همگام‌سازی", "Sync settings", "همگام‌سازی|sync settings|sync", "sync settings|sync"),
        PageDef(SettingsPage.ACCOUNTS, "حساب‌ها", "Accounts", "حساب‌ها|accounts|add account|افزودن حساب", "accounts|add account"),
        PageDef(SettingsPage.USER_DICTIONARY, "دیکشنری شخصی", "Personal dictionary", "دیکشنری شخصی|personal dictionary|user dictionary", "personal dictionary|user dictionary"),
        PageDef(SettingsPage.CAST, "تنظیمات نمایش روی صفحه", "Cast settings", "cast settings|تنظیمات cast|تنظیمات کست|پخش روی تلویزیون", "cast settings|cast"),
        PageDef(SettingsPage.PRINT, "تنظیمات چاپ", "Print settings", "تنظیمات چاپ|print settings|printing", "print settings|printing"),
        PageDef(SettingsPage.VPN, "تنظیمات VPN", "VPN settings", "تنظیمات vpn|vpn settings", "vpn settings"),
        PageDef(SettingsPage.CAPTIONING, "زیرنویس زنده", "Live captions", "زیرنویس زنده|live captions|captioning", "live captions|caption settings"),
        PageDef(SettingsPage.TTS, "تنظیمات تبدیل متن به گفتار", "Text-to-speech settings", "تبدیل متن به گفتار|text to speech settings|tts settings|موتور گفتار", "text to speech settings|tts settings"),
        PageDef(SettingsPage.USAGE_ACCESS, "دسترسی اطلاعات استفاده", "Usage access", "دسترسی اطلاعات استفاده|usage access", "usage access"),
        PageDef(SettingsPage.OVERLAY, "نمایش روی برنامه‌های دیگر", "Display over other apps", "نمایش روی برنامه‌های دیگر|display over other apps|overlay permission", "display over other apps|overlay settings"),
        PageDef(SettingsPage.WRITE_SETTINGS, "تغییر تنظیمات سیستم", "Modify system settings", "تغییر تنظیمات سیستم|modify system settings|write settings", "modify system settings|write settings"),
        PageDef(SettingsPage.DEVELOPER, "تنظیمات توسعه‌دهنده", "Developer options", "تنظیمات توسعه‌دهنده|developer options|usb debugging", "developer options|usb debugging"),
        PageDef(SettingsPage.BACKUP, "پشتیبان‌گیری و بازنشانی", "Backup and reset", "پشتیبان‌گیری|بازنشانی کارخانه|backup and reset|factory reset", "backup and reset|factory reset"),
        PageDef(SettingsPage.SIM, "تنظیمات سیم‌کارت", "SIM settings", "تنظیمات سیم کارت|sim settings|sim card", "sim settings|sim"),
        PageDef(SettingsPage.DEVICE_ADMIN, "مدیریت دستگاه", "Device admin apps", "مدیریت دستگاه|device admin|device administrators", "device admin|device administrators"),
        PageDef(SettingsPage.SCREEN_LOCK, "قفل صفحه", "Screen lock", "قفل صفحه|screen lock|قفل گوشی|پین|رمز", "screen lock|lock screen settings"),
        PageDef(SettingsPage.HOME_APP, "برنامه صفحه خانه", "Home app", "برنامه صفحه خانه|home app|launcher settings|لانچر", "home app|launcher settings"),
        PageDef(SettingsPage.ZEN, "حالت تمرکز", "Focus mode", "حالت تمرکز|focus mode|zen mode", "focus mode|zen mode"),
        PageDef(SettingsPage.DREAM, "محافظ صفحه", "Screen saver", "محافظ صفحه|screen saver|daydream", "screen saver|daydream"),
        PageDef(SettingsPage.VR, "تنظیمات واقعیت مجازی", "VR settings", "واقعیت مجازی|vr settings|vr services", "vr settings"),
        PageDef(SettingsPage.ASSISTANT, "دستیار پیش‌فرض", "Default assistant", "دستیار پیش‌فرض|default assistant|assistant settings", "default assistant|assistant settings"),
    )

    fun commands(): List<CommandSpec> = pages.map { p ->
        spec(
            "settings.${p.page.name.lowercase()}",
            CommandCategory.SETTINGS,
            ActionKind.OPEN_SETTINGS_PAGE,
            p.faTitle,
            p.enTitle,
        ) {
            fa("${p.fa} ; باز کن|باز کردن|open|show")
            en("${p.en} ; open|show|take me to")
            // Persian often omits the verb: "تنظیمات وای فای"
            fa(p.fa)
            en(p.en)
            // "Quick settings" is the shade, not the Settings app.
            if (p.page == SettingsPage.MAIN) {
                forbidFa("سریع", "کاشی")
                forbidEn("quick", "tile")
            }
            example(loc("${p.faTitle} رو باز کن", "Open ${p.enTitle}"))
            page = p.page
        }
    }
}
