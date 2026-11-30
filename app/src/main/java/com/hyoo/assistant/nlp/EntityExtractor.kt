package com.hyoo.assistant.nlp

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Entities
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.ParamType
import java.time.LocalDateTime

/**
 * Fills [Entities] for a matched command. Rule based on purpose: literal rules
 * are predictable, testable and work offline, which is what an assistant needs
 * for device actions.
 */
class EntityExtractor {

    private val contactNoise = setOf(
        "به", "با", "از", "برای", "زنگ", "بزن", "تماس", "بگیر", "کال", "پیامک", "پیام",
        "بفرست", "ارسال", "کن", "کنم", "رو", "را", "یه", "یک", "sms", "text", "message",
        "send", "call", "phone", "dial", "ring", "to", "for", "a", "an", "the", "my",
        "video", "تصویری", "ویدیو", "چت", "گفتگو", "chat", "whatsapp", "واتساپ",
        "اس", "ام", "اس‌ام‌اس",
    )

    private val timeNoise = setOf(
        "ساعت", "at", "برای", "برام", "بذار", "بگذار", "تنظیم", "کن", "یه", "یک",
        "فردا", "امروز", "پس", "صبح", "ظهر", "عصر", "شب", "بعدازظهر", "بامداد",
        "tomorrow", "today", "morning", "evening", "noon", "am", "pm", "و",
    )

    private val appNoise = setOf(
        "برنامه", "اپلیکیشن", "اپ", "app", "application", "رو", "را", "باز", "کن", "بازکن",
        "اجرا", "open", "launch", "start", "the", "my", "please", "که", "برای", "استفاده",
        "میکنم", "می‌کنم", "کنم", "روی", "گوشی", "نصب", "شده", "دنبال", "بگرد", "پیدا", "از",
    )

    private val uiNoise = setOf(
        "گزینه", "گزینه‌ای", "گزینه ای", "دکمه", "دکمه‌ای", "کادر", "قسمت", "بخش", "آیتم", "مورد",
        "روی", "رو", "را", "بزن", "بزنی", "لمس", "کن", "کلیک", "انتخاب", "کنی", "اون", "آن", "این",
        "که", "نوشته", "نوشته‌شده", "بنام", "به", "اسم", "با", "عنوان", "دنبال", "داخل", "صفحه",
        "بالا", "پایین", "همین", "همون", "اینجا", "اونجا", "field", "button", "tap", "click", "the",
        "one", "that", "says", "labeled", "labelled", "called", "press", "select", "choose", "look",
        "for", "inside", "this", "page", "bottom", "top", "fill", "type", "enter", "into", "box",
    )

    fun extract(
        utterance: String,
        spec: CommandSpec,
        matchedTokens: Set<String>,
        lang: Lang,
        now: LocalDateTime = LocalDateTime.now(),
    ): Entities {
        val norm = PersianNormalizer.normalize(utterance)
        val tokens = norm.split(' ').filter { it.isNotBlank() }

        // "به علی توی ایتا پیام بده: سلام" needs three entities at once.
        if (spec.action == ActionKind.MESSAGE_VIA_APP) {
            val (contact, appName, body) = parseMessaging(utterance)
            return Entities(
                contact = contact,
                query = appName,
                appQuery = appName,
                messageText = body,
                raw = norm,
            )
        }

        val percent = PersianNormalizer.parsePercent(utterance)
        val duration = PersianNormalizer.parseDurationMs(utterance)
        val needsTime = ParamType.TIME in spec.requiredParams ||
            spec.action in setOf(ActionKind.SET_ALARM, ActionKind.CALENDAR_CREATE)
        val time = if (needsTime) DateTimeParser.parse(utterance, now) else null

        val contact = if (ParamType.CONTACT in spec.requiredParams) extractContact(norm, tokens, spec) else null
        val message = if (ParamType.MESSAGE_TEXT in spec.requiredParams) extractMessage(utterance, norm, contact) else null

        val residual = PersianNormalizer.residualTokens(tokens, matchedTokens)
        val uiTarget = if (spec.action == ActionKind.UI_ELEMENT || ParamType.APP in spec.requiredParams) {
            extractUiTarget(utterance, tokens, matchedTokens)
        } else {
            null
        }
        val query = uiTarget ?: buildQuery(residual, spec, now)
        val routineName = if (ParamType.ROUTINE_NAME in spec.requiredParams) query else null
        val appQuery = if (
            spec.action == ActionKind.OPEN_APP || ParamType.APP in spec.requiredParams
        ) {
            query
        } else {
            null
        }

        val url = Regex("(https?://\\S+|[\\w-]+\\.(?:com|ir|org|net|io|me)(?:/\\S*)?)").find(norm)
            ?.value
            ?.let { if (it.startsWith("http")) it else "https://$it" }

        val number = if (ParamType.NUMBER in spec.requiredParams) {
            PersianNormalizer.parseNumber(utterance)
        } else {
            null
        }

        return Entities(
            percent = percent,
            number = number?.toDouble(),
            durationMs = duration,
            timeMillis = time?.toDateTime(now)
                ?.atZone(java.time.ZoneId.systemDefault())
                ?.toInstant()
                ?.toEpochMilli(),
            contact = contact,
            query = query,
            routineName = routineName,
            messageText = message,
            url = url,
            appQuery = appQuery,
            raw = norm,
        )
    }

