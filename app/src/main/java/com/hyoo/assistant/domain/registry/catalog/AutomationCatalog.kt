package com.hyoo.assistant.domain.registry.catalog

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.SafetyLevel
import com.hyoo.assistant.domain.model.UiOperation
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.spec

/**
 * Semantic interface automation, messaging through installed apps, VPN
 * management and Quick Settings awareness.
 *
 * These commands exist because Android exposes an accessibility tree, not an
 * automation API: Hyoo finds elements by their accessible name and acts on them
 * only while the user has enabled the accessibility service.
 */
object AutomationCatalog {

    fun commands(): List<CommandSpec> = buildList {

        // ------------------------------------------------------------ UI element

        add(
            spec(
                "ui.element.click",
                CommandCategory.ACCESSIBILITY,
                ActionKind.UI_ELEMENT,
                "لمس یک عنصر صفحه",
                "Tap an element on screen",
            ) {
                fa("گزینه|دکمه|عنصر|آیتم|تب|option|button|item|element|tab ; بزن|کلیک کن|لمس کن|انتخاب کن")
                fa("قسمت|بخش ; انتخاب کن|بزن|لمس کن")
                fa("روی ; بزن|کلیک کن|لمس کن")
                fa("گزینه‌ای که نوشته ; بزن")
                en("tap|click|press ; the|on|element|button|option|item")
                en("select|choose ; the|option|item|button")
                forbidFa("زنگ", "تماس", "پیامک", "اس ام اس", "شماره", "آهنگ", "پخش")
                forbidEn("call", "sms", "text message", "song", "play")
                example(loc("اون گزینه‌ای که نوشته Settings رو بزن", "Tap the option that says Settings"))
                example(loc("قسمت Germany رو انتخاب کن", "Select the Germany option"))
                requireParam(ParamType.QUERY)
                uiOp = UiOperation.CLICK
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec(
                "ui.element.find",
                CommandCategory.ACCESSIBILITY,
                ActionKind.UI_ELEMENT,
                "پیدا کردن یک عنصر در صفحه",
                "Find an element on screen",
            ) {
                fa("دنبال ; بگرد ; صفحه|داخل|توی|این")
                fa("قسمت|بخش|گزینه ; کجاست|پیدا کن|هست")
                fa("داخل این صفحه ; دنبال|بگرد")
                // Searching the calendar or the web is not a screen search.
                forbidFa("تقویم", "اینترنت", "گوگل")
                forbidEn("calendar", "internet", "google", "web")
                en("look for|find ; on this screen|in this page|screen")
                example(loc("داخل این صفحه دنبال Search بگرد", "Look for Search on this screen"))
                requireParam(ParamType.QUERY)
                uiOp = UiOperation.FIND
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec(
                "ui.element.type",
                CommandCategory.ACCESSIBILITY,
                ActionKind.UI_ELEMENT,
                "نوشتن در کادر متن",
                "Type into a text field",
            ) {
                fa("کادر|فیلد|ورودی|متن|باکس|box|field ; پر کن|بنویس|تایپ کن|وارد کن")
                fa("اون کادر ; پر کن")
                en("type|enter|fill|write ; box|field|into")
                example(loc("اون کادر پایین صفحه رو پر کن", "Fill the bottom box on the screen"))
                requireParam(ParamType.MESSAGE_TEXT)
                uiOp = UiOperation.TYPE
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec(
                "ui.scroll.down",
                CommandCategory.ACCESSIBILITY,
                ActionKind.UI_ELEMENT,
                "اسکرول به پایین",
                "Scroll down",
            ) {
                fa("اسکرول کن|اسکرول بزن|برو پایین|صفحه رو بکش پایین|scroll down")
                en("scroll down|page down|scroll")
                example(loc("اسکرول کن پایین", "Scroll down"))
                uiOp = UiOperation.SCROLL_FORWARD
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec(
                "ui.scroll.up",
                CommandCategory.ACCESSIBILITY,
                ActionKind.UI_ELEMENT,
                "اسکرول به بالا",
                "Scroll up",
            ) {
                fa("اسکرول بالا|برو بالا|صفحه رو بکش بالا|scroll up")
                en("scroll up|page up")
                example(loc("برو بالا", "Scroll up"))
                uiOp = UiOperation.SCROLL_BACKWARD
                needs(Capability.ACCESSIBILITY)
            },
        )

        // --------------------------------------------------------- app messaging

        add(
            spec(
                "comm.message.viaapp",
                CommandCategory.COMMUNICATION,
                ActionKind.MESSAGE_VIA_APP,
                "پیام در برنامه پیام‌رسان",
                "Message through an app",
            ) {
                fa("پیام بده|پیام بدید|پیام بفرست|بفرست|send ; توی|تو|در|داخل|توسط|با|on|in|via")
                fa("توی ; پیام بده")
                fa("پیام بده|پیام بفرست ; برنامه|اپ|به")
                en("send a message|message|text ; on|in|via|through")
                forbidFa("پیامک", "اس ام اس", "اس‌ام‌اس")
                forbidEn("sms", "text message")
                example(loc("به علی توی ایتا پیام بده", "Message Ali on Eitaa"))
                requireParam(ParamType.CONTACT, ParamType.MESSAGE_TEXT)
                safety = SafetyLevel.CONFIRM
                needs(Capability.ACCESSIBILITY)
            },
        )

        // -------------------------------------------------------------- app search

        add(
            spec(
                "app.open.any",
                CommandCategory.APPS,
                ActionKind.OPEN_APP,
                "باز کردن برنامه با نام",
                "Open an app by name",
            ) {
                fa("برنامه|اپلیکیشن|اپ|app ; باز کن|اجرا کن|باز|راه بنداز|open")
                fa("دنبال ; برنامه|اپ|app ; بگرد|پیدا کن")
                fa("برنامه‌ای که ; استفاده می‌کنم|استفاده میکنم ; باز کن")
                en("open ; app|application")
                en("find ; app|application")
                // "Recent apps" is the system switcher, not an app.
                forbidFa("اخیر", "تسک")
                forbidEn("recent", "recents", "task switcher")
                example(loc("برنامه تلگرام رو باز کن", "Open the Telegram app"))
                example(loc("آرمان وی‌پی‌ان رو باز کن", "Open Arman VPN"))
                example(loc("برنامه VPN رو پیدا کن", "Find the VPN app"))
                requireParam(ParamType.APP)
            },
        )
        add(
            spec(
                "app.search.any",
                CommandCategory.APPS,
                ActionKind.APP_SEARCH,
                "جستجوی برنامه نصب‌شده",
                "Search installed apps",
            ) {
                fa("چه برنامه‌هایی|کدام برنامه‌ها|برنامه‌های نصب‌شده|برنامه نصب شده ; بگرد|نشون بده|هست|دارم|نصب")
                fa("برنامه|اپ ; پیدا کن|جستجو کن")
                en("installed apps|which apps ; find|list|search|installed")
                example(loc("چه برنامه‌هایی برای VPN نصب دارم؟", "Which VPN apps are installed?"))
                requireParam(ParamType.APP)
            },
        )

        // -------------------------------------------------------------------- VPN

        add(
            spec(
                "vpn.status",
                CommandCategory.SYSTEM,
                ActionKind.VPN_STATUS,
                "وضعیت VPN",
                "VPN status",
            ) {
                fa("وضعیت VPN|VPN فعاله|VPN وصله|اتصال VPN|وی پی ان")
                en("vpn status|is vpn on|is vpn connected|vpn connection")
                example(loc("وضعیت VPN چطوره؟", "What's the VPN status?"))
            },
        )
        add(
            spec(
                "vpn.preferred.set",
                CommandCategory.SYSTEM,
                ActionKind.VPN_SET_PREFERRED,
                "تنظیم VPN پیش‌فرض",
                "Set the preferred VPN",
            ) {
                fa("VPN پیش‌فرض|VPN پیش فرض|وی پی ان پیش‌فرض ; بذار|تنظیم کن|کن|انتخاب کن|عوض کن")
                en("default vpn|preferred vpn ; set|choose|make|change")
                example(loc("VPN پیش‌فرضم رو روی Arman VPN بذار", "Set my default VPN to Arman VPN"))
                requireParam(ParamType.APP)
            },
        )
        add(
            spec(
                "vpn.preferred.show",
                CommandCategory.SYSTEM,
                ActionKind.VPN_STATUS,
                "نمایش VPN پیش‌فرض",
                "Show the preferred VPN",
            ) {
                fa("VPN پیش‌فرضم چیه|VPN پیش‌فرض چیه|وی پی ان پیش‌فرضم")
                en("what is my default vpn|what's my default vpn|which vpn do i use")
                example(loc("VPN پیش‌فرضم چیه؟", "What's my default VPN?"))
            },
        )
        add(
            spec(
                "vpn.open",
                CommandCategory.SYSTEM,
                ActionKind.VPN_OPEN,
                "باز کردن برنامه VPN",
                "Open the VPN app",
            ) {
                fa("VPN ; باز کن|باز|روشن کن|وصل کن|اتصال بده")
                fa("VPN پیش‌فرض ; باز کن|وصل کن")
                en("vpn ; open|connect|turn on|start")
                example(loc("VPN رو روشن کن", "Turn on the VPN"))
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec(
                "vpn.settings",
                CommandCategory.SETTINGS,
                ActionKind.OPEN_SETTINGS_PAGE,
                "تنظیمات VPN اندروید",
                "Android VPN settings",
            ) {
                fa("تنظیمات VPN|تنظیمات وی پی ان|VPN ; تنظیمات|settings")
                en("vpn settings|always-on vpn")
                example(loc("تنظیمات VPN رو باز کن", "Open VPN settings"))
                page = com.hyoo.assistant.domain.model.SettingsPage.VPN
            },
        )

        // --------------------------------------------------------- quick settings

        add(
            spec(
                "system.tile.toggle",
                CommandCategory.SYSTEM,
                ActionKind.QS_TILE,
                "لمس کاشی تنظیمات سریع",
                "Tap a Quick Settings tile",
            ) {
                fa("کاشی|tile ; تنظیمات سریع|quick settings")
                fa("از تنظیمات سریع ; روشن کن|خاموش کن|بزن|لمس کن")
                en("quick settings ; tile|toggle|tap")
                example(loc("VPN رو از تنظیمات سریع روشن کن", "Toggle the VPN from Quick Settings"))
                requireParam(ParamType.QUERY)
                needs(Capability.ACCESSIBILITY)
            },
        )

        // ------------------------------------------------- broader natural search

        add(
            spec(
                "web.search.about",
                CommandCategory.WEB,
                ActionKind.WEB_SEARCH,
                "جستجو درباره یک موضوع",
                "Search about something",
            ) {
                fa("درباره|راجع به ; سرچ کن|جستجو کن|جست‌وجو کن")
                fa("در مورد ; جستجو|سرچ")
                fa("دنبال ; بگرد|بگردم")
                // The calendar has its own local search.
                forbidFa("تقویم", "calendar")
                fa("یه سرچ ; بزن|کن")
                fa("تو اینترنت|توی اینترنت|آنلاین ; پیدا کن")
                fa("ببین ; چی پیدا میشه")
                en("search ; about|for")
                en("look up|look for")
                en("find ; online|on the internet")
                example(loc("درباره Minecraft سرچ کن", "Search about Minecraft"))
                example(loc("دنبال قیمت گوشی بگرد", "Look up phone prices"))
                requireParam(ParamType.QUERY)
                searchProvider = com.hyoo.assistant.domain.model.SearchProvider.WEB
            },
        )

        // ------------------------------------------------------ contact shortcuts

        add(
            spec(
                "comm.contacts.find",
                CommandCategory.COMMUNICATION,
                ActionKind.SEARCH_CONTACT,
                "پیدا کردن مخاطب با نام",
                "Find a contact by name",
            ) {
                fa("پیدا کن|شمارش")
                fa("شماره ; بده|پیدا کن")
                fa("مخاطب|contact ; پیدا کن|بگرد|search")
                en("find|look up|search ; contact|person|number")
                example(loc("علی رو پیدا کن", "Find contact Ali"))
                example(loc("شماره علی احمدی رو بده", "Give me Ali Ahmadi's number"))
                requireParam(ParamType.QUERY)
                needs(Capability.CONTACTS)
            },
        )
    }
}
