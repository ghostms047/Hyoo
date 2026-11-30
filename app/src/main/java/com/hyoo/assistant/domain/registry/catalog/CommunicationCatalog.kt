package com.hyoo.assistant.domain.registry.catalog

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.SafetyLevel
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.spec

/** Calls, contacts, SMS and messaging deep links. */
object CommunicationCatalog {

    fun commands(): List<CommandSpec> = listOf(
        spec("comm.call.contact", CommandCategory.COMMUNICATION, ActionKind.CALL_CONTACT, "تماس با مخاطب", "Call a contact") {
            fa("زنگ بزن|زنگ|تماس بگیر|تماس|کال کن|کال")
            en("call|phone|dial|ring")
            forbidFa("ویدیو", "تصویری", "پیام", "پیامک")
            forbidEn("video", "message", "text")
            example(loc("به علی زنگ بزن", "Call Ali"))
            requireParam(ParamType.CONTACT)
            needs(Capability.CALL)
        },
        spec("comm.call.number", CommandCategory.COMMUNICATION, ActionKind.CALL_CONTACT, "تماس با شماره", "Dial a number") {
            fa("شماره|number ; زنگ بزن|تماس بگیر|کال کن|بگیر")
            en("call|dial|phone ; number|digits")
            example(loc("به شماره ۰۹۱۲۳۴۵۶۷۸۹ زنگ بزن", "Call 09123456789"))
            requireParam(ParamType.CONTACT)
            needs(Capability.CALL)
        },
        spec("comm.dialer.open", CommandCategory.COMMUNICATION, ActionKind.OPEN_DIALER, "باز کردن صفحه شماره‌گیری", "Open the dialer") {
            fa("صفحه شماره‌گیری|شماره‌گیر|دایلر|کیبورد شماره ; باز کن|open")
            en("dialer|keypad|phone app ; open")
            example(loc("صفحه شماره‌گیری رو باز کن", "Open the dialer"))
        },
        spec("comm.calllog.open", CommandCategory.COMMUNICATION, ActionKind.OPEN_CALL_LOG, "تاریخچه تماس‌ها", "Call log") {
            fa("تاریخچه تماس|تماس‌های اخیر|تماس های اخیر|call log ; باز کن|نشون بده|open")
            en("call log|recent calls ; open|show")
            example(loc("تاریخچه تماس‌ها رو باز کن", "Open the call log"))
        },
        spec("comm.contacts.open", CommandCategory.COMMUNICATION, ActionKind.OPEN_CONTACTS, "باز کردن مخاطبین", "Open contacts") {
            fa("مخاطبین|دفترچه تلفن|کانتکت|contacts ; باز کن|open")
            en("contacts|phonebook|address book ; open")
            example(loc("مخاطبین رو باز کن", "Open contacts"))
        },
        spec("comm.contacts.search", CommandCategory.COMMUNICATION, ActionKind.SEARCH_CONTACT, "جستجوی مخاطب", "Search contacts") {
            fa("مخاطب|مخاطبین|contact ; جستجو|پیدا کن|search|find")
            en("contact|contacts ; search|find|look up")
            example(loc("مخاطب علی رو پیدا کن", "Find the contact Ali"))
            requireParam(ParamType.QUERY)
            needs(Capability.CONTACTS)
        },
        spec("comm.contacts.create", CommandCategory.COMMUNICATION, ActionKind.CREATE_CONTACT, "ساخت مخاطب جدید", "Create a contact") {
            fa("مخاطب جدید|مخاطب بساز|contact ; ذخیره|بساز|جدید|add|new")
            en("new contact|add contact|create contact ; save|add|new")
            example(loc("یه مخاطب جدید به اسم رضا بساز", "Create a new contact named Reza"))
            requireParam(ParamType.QUERY)
        },
        spec("comm.sms.send", CommandCategory.COMMUNICATION, ActionKind.SEND_SMS, "ارسال پیامک", "Send an SMS") {
            fa("پیامک|اس ام اس|اس‌ام‌اس|sms ; بفرست|ارسال کن|send")
            en("text|sms|message ; send|send to")
            example(loc("به علی پیامک بفرست که دیر می‌رسم", "Send Ali a text saying I am late"))
            requireParam(ParamType.CONTACT, ParamType.MESSAGE_TEXT)
            safety = SafetyLevel.CONFIRM
            needs(Capability.SMS)
        },
        spec("comm.sms.draft", CommandCategory.COMMUNICATION, ActionKind.DRAFT_SMS, "نوشتن پیامک", "Draft an SMS") {
            fa("پیامک|پیام ; بنویس|draft|بساز|بدون ارسال")
            en("draft ; text|sms|message")
            example(loc("یه پیامک برای علی بنویس که دیر می‌رسم", "Draft a text to Ali saying I am late"))
            requireParam(ParamType.CONTACT, ParamType.MESSAGE_TEXT)
        },
        spec("comm.sms.inbox", CommandCategory.COMMUNICATION, ActionKind.OPEN_SMS_INBOX, "صندوق پیام‌ها", "Open messages") {
            fa("پیام‌ها|پیامک‌ها|صندوق پیام|inbox|messages ; باز کن|open|show")
            en("messages|sms inbox|inbox|text messages ; open|show")
            example(loc("پیام‌ها رو باز کن", "Open my messages"))
        },
        spec("comm.sms.thread", CommandCategory.COMMUNICATION, ActionKind.OPEN_SMS_THREAD, "گفتگوی پیامکی", "Open a conversation") {
            fa("پیام‌های|گفتگو|چت ; با")
            en("conversation|messages|chat ; with")
            example(loc("پیام‌های علی رو باز کن", "Open my messages with Ali"))
            requireParam(ParamType.CONTACT)
        },
        spec("comm.whatsapp.chat", CommandCategory.COMMUNICATION, ActionKind.OPEN_APP_SCREEN, "چت واتساپ با مخاطب", "WhatsApp chat") {
            fa("واتساپ|whatsapp ; پیام|چت|گفتگو")
            en("whatsapp ; message|chat")
            example(loc("توی واتساپ به علی پیام بده", "Message Ali on WhatsApp"))
            requireParam(ParamType.CONTACT)
            intentAction = "android.intent.action.VIEW"
            intentUri = "https://wa.me/{phone}"
            intentPackage = "com.whatsapp"
        },
    )
}
