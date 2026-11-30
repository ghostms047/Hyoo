package com.hyoo.assistant.domain.registry.catalog

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.MediaCollection
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.SafetyLevel
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.spec

/** Calendar, alarms, timers, files, documents and notifications. */
object ProductivityCatalog {

    fun commands(): List<CommandSpec> = buildList {
        addCalendar(this)
        addAlarms(this)
        addFiles(this)
        addNotifications(this)
    }

    private fun addCalendar(out: MutableList<CommandSpec>) = with(out) {
        add(
            spec("calendar.create", CommandCategory.CALENDAR, ActionKind.CALENDAR_CREATE, "ساخت رویداد/یادآوری", "Create an event or reminder") {
                fa("یادآوری|قرار|رویداد|جلسه|event|reminder|calendar ; بساز|بذار|بزار|اضافه کن|تنظیم کن|create|add|set")
                en("event|reminder|meeting|appointment ; create|add|set|schedule")
                example(loc("برای ساعت هفت فردا قرار با علی بزار", "Set a reminder for 7 tomorrow"))
                requireParam(ParamType.TIME, ParamType.QUERY)
                safety = SafetyLevel.CONFIRM
                needs(Capability.CALENDAR_WRITE)
            },
        )
        add(
            spec("calendar.today", CommandCategory.CALENDAR, ActionKind.CALENDAR_AGENDA, "برنامه امروز", "Today's schedule") {
                fa("برنامه|رویدادها|تقویم|events|calendar|schedule ; امروز|today")
                en("today ; schedule|events|calendar|agenda")
                example(loc("برنامه امروزم چیه؟", "What's on my calendar today?"))
                step = 0
                needs(Capability.CALENDAR_READ)
            },
        )
        add(
            spec("calendar.tomorrow", CommandCategory.CALENDAR, ActionKind.CALENDAR_AGENDA, "برنامه فردا", "Tomorrow's schedule") {
                fa("برنامه|رویدادها|تقویم|events|calendar|schedule ; فردا|tomorrow")
                en("tomorrow ; schedule|events|calendar|agenda")
                example(loc("برنامه فردام چیه؟", "What's on my calendar tomorrow?"))
                step = 1
                needs(Capability.CALENDAR_READ)
            },
        )
        add(
            spec("calendar.week", CommandCategory.CALENDAR, ActionKind.CALENDAR_AGENDA, "برنامه هفته", "This week's schedule") {
                fa("برنامه|رویدادها|تقویم|events|calendar ; این هفته|هفته|this week|week")
                en("this week|week ; schedule|events|calendar")
                example(loc("برنامه این هفته‌ام چیه؟", "What's on my calendar this week?"))
                step = 7
                needs(Capability.CALENDAR_READ)
            },
        )
        add(
            spec("calendar.next", CommandCategory.CALENDAR, ActionKind.CALENDAR_NEXT, "رویداد بعدی", "Next event") {
                fa("رویداد بعدی|قرار بعدی|جلسه بعدی|next event|next meeting")
                en("next event|next meeting|upcoming event|what's next")
                example(loc("قرار بعدیم کیه؟", "What's my next event?"))
                needs(Capability.CALENDAR_READ)
            },
        )
        add(
            spec("calendar.search", CommandCategory.CALENDAR, ActionKind.CALENDAR_SEARCH, "جستجوی رویداد", "Search events") {
                fa("تقویم|رویداد|قرار ; جستجو|پیدا کن|بگرد|دنبال|search|find")
                en("calendar|events ; search|find")
                example(loc("توی تقویم دنبال جلسه بگرد", "Search my calendar for a meeting"))
                requireParam(ParamType.QUERY)
                needs(Capability.CALENDAR_READ)
            },
        )
        add(
            spec("calendar.delete", CommandCategory.CALENDAR, ActionKind.CALENDAR_DELETE, "حذف رویداد", "Delete an event") {
                fa("رویداد|قرار|جلسه|event ; حذف|پاک کن|delete|remove")
                en("event|meeting|appointment ; delete|remove|cancel")
                example(loc("قرار ساعت ۵ رو حذف کن", "Delete the 5 o'clock meeting"))
                requireParam(ParamType.QUERY)
                safety = SafetyLevel.CONFIRM
                destructive = true
                needs(Capability.CALENDAR_WRITE)
            },
        )
    }

