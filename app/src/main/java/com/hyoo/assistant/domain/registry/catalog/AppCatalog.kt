package com.hyoo.assistant.domain.registry.catalog

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.SafetyLevel
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.spec

/**
 * Per-app commands: open, app info, notification settings, storage info,
 * permissions, uninstall, store page and force-stop. Package names are hints;
 * the resolver falls back to a label search and then to the store, so an
 * unknown or renamed package never produces a dead command.
 */
object AppCatalog {

    private data class AppDef(
        val id: String,
        val fa: String,
        val en: String,
        val packages: List<String>,
        val faAliases: List<String> = emptyList(),
        val enAliases: List<String> = emptyList(),
    ) {
        val faTriggers: String get() = (listOf(fa) + faAliases).joinToString("|")
        val enTriggers: String get() = (listOf(en) + enAliases).joinToString("|")
    }

    private fun app(
        id: String,
        fa: String,
        en: String,
        packages: String,
        faAliases: String = "",
        enAliases: String = "",
    ) = AppDef(
        id = id,
        fa = fa,
        en = en,
        packages = packages.split("|").filter { it.isNotBlank() },
        faAliases = faAliases.split("|").filter { it.isNotBlank() },
        enAliases = enAliases.split("|").filter { it.isNotBlank() },
    )

