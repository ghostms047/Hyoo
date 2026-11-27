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

    fun extract(
        utterance: String,
        spec: CommandSpec,
        matchedTokens: Set<String>,
        lang: Lang,
        now: LocalDateTime = LocalDateTime.now(),
    ): Entities {
        val norm = PersianNormalizer.normalize(utterance)
        val tokens = norm.split(' ').filter { it.isNotBlank() }

        val percent = PersianNormalizer.parsePercent(utterance)
        val duration = PersianNormalizer.parseDurationMs(utterance)
        val needsTime = ParamType.TIME in spec.requiredParams ||
            spec.action in setOf(ActionKind.SET_ALARM, ActionKind.CALENDAR_CREATE)
        val time = if (needsTime) DateTimeParser.parse(utterance, now) else null

        val contact = if (ParamType.CONTACT in spec.requiredParams) extractContact(norm, tokens, spec) else null
        val message = if (ParamType.MESSAGE_TEXT in spec.requiredParams) extractMessage(utterance, norm, contact) else null

        val residual = PersianNormalizer.residualTokens(tokens, matchedTokens)
        val query = buildQuery(residual, spec, now)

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
            messageText = message,
            url = url,
            raw = norm,
        )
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