    private fun addAlarms(out: MutableList<CommandSpec>) = with(out) {
        add(
            spec("alarm.set", CommandCategory.CALENDAR, ActionKind.SET_ALARM, "تنظیم آلارم", "Set an alarm") {
                fa("آلارم|زنگ ساعت|ساعت بیدارباش|alarm ; برای|ساعت|بذار|تنظیم|set")
                en("alarm ; set|at|for|wake")
                example(loc("برای ساعت ۷ آلارم بذار", "Set an alarm for 7"))
                requireParam(ParamType.TIME)
            },
        )
        add(
            spec("alarm.wake", CommandCategory.CALENDAR, ActionKind.SET_ALARM, "بیدار کردن در ساعت مشخص", "Wake me up") {
                fa("بیدارم کن|منو بیدار کن|wake me ; ساعت|at|ساعت")
                en("wake me up|wake me ; at|around")
                example(loc("ساعت ۶ بیدارم کن", "Wake me up at 6"))
                requireParam(ParamType.TIME)
            },
        )
        add(
            spec("alarm.show", CommandCategory.CALENDAR, ActionKind.SHOW_ALARMS, "نمایش آلارم‌ها", "Show alarms") {
                fa("آلارم‌ها|زنگ ساعت|alarms ; نشون بده|باز کن|show|list")
                en("alarms ; show|open|list|see")
                example(loc("آلارم‌هامو نشون بده", "Show my alarms"))
            },
        )
        add(
            spec("timer.set", CommandCategory.CALENDAR, ActionKind.SET_TIMER, "تنظیم تایمر", "Set a timer") {
                fa("تایمر|کرنومتر|timer ; بذار|تنظیم|برای|set|start")
                en("timer ; set|start|for")
                example(loc("یه تایمر ده دقیقه‌ای بذار", "Set a 10-minute timer"))
                requireParam(ParamType.DURATION)
            },
        )
        listOf(5, 10, 15, 25, 30, 45, 60).forEach { minutes ->
            val faLabel = "$minutes دقیقه"
            val faWord = when (minutes) {
                5 -> "پنج"
                10 -> "ده"
                15 -> "پانزده"
                25 -> "بیست و پنج"
                30 -> "سی"
                45 -> "چهل و پنج"
                else -> "شصت"
            }
            add(
                spec("timer.quick.$minutes", CommandCategory.CALENDAR, ActionKind.SET_TIMER, "تایمر $faLabel", "$minutes minute timer") {
                    fa("تایمر|timer ; $minutes|$faWord")
                    en("timer ; $minutes")
                    example(loc("تایمر $faLabel بذار", "Set a $minutes minute timer"))
                    timeoutSeconds = minutes * 60
                },
            )
        }
        add(
            spec("timer.show", CommandCategory.CALENDAR, ActionKind.SHOW_TIMERS, "نمایش تایمرها", "Show timers") {
                fa("تایمرها|تایمر ; نشون بده|چقدر مونده|چقدر وقت|show|left|remaining")
                en("timers|timer ; show|left|remaining|how much time")
                example(loc("چقدر از تایمرم مونده؟", "How much time is left on my timer?"))
            },
        )
        add(
            spec("timer.cancel", CommandCategory.CALENDAR, ActionKind.CANCEL_TIMER, "لغو تایمر", "Cancel the timer") {
                fa("تایمر|timer ; لغو|حذف|ببند|cancel|stop")
                en("timer ; cancel|stop|delete")
                example(loc("تایمر رو لغو کن", "Cancel the timer"))
            },
        )
        add(
            spec("timer.pause", CommandCategory.CALENDAR, ActionKind.CANCEL_TIMER, "توقف موقت تایمر", "Pause the timer") {
                fa("تایمر|timer ; مکث|متوقف|pause")
                en("timer ; pause|hold")
                example(loc("تایمر رو متوقف کن", "Pause the timer"))
            },
        )
        add(
            spec("timer.resume", CommandCategory.CALENDAR, ActionKind.SHOW_TIMERS, "ادامه تایمر", "Resume the timer") {
                fa("تایمر|timer ; ادامه|resume|ادامه بده")
                en("timer ; resume|continue")
                example(loc("تایمر رو ادامه بده", "Resume the timer"))
            },
        )
    }