    private val apps = listOf(
        app("telegram", "تلگرام", "Telegram", "org.telegram.messenger", "تلگرامم|تلگرام وب", "telegram"),
        app("whatsapp", "واتساپ", "WhatsApp", "com.whatsapp", "واتس‌اپ|واتس اپ|واتس", "whatsapp|whats app"),
        app("instagram", "اینستاگرام", "Instagram", "com.instagram.android", "اینستا|اینستاگرامم", "instagram|insta|ig"),
        app("youtube", "یوتیوب", "YouTube", "com.google.android.youtube", "یوتیوبم", "youtube|yt"),
        app("chrome", "کروم", "Chrome", "com.android.chrome", "مرورگر کروم|مرورگر", "chrome|chrome browser"),
        app("gmail", "جیمیل", "Gmail", "com.google.android.gm", "ایمیل|جی میل|جیمیل گوگل", "gmail|mail|email"),
        app("maps", "نقشه گوگل", "Google Maps", "com.google.android.apps.maps", "گوگل مپ|نقشه|مپ|گوگل مپس", "google maps|maps|map"),
        app("google", "گوگل", "Google", "com.google.android.googlequicksearchbox", "جستجوی گوگل", "google|google app"),
        app("playstore", "پلی استور", "Play Store", "com.android.vending", "گوگل پلی|پلی‌استور|استور", "play store|google play|playstore"),
        app("drive", "گوگل درایو", "Google Drive", "com.google.android.apps.docs", "درایو|گوگل درایو", "drive|google drive"),
        app("photos", "گوگل فوتوز", "Google Photos", "com.google.android.apps.photos", "فوتوز|عکس‌های گوگل|گالری گوگل", "google photos|photos"),
        app("youtubemusic", "یوتیوب موزیک", "YouTube Music", "com.google.android.apps.youtube.music", "موزیک یوتیوب", "youtube music|yt music"),
        app("spotify", "اسپاتیفای", "Spotify", "com.spotify.music", "اسپاتیفای موزیک", "spotify"),
        app("netflix", "نتفلیکس", "Netflix", "com.netflix.mediaclient", "نتفلیکس فیلم", "netflix"),
        app("facebook", "فیسبوک", "Facebook", "com.facebook.katana", "فیس بوک|فب", "facebook|fb"),
        app("x", "توییتر", "X", "com.twitter.android", "ایکس|توییتر", "x|twitter"),
        app("tiktok", "تیک تاک", "TikTok", "com.zhiliaoapp.musically", "تیک‌تاک|تیک تاک", "tiktok|tik tok"),
        app("snapchat", "اسنپ‌چت", "Snapchat", "com.snapchat.android", "اسنپ چت", "snapchat|snap chat"),
        app("linkedin", "لینکدین", "LinkedIn", "com.linkedin.android", "لینکداین", "linkedin"),
        app("pinterest", "پینترست", "Pinterest", "com.pinterest", "پینترست", "pinterest"),
        app("reddit", "ردیت", "Reddit", "com.reddit.frontpage", "ردیت", "reddit"),
        app("discord", "دیسکورد", "Discord", "com.discord", "دیسکورد", "discord"),
        app("twitch", "توییچ", "Twitch", "tv.twitch.android.app", "توییچ", "twitch"),
        app("soundcloud", "ساندکلاد", "SoundCloud", "com.soundcloud.android", "ساندکلود|ساند کلاد", "soundcloud"),
        app("shazam", "شزم", "Shazam", "com.shazam.android", "شازم", "shazam"),
        app("uber", "اوبر", "Uber", "com.ubercab", "اوبر", "uber"),
        app("amazon", "آمازون", "Amazon", "com.amazon.mShop.android.shopping", "آمازون", "amazon"),
        app("aliexpress", "علی اکسپرس", "AliExpress", "com.alibaba.aliexpresshd", "علی‌اکسپرس|الی اکسپرس", "aliexpress|ali express"),
        app("shein", "شاین", "Shein", "com.zzkko", "شاین", "shein"),
        app("booking", "بوکینگ", "Booking", "com.booking", "بوکینگ", "booking"),
        app("airbnb", "ایر بی اند بی", "Airbnb", "com.airbnb.android", "ایر‌بی‌ان‌بی|ایر بی‌ان‌بی", "airbnb"),
        app("zoom", "زوم", "Zoom", "us.zoom.videomeetings", "زوم", "zoom"),
        app("teams", "تیمز", "Microsoft Teams", "com.microsoft.teams", "مایکروسافت تیمز|تیمز", "teams|microsoft teams"),
        app("skype", "اسکایپ", "Skype", "com.skype.raider", "اسکایپ", "skype"),
        app("slack", "اسلک", "Slack", "com.Slack", "اسلک", "slack"),
        app("notion", "نوشن", "Notion", "notion.id", "نوشن", "notion"),
        app("trello", "ترلو", "Trello", "com.trello", "ترلو", "trello"),
        app("github", "گیت‌هاب", "GitHub", "com.github.android", "گیت هاب|گیتهاب", "github|git hub"),
        app("wikipedia", "ویکی‌پدیا", "Wikipedia", "org.wikipedia", "ویکی پدیا|ویکیپدیا", "wikipedia|wiki"),
        app("kindle", "کیندل", "Kindle", "com.amazon.kindle", "کیندل|کتاب", "kindle"),
        app("duolingo", "دولینگو", "Duolingo", "com.duolingo", "دولینگو", "duolingo"),
        app("canva", "کانوا", "Canva", "com.canva.editor", "کانوا", "canva"),
        app("capcut", "کپ‌کات", "CapCut", "com.lemon.lvoverseas", "کپ کات|کپکات", "capcut|cap cut"),
        app("vlc", "وی‌ال‌سی", "VLC", "org.videolan.vlc", "وی ال سی|پلیر وی ال سی", "vlc|vlc player"),
        app("mxplayer", "ام‌ایکس پلیر", "MX Player", "com.mxtech.videoplayer.ad", "ام ایکس پلیر|پلیر", "mx player|mxplayer"),
        app("acrobat", "آکروبات", "Adobe Acrobat", "com.adobe.reader", "آکروبات ریدر|پی دی اف خوان", "acrobat|adobe reader|pdf reader"),
        app("office", "آفیس", "Microsoft Office", "com.microsoft.office.officehubrow", "مایکروسافت آفیس|آفیس", "office|microsoft office"),
        app("wps", "دبلیو پی اس", "WPS Office", "cn.wps.moffice_eng", "دبلیوپی‌اس|دبیلو پی اس", "wps|wps office"),
        app("dropbox", "دراپ‌باکس", "Dropbox", "com.dropbox.android", "دراپ باکس|دراپباکس", "dropbox"),
        app("onedrive", "وان‌درایو", "OneDrive", "com.microsoft.skydrive", "وان درایو|واندرایو", "onedrive|one drive"),
        app("firefox", "فایرفاکس", "Firefox", "org.mozilla.firefox", "فایرفاکس|مرورگر فایرفاکس", "firefox"),
        app("opera", "اپرا", "Opera", "com.opera.browser", "اپرا|مرورگر اپرا", "opera"),
        app("brave", "بریو", "Brave", "com.brave.browser", "بریو|مرورگر بریو", "brave"),
        app("edge", "مایکروسافت اج", "Microsoft Edge", "com.microsoft.emmx", "اج|مرورگر اج", "edge|microsoft edge"),
        app("signal", "سیگنال", "Signal", "org.thoughtcrime.securesms", "سیگنال", "signal"),
        app("viber", "وایبر", "Viber", "com.viber.voip", "وایبر", "viber"),
        app("imo", "ایمو", "imo", "com.imo.android.imoim", "ایمو", "imo"),
        app("truecaller", "ترکالر", "Truecaller", "com.truecaller", "تروکالر", "truecaller"),
        app("paypal", "پی‌پال", "PayPal", "com.paypal.android.p2pmobile", "پی پال|پیپال", "paypal"),
        app("keep", "گوگل کیپ", "Google Keep", "com.google.android.keep", "کیپ|یادداشت گوگل|نوت", "keep|google keep|notes"),
        app("gcalendar", "تقویم گوگل", "Google Calendar", "com.google.android.calendar", "تقویم|گوگل کلندر|کلندر", "google calendar|calendar"),
        app("translate", "مترجم گوگل", "Google Translate", "com.google.android.apps.translate", "ترجمه|مترجم|گوگل ترنسلیت", "translate|google translate"),
        app("meet", "گوگل میت", "Google Meet", "com.google.android.apps.tachyon", "میت|گوگل میت", "meet|google meet"),
        app("googlenews", "گوگل نیوز", "Google News", "com.google.android.apps.magazines", "اخبار گوگل|نیوز", "google news|news"),
        app("tasks", "گوگل تسک", "Google Tasks", "com.google.android.apps.tasks", "تسک|کارها", "tasks|google tasks"),
        app("gdocs", "گوگل داکس", "Google Docs", "com.google.android.apps.docs.editors.docs", "داکس|مستندات|گوگل داک", "docs|google docs"),
        app("gsheets", "گوگل شیتس", "Google Sheets", "com.google.android.apps.docs.editors.sheets", "شیتس|اکسل|صفحه گسترده", "sheets|google sheets"),
        app("gslides", "گوگل اسلایدز", "Google Slides", "com.google.android.apps.docs.editors.slides", "اسلایدز|ارائه", "slides|google slides"),
        app("clock", "ساعت", "Clock", "com.google.android.deskclock|com.android.deskclock", "ساعت گوشی|الارم|زنگ ساعت", "clock|alarm clock"),
        app("calculator", "ماشین حساب", "Calculator", "com.google.android.calculator|com.android.calculator2", "ماشین‌حساب|حسابگر", "calculator|calc"),
        app("acalendar", "تقویم گوشی", "Device Calendar", "com.android.calendar", "تقویم گوشی", "calendar app|device calendar"),
        app("contacts", "مخاطبین", "Contacts", "com.android.contacts|com.google.android.contacts", "دفترچه تلفن|کانتکت", "contacts|phonebook|address book"),
        app("phone", "تلفن", "Phone", "com.android.dialer|com.google.android.dialer", "دایلر|صفحه شماره‌گیری|شماره‌گیر", "phone|phone app"),
        app("messages", "پیام‌ها", "Messages", "com.google.android.apps.messaging|com.android.mms", "پیامک|اس‌ام‌اس|پیام", "messages|sms|messaging"),
        app("camera", "دوربین", "Camera", "com.android.camera|com.google.android.GoogleCamera|com.android.camera2", "دوربین گوشی|کمرا", "camera"),
        app("files", "فایل‌ها", "Files", "com.android.documentsui|com.google.android.documentsui", "مدیر فایل|فایل منیجر|حافظه", "files|file manager"),
        app("settings", "تنظیمات گوشی", "Phone Settings", "com.android.settings", "ستینگ", "system settings"),
        app("waze", "ویز", "Waze", "com.waze", "ویز|مسیریاب ویز", "waze"),
        app("earth", "گوگل ارث", "Google Earth", "com.google.earth", "گوگل ارث|ارث", "earth|google earth"),
        app("lens", "گوگل لنز", "Google Lens", "com.google.ar.lens", "لنز|گوگل لنز", "lens|google lens"),
        app("googletv", "گوگل تی‌وی", "Google TV", "com.google.android.videos", "پلی فیلم|گوگل تی وی|فیلم", "google tv|play movies"),
        app("fit", "گوگل فیت", "Google Fit", "com.google.android.apps.fitness", "فیت|گوگل فیت", "fit|google fit"),
        app("authenticator", "گوگل آتنتیکیتور", "Authenticator", "com.google.android.apps.authenticator2", "آتنتیکیتور|کد ورود", "authenticator|google authenticator"),
        app("wallet", "کیف پول گوگل", "Google Wallet", "com.google.android.apps.walletnfcrel", "کیف پول|گوگل والت", "wallet|google wallet"),
        app("googleone", "گوگل وان", "Google One", "com.google.android.apps.subscriptions.red", "گوگل وان|اشتراک گوگل", "google one"),
        app("googlehome", "گوگل هوم", "Google Home", "com.google.android.apps.chromecast.app", "گوگل هوم|خانه هوشمند", "google home"),
        app("classroom", "کلاسروم", "Classroom", "com.google.android.apps.classroom", "کلاس روم|گوگل کلاسروم", "classroom|google classroom"),
        app("podcast", "کست‌باکس", "Podcast Addict", "com.podcast.podcasts|com.bambuna.podcastaddict", "پادکست|کست باکس", "podcast|podcast addict"),
        app("threads", "تردز", "Threads", "com.instagram.barcelona", "تردز|ترد", "threads"),
        app("rubika", "روبیکا", "Rubika", "ir.rubika.android|ir.resaneh1.iptv", "روبیکا پیام‌رسان", "rubika"),
        app("bale", "بله", "Bale", "ir.bale.android|com.bale.bale", "پیام‌رسان بله|بله", "bale"),
        app("eitaa", "ایتا", "Eitaa", "ir.eitaa.messenger|ir.eitaa.android", "ایتا پیام‌رسان", "eitaa"),
        app("soroush", "سروش", "Soroush", "com.soroush.secmessenger|ir.soroush.messenger", "سروش پلاس|سروش", "soroush|soroush plus"),
        app("divar", "دیوار", "Divar", "ir.divar", "دیوار|آگهی", "divar"),
        app("snapp", "اسنپ", "Snapp", "cab.snapp.passenger|ir.snapp.passenger", "اسنپ تاکسی|اسنپ", "snapp"),
        app("tapsi", "تپسی", "Tapsi", "com.tapsi.passenger|ir.tapsi.passenger", "تپسی تاکسی", "tapsi"),
        app("digikala", "دیجی‌کالا", "Digikala", "com.digikala", "دیجی کالا|دیجیکالا", "digikala|digi kala"),
        app("aparat", "آپارات", "Aparat", "com.aparat", "آپارات ویدیو", "aparat"),
        app("filimo", "فیلیمو", "Filimo", "com.filimo", "فیلیمو|فیلم", "filimo"),
        app("namava", "نماوا", "Namava", "com.namava", "نماوا", "namava"),
        app("bazaar", "کافه بازار", "Cafe Bazaar", "com.farsitel.bazaar", "بازار|کافه‌بازار", "bazaar|cafe bazaar"),
        app("myket", "مایکت", "Myket", "ir.mservices.market", "مایکت|مارکت", "myket"),
        app("shad", "شاد", "Shad", "ir.shad.school|com.shad.school", "شبکه شاد|شاد مدرسه", "shad"),
        app("alibaba", "علی‌بابا", "Alibaba Travels", "ir.alibaba", "علی بابا|سفر", "alibaba|alibaba travels"),
        app("balad", "بلد", "Balad", "ir.balad|com.balad.android", "بلد|مسیریاب بلد", "balad"),
        app("telewebion", "تلوبیون", "Telewebion", "com.telewebion", "تلوبیون|تلویزیون", "telewebion"),
    )