    /**
     * "به علی توی ایتا پیام بده: سلام، خوبی؟"
     * Returns (contact, app, message). Any part that cannot be read stays null
     * and the executor asks the user for exactly that part.
     */
    private fun parseMessaging(utterance: String): Triple<String?, String?, String?> {
        val norm = PersianNormalizer.normalize(utterance)
        val quoted = Regex("[\"«“]([^\"»”]{1,})[\"»”]").find(utterance)?.groupValues?.get(1)
        val colonIndex = utterance.indexOfFirst { it == ':' || it == '：' }
        val body = when {
            colonIndex >= 0 -> utterance.substring(colonIndex + 1).trim()
            quoted != null -> quoted
            else -> Regex("(?:بگو|بنویس|saying|say|tell .*? that)\\s+(.{2,})$")
                .find(utterance)?.groupValues?.get(1)?.trim()
        }
        var head = if (colonIndex >= 0) utterance.substring(0, colonIndex) else utterance
        if (body != null && body != quoted && quoted == null) head = head.removeSuffix(body)
        head = head
            .replace(Regex("^(به|برای|to|for)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(
                Regex(
                    "\\b(پیام بده|پیام بفرست|پیام بدید|پیام|بفرست|send a message|send message|message|بگو|بنویس)\\b",
                    RegexOption.IGNORE_CASE,
                ),
                " ",
            )
            .trim()
            .trim('،', ',', '؛', ';', ' ')
        val marker = Regex("\\b(توی|تو|در|داخل|روی|on|in|via|through|inside)\\b", RegexOption.IGNORE_CASE)
            .find(head)
        val contact: String?
        val app: String?
        if (marker != null) {
            contact = head.substring(0, marker.range.first).trim().ifBlank { null }
            app = head.substring(marker.range.last + 1).trim().ifBlank { null }
        } else {
            contact = head.ifBlank { null }
            app = null
        }
        return Triple(contact, app, body?.ifBlank { null } ?: norm.ifBlank { null })
    }

    /**
     * Visible text the user means: quoted text wins, then "نوشته X", then the
     * residual words with UI scaffolding removed.
     */
    private fun extractUiTarget(
        utterance: String,
        tokens: List<String>,
        matchedTokens: Set<String>,
    ): String? {
        Regex("[\"«“]([^\"»”]{1,})[\"»”]").find(utterance)?.groupValues?.get(1)?.let {
            return it.trim().ifBlank { null }
        }
        Regex("(?:نوشته|بنام|به اسم|با عنوان|labelled|called|says|labeled)\\s+(.+?)(?:\\s+(?:رو|را|بزن|انتخاب|لمس|tap|click|select))?$", RegexOption.IGNORE_CASE)
            .find(utterance)?.groupValues?.get(1)?.let { return it.trim().trim('،', ',', '.', '"').ifBlank { null } }
        val residual = PersianNormalizer.residualTokens(tokens, matchedTokens)
            .filter { it !in uiNoise && PersianNormalizer.numberValue(it) == null }
        return residual.joinToString(" ").trim().ifBlank { null }
    }

    private fun extractContact(norm: String, tokens: List<String>, spec: CommandSpec): String? {
        val digits = Regex("\\d{3,15}").find(norm)?.value
        if (digits != null) return digits

        val cleaned = tokens.filter { token ->
            token !in contactNoise && PersianNormalizer.numberValue(token) == null
        }
        // Prefer what follows "به"/"با"/"to"/"for": "به علی زنگ بزن".
        val prepositionIndex = tokens.indexOfFirst {
            it == "به" || it == "با" || it == "to" || it == "for" || it == "با"
        }
        if (prepositionIndex >= 0) {
            val after = tokens.drop(prepositionIndex + 1).filter { it !in contactNoise }
            if (after.isNotEmpty()) return after.joinToString(" ")
        }
        return cleaned.take(4).joinToString(" ").ifBlank { null }
    }

    private fun extractMessage(utterance: String, norm: String, contact: String?): String? {
        Regex("[\"«“]([^\"»”]{2,})[\"»”]").find(utterance)?.groupValues?.get(1)?.let { return it.trim() }
        Regex("(?:که|بگو|بنویس|متن|saying|that)\\s+(.{2,})$").find(norm)?.groupValues?.get(1)?.let { return it.trim() }
        val withoutContact = contact?.let { norm.replace(it, " ") } ?: norm
        val residual = withoutContact.split(' ')
            .filter { it.isNotBlank() && it !in contactNoise && it != "که" && it != "کن" }
        return residual.joinToString(" ").ifBlank { null }
    }

    private fun buildQuery(residual: List<String>, spec: CommandSpec, now: LocalDateTime): String? {
        if (residual.isEmpty()) return null
        val filtered = residual.filter { token ->
            token !in timeNoise && PersianNormalizer.numberValue(token) == null &&
                !Regex("\\d{1,2}:\\d{1,2}").matches(token)
        }
        val query = filtered.joinToString(" ").trim()
        return query.ifBlank { null }
    }
}