    private fun addFiles(out: MutableList<CommandSpec>) = with(out) {
        add(
            spec("files.open", CommandCategory.FILES, ActionKind.OPEN_FILES, "باز کردن فایل‌ها", "Open files") {
                fa("فایل‌ها|مدیر فایل|فایل منیجر|files ; باز کن|open")
                en("files|file manager ; open")
                example(loc("فایل‌ها رو باز کن", "Open files"))
            },
        )
        add(
            spec("files.downloads", CommandCategory.FILES, ActionKind.SHOW_MEDIA_COLLECTION, "نمایش دانلودها", "Show downloads") {
                fa("دانلودها|فایل‌های دانلود شده|downloads ; نشون بده|باز کن|show|open")
                en("downloads|downloaded files ; show|open")
                example(loc("دانلودهامو نشون بده", "Show my downloads"))
                mediaCollection = MediaCollection.DOWNLOADS
            },
        )
        add(
            spec("files.documents", CommandCategory.FILES, ActionKind.SHOW_MEDIA_COLLECTION, "نمایش اسناد", "Show documents") {
                fa("اسناد|مدارک|documents ; نشون بده|باز کن|show|open")
                en("documents|docs ; show|open")
                example(loc("اسناد رو نشون بده", "Show my documents"))
                mediaCollection = MediaCollection.DOCUMENTS
            },
        )
        add(
            spec("files.images", CommandCategory.FILES, ActionKind.SHOW_MEDIA_COLLECTION, "نمایش عکس‌ها", "Show images") {
                fa("عکس‌ها|تصاویر|images|pictures ; نشون بده|show")
                en("images|pictures|photos ; show|open")
                example(loc("عکس‌ها رو نشون بده", "Show my images"))
                mediaCollection = MediaCollection.IMAGES
                needs(Capability.MEDIA_IMAGES)
            },
        )
        add(
            spec("files.search", CommandCategory.FILES, ActionKind.SEARCH_FILES, "جستجوی فایل", "Search files") {
                fa("فایل|file ; جستجو|پیدا کن|search|find")
                en("file|files ; search|find|look for")
                example(loc("فایل گزارش رو پیدا کن", "Find the report file"))
                requireParam(ParamType.QUERY)
            },
        )
        add(
            spec("files.open.file", CommandCategory.FILES, ActionKind.OPEN_FILE, "باز کردن فایل", "Open a file") {
                fa("فایل|file ; باز کن|open")
                en("file ; open|view")
                example(loc("فایل قرارداد رو باز کن", "Open the contract file"))
                requireParam(ParamType.QUERY)
            },
        )
        add(
            spec("files.delete.downloads", CommandCategory.FILES, ActionKind.DELETE_DOWNLOADS, "حذف دانلودها", "Delete downloads") {
                fa("دانلودها|فایل‌های دانلود شده|downloads ; حذف|پاک کن|delete|remove")
                en("downloads|downloaded files ; delete|remove|clear")
                example(loc("همه دانلودها رو پاک کن", "Delete all downloaded files"))
                safety = SafetyLevel.CONFIRM
                destructive = true
            },
        )
        add(
            spec("files.storage", CommandCategory.FILES, ActionKind.STORAGE_INFO, "فضای حافظه", "Storage space") {
                fa("فضای حافظه|حافظه خالی|storage|فضای ذخیره‌سازی ; چقدر|نمایش|show")
                en("storage|free space ; how much|show")
                example(loc("چقدر حافظه خالی دارم؟", "How much storage is free?"))
            },
        )
    }

    private fun addNotifications(out: MutableList<CommandSpec>) = with(out) {
        add(
            spec("notifications.list", CommandCategory.NOTIFICATIONS, ActionKind.NOTIFICATIONS_LIST, "اعلان‌ها", "Notifications") {
                fa("اعلان‌ها|نوتیفیکیشن‌ها|notifications ; چی هست|چه|دارم|نشون بده|باز کن|show|list")
                en("notifications ; what|show|list|read")
                // "پنل اعلان‌ها" is the shade, not the list of notifications.
                forbidFa("پنل", "نوار", "بکش")
                forbidEn("shade", "quick settings")
                example(loc("چه اعلان‌هایی دارم؟", "What notifications do I have?"))
                needs(Capability.NOTIFICATION_LISTENER)
            },
        )
        add(
            spec("notifications.summarize", CommandCategory.NOTIFICATIONS, ActionKind.NOTIFICATIONS_SUMMARIZE, "خلاصه اعلان‌ها", "Summarize notifications") {
                fa("اعلان‌ها|نوتیفیکیشن‌ها|notifications ; خلاصه|summary|summarize")
                en("notifications ; summarize|summary|digest")
                example(loc("اعلان‌هامو خلاصه کن", "Summarize my notifications"))
                needs(Capability.NOTIFICATION_LISTENER)
            },
        )
        add(
            spec("notifications.clear", CommandCategory.NOTIFICATIONS, ActionKind.NOTIFICATIONS_CLEAR, "پاک کردن اعلان‌ها", "Clear notifications") {
                fa("اعلان‌ها|نوتیفیکیشن‌ها|notifications ; پاک کن|حذف|ببند|clear|dismiss")
                en("notifications ; clear|dismiss|delete")
                example(loc("همه اعلان‌ها رو پاک کن", "Clear all notifications"))
                safety = SafetyLevel.CONFIRM
                needs(Capability.NOTIFICATION_LISTENER)
            },
        )
        add(
            spec("notifications.open", CommandCategory.NOTIFICATIONS, ActionKind.OPEN_LAST_NOTIFICATION, "باز کردن آخرین اعلان", "Open the last notification") {
                fa("آخرین اعلان|اعلان اخیر|last notification ; باز کن|open")
                en("last notification|latest notification ; open")
                example(loc("آخرین اعلان رو باز کن", "Open my last notification"))
                needs(Capability.NOTIFICATION_LISTENER)
            },
        )
    }
}