    /**
     * Persian names and aliases paired with the English app name, used when a
     * Persian query finds no installed label (e.g. آفیس → Microsoft Office).
     */
    fun namePairs(): List<Pair<String, String>> = apps.flatMap { app ->
        listOf(app.fa to app.en) + app.faAliases.map { it to app.en }
    }

    private val openVerbsFa = "باز کن|باز کردن|بازش کن|اجرا کن|اجراش کن|باز|برام باز کن|راه بنداز"
    private val openVerbsEn = "open|launch|start|run|go to"

    fun commands(): List<CommandSpec> = buildList {
        apps.forEach { app ->
            // The store page is checked before opening: "صفحه تلگرام توی استور"
            // means the store page, not Telegram itself.
            if (app.id != "playstore") {
                add(
                    spec("app.store.${app.id}", CommandCategory.APPS, ActionKind.APP_STORE_PAGE, "صفحه استور ${app.fa}", "${app.en} on the Play Store") {
                        fa("صفحه استور|پلی استور|فروشگاه|استور|توی استور|در استور|از استور ; ${app.faTriggers}")
                        en("play store|store page|store|on the play store ; ${app.enTriggers}")
                        example(loc("صفحه ${app.fa} رو توی استور باز کن", "Open ${app.en} on the Play Store"))
                        appPackageCandidates = app.packages
                        appLabel = loc(app.fa, app.en)
                    },
                )
            }
            add(
                spec("app.open.${app.id}", CommandCategory.APPS, ActionKind.OPEN_APP, "باز کردن ${app.fa}", "Open ${app.en}") {
                    fa("${app.faTriggers} ; $openVerbsFa")
                    en("${app.enTriggers} ; $openVerbsEn")
                    // "صفحه تلگرام توی استور" means the store page, not the app.
                    // "سایت X" / "website X" means the browser, not the app.
                    forbidFa("سایت", "وبسایت", "وب")
                    forbidEn("website", "site", "web")
                    if (app.id != "playstore") {
                        forbidFa("استور", "فروشگاه")
                        forbidEn("store", "play store")
                    } else {
                        // "صفحه تلگرام توی استور" must not match Play Store itself.
                        forbidFa("توی", "از استور", "در استور")
                    }
                    example(loc("${app.fa} رو باز کن", "Open ${app.en}"))
                    appPackageCandidates = app.packages
                    appLabel = loc(app.fa, app.en)
                },
            )
            add(
                spec("app.info.${app.id}", CommandCategory.APPS, ActionKind.APP_INFO, "اطلاعات ${app.fa}", "${app.en} app info") {
                    fa("اطلاعات|جزئیات|مشخصات|info ; ${app.faTriggers}")
                    en("info|app info|details ; ${app.enTriggers}")
                    example(loc("اطلاعات ${app.fa} رو نشون بده", "Show ${app.en} app info"))
                    appPackageCandidates = app.packages
                    appLabel = loc(app.fa, app.en)
                },
            )
                    add(
                spec("app.notifications.${app.id}", CommandCategory.APPS, ActionKind.APP_NOTIFICATIONS, "اعلان‌های ${app.fa}", "${app.en} notifications") {
                    fa("اعلان|نوتیفیکیشن|اعلان‌ها|notifications ; ${app.faTriggers}")
                    en("notifications|notification settings ; ${app.enTriggers}")
                    example(loc("اعلان‌های ${app.fa} رو تنظیم کن", "Open ${app.en} notification settings"))
                    appPackageCandidates = app.packages
                    appLabel = loc(app.fa, app.en)
                },
            )
            add(
                spec("app.storage.${app.id}", CommandCategory.APPS, ActionKind.APP_STORAGE, "حافظه ${app.fa}", "${app.en} storage") {
                    fa("حافظه|فضای ذخیره|storage|چقدر ; ${app.faTriggers}")
                    en("storage|storage usage|space|how much ; ${app.enTriggers}")
                    example(loc("حافظه ${app.fa} چقدره؟", "How much storage does ${app.en} use?"))
                    appPackageCandidates = app.packages
                    appLabel = loc(app.fa, app.en)
                },
            )
            add(
                spec("app.permissions.${app.id}", CommandCategory.APPS, ActionKind.APP_PERMISSIONS, "دسترسی‌های ${app.fa}", "${app.en} permissions") {
                    fa("دسترسی|دسترسی‌ها|مجوز|permissions ; ${app.faTriggers}")
                    en("permissions|app permissions ; ${app.enTriggers}")
                    example(loc("دسترسی‌های ${app.fa} رو ببین", "Check ${app.en} permissions"))
                    appPackageCandidates = app.packages
                    appLabel = loc(app.fa, app.en)
                },
            )
            add(
                spec("app.uninstall.${app.id}", CommandCategory.APPS, ActionKind.UNINSTALL_APP, "حذف ${app.fa}", "Uninstall ${app.en}") {
                    fa("حذف|پاک کن|پاک کردن|آنینستال|uninstall ; ${app.faTriggers}")
                    en("uninstall|remove|delete ; ${app.enTriggers}")
                    // Calendar events and notes are not apps.
                    forbidFa("قرار", "رویداد", "یادداشت", "event")
                    forbidEn("event", "meeting", "note")
                    example(loc("${app.fa} رو حذف کن", "Uninstall ${app.en}"))
                    appPackageCandidates = app.packages
                    appLabel = loc(app.fa, app.en)
                    safety = SafetyLevel.CONFIRM
                    destructive = true
                },
            )
            add(
                spec("app.stop.${app.id}", CommandCategory.APPS, ActionKind.APP_INFO, "بستن ${app.fa}", "Stop ${app.en}") {
                    fa("بستن|ببند|توقف|متوقف کن|force stop|close ; ${app.faTriggers}")
                    en("force stop|stop|close|kill ; ${app.enTriggers}")
                    example(loc("${app.fa} رو ببند", "Force stop ${app.en}"))
                    appPackageCandidates = app.packages
                    appLabel = loc(app.fa, app.en)
                    safety = SafetyLevel.CONFIRM
                },
            )
        }
        addScreens(this)
    }

    private data class ScreenDef(
        val id: String,
        val faTitle: String,
        val enTitle: String,
        val fa: String,
        val en: String,
        val uri: String,
        val packageName: String,
        val needsQuery: Boolean = false,
    )

    private val screens = listOf(
        ScreenDef("youtube.search", "جستجوی یوتیوب", "Search YouTube", "جستجو|سرچ ; یوتیوب|youtube", "search ; youtube", "https://www.youtube.com/results?search_query={query}", "com.google.android.youtube", true),
        ScreenDef("youtube.subscriptions", "اشتراک‌های یوتیوب", "YouTube subscriptions", "اشتراک‌ها|سابسکرایب ; یوتیوب|youtube", "subscriptions ; youtube", "https://www.youtube.com/feed/subscriptions", "com.google.android.youtube"),
        ScreenDef("youtube.trending", "یوتیوب ترند", "YouTube trending", "ترند|محبوب ; یوتیوب|youtube", "trending ; youtube", "https://www.youtube.com/feed/trending", "com.google.android.youtube"),
        ScreenDef("youtube.history", "تاریخچه یوتیوب", "YouTube history", "تاریخچه ; یوتیوب|youtube", "history ; youtube", "https://www.youtube.com/feed/history", "com.google.android.youtube"),
        ScreenDef("youtube.library", "کتابخانه یوتیوب", "YouTube library", "کتابخانه ; یوتیوب|youtube", "library ; youtube", "https://www.youtube.com/feed/library", "com.google.android.youtube"),
        ScreenDef("instagram.dm", "دایرکت اینستاگرام", "Instagram direct messages", "دایرکت|پیام‌ها ; اینستاگرام|instagram", "direct messages|dms ; instagram", "https://www.instagram.com/direct/inbox/", "com.instagram.android"),
        ScreenDef("instagram.reels", "ریلز اینستاگرام", "Instagram reels", "ریلز|ریل ; اینستاگرام|instagram", "reels ; instagram", "https://www.instagram.com/reels/", "com.instagram.android"),
        ScreenDef("instagram.explore", "اکسپلور اینستاگرام", "Instagram explore", "اکسپلور|کاوش ; اینستاگرام|instagram", "explore ; instagram", "https://www.instagram.com/explore/", "com.instagram.android"),
        ScreenDef("spotify.search", "جستجوی اسپاتیفای", "Search Spotify", "جستجو|سرچ ; اسپاتیفای|spotify", "search ; spotify", "spotify:search:{query}", "com.spotify.music", true),
        ScreenDef("spotify.liked", "آهنگ‌های موردعلاقه اسپاتیفای", "Spotify liked songs", "آهنگ‌های موردعلاقه|لایک‌شده ; اسپاتیفای|spotify", "liked songs ; spotify", "spotify:collection/tracks", "com.spotify.music"),
        ScreenDef("gmail.inbox", "اینباکس جیمیل", "Gmail inbox", "اینباکس|صندوق ورودی ; جیمیل|gmail", "inbox ; gmail", "https://mail.google.com/mail/u/0/#inbox", "com.google.android.gm"),
        ScreenDef("gmail.compose", "نوشتن ایمیل", "Compose email", "ایمیل جدید|نوشتن ایمیل|compose ; جیمیل|gmail", "compose email|new email ; gmail", "https://mail.google.com/mail/u/0/?view=cm", "com.google.android.gm"),
        ScreenDef("maps.search", "جستجوی نقشه", "Search Maps", "جستجو|نقشه ; مکان|جا|maps", "search ; maps|map", "https://www.google.com/maps/search/?api=1&query={query}", "com.google.android.apps.maps", true),
        ScreenDef("keep.new", "یادداشت جدید", "New note", "یادداشت جدید|نوشتن یادداشت|note ; بساز|new", "new note|create note ; keep", "https://keep.google.com", "com.google.android.keep"),
        ScreenDef("translate.open", "مترجم گوگل", "Google Translate", "ترجمه ; باز کن|open", "translate ; open", "https://translate.google.com/", "com.google.android.apps.translate"),
        ScreenDef("wikipedia.search", "جستجوی ویکی‌پدیا", "Search Wikipedia", "جستجو|سرچ ; ویکی‌پدیا|wikipedia", "search ; wikipedia", "https://fa.wikipedia.org/wiki/Special:Search?search={query}", "org.wikipedia", true),
        ScreenDef("github.trending", "ترند گیت‌هاب", "GitHub trending", "ترند ; گیت هاب|github", "trending ; github", "https://github.com/trending", "com.github.android"),
        ScreenDef("reddit.home", "صفحه اصلی ردیت", "Reddit home", "صفحه اصلی|خانه ; ردیت|reddit", "home ; reddit", "https://www.reddit.com", "com.reddit.frontpage"),
        ScreenDef("x.home", "صفحه اصلی توییتر", "X home", "صفحه اصلی|خانه|تایم‌لاین ; توییتر|twitter|x", "home|timeline ; twitter|x", "https://x.com/home", "com.twitter.android"),
        ScreenDef("telegram.saved", "پیام‌های ذخیره‌شده تلگرام", "Telegram saved messages", "پیام‌های ذخیره شده|سیو ; تلگرام|telegram", "saved messages ; telegram", "tg://saved", "org.telegram.messenger"),
        ScreenDef("playstore.myapps", "برنامه‌های من", "My apps on the Play Store", "برنامه‌های من|آپدیت‌ها ; پلی استور|play store", "my apps|updates ; play store", "https://play.google.com/store/apps", "com.android.vending"),
        ScreenDef("drive.home", "گوگل درایو", "Google Drive", "درایو ; باز کن|open", "drive ; open", "https://drive.google.com", "com.google.android.apps.docs"),
    )

    private fun addScreens(out: MutableList<CommandSpec>) {
        screens.forEach { s ->
            // Examples are built from the trigger itself so the command is
            // guaranteed to be reachable from the phrase the UI suggests.
            val faBase = s.fa.split(';').map { it.split('|').first().trim() }.joinToString(" ")
            val enBase = s.en.split(';').map { it.split('|').first().trim() }.joinToString(" ")
            val faExample = if (s.needsQuery) "$faBase ماینکرفت" else faBase
            val enExample = enBase.replaceFirstChar { it.uppercase() } +
                if (s.needsQuery) " Minecraft" else ""
            out.add(
                spec("screen.${s.id}", CommandCategory.APPS, ActionKind.OPEN_APP_SCREEN, s.faTitle, s.enTitle) {
                    fa(s.fa)
                    en(s.en)
                    // "سایت X" belongs to the browser commands.
                    forbidFa("سایت", "وبسایت", "وب")
                    forbidEn("website", "site")
                    example(loc(faExample, enExample))
                    intentAction = "android.intent.action.VIEW"
                    intentUri = s.uri
                    intentPackage = s.packageName
                    if (s.needsQuery) requireParam(ParamType.QUERY)
                },
            )
        }
    }
}
