package com.hyoo.assistant.nlp

import java.time.DayOfWeek
import java.time.LocalDateTime

/** A wall-clock time the user asked for, plus the day offset from today. */
data class ParsedTime(val hour: Int, val minute: Int, val dayOffset: Int = 0) {
    fun toDateTime(now: LocalDateTime): LocalDateTime {
        val base = now.toLocalDate().plusDays(dayOffset.toLong())
        var candidate = base.atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        if (dayOffset == 0 && candidate.isBefore(now)) {
            // "at 7" said at 9pm almost always means tomorrow morning.
            candidate = candidate.plusDays(1)
        }
        return candidate
    }
}

/**
 * Persian and English time expressions: `ساعت هفت و نیم فردا`, `۷:۳۰`,
 * `at 7 pm`, `پس فردا`, weekdays, and relative durations.
 */
object DateTimeParser {

    private val weekdayFa = mapOf(
        "شنبه" to DayOfWeek.SATURDAY,
        "یکشنبه" to DayOfWeek.SUNDAY,
        "یک‌شنبه" to DayOfWeek.SUNDAY,
        "دوشنبه" to DayOfWeek.MONDAY,
        "سه‌شنبه" to DayOfWeek.TUESDAY,
        "سه شنبه" to DayOfWeek.TUESDAY,
        "چهارشنبه" to DayOfWeek.WEDNESDAY,
        "پنجشنبه" to DayOfWeek.THURSDAY,
        "پنج‌شنبه" to DayOfWeek.THURSDAY,
        "جمعه" to DayOfWeek.FRIDAY,
    )

    private val weekdayEn = mapOf(
        "saturday" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY,
        "monday" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY,
    )

    fun parse(raw: String, now: LocalDateTime = LocalDateTime.now()): ParsedTime? {
        val norm = PersianNormalizer.normalize(raw)
        if (norm.isBlank()) return null
        val tokens = norm.split(' ')

        val dayOffset = dayOffset(norm, tokens, now)
        val evening = tokens.any { it == "شب" || it == "عصر" || it == "بعدازظهر" || it == "pm" || it == "evening" || it == "tonight" }
        val morning = tokens.any { it == "صبح" || it == "بامداد" || it == "am" || it == "morning" }
        val noon = tokens.any { it == "ظهر" || it == "noon" }

        val explicit = Regex("(\\d{1,2})\\s*:\\s*(\\d{1,2})").find(norm)
        var hour: Int
        var minute = 0
        if (explicit != null) {
            hour = explicit.groupValues[1].toIntOrNull() ?: return null
            minute = explicit.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
        } else {
            val hourIndex = findHourIndex(tokens) ?: return null
            hour = hourOf(tokens[hourIndex]) ?: return null
            minute = minuteAfter(tokens, hourIndex)
        }

        if (morning && hour == 12) hour = 0
        if ((evening || noon) && hour in 1..11) hour += 12
        if (hour !in 0..23) return null
        return ParsedTime(hour, minute, dayOffset)
    }

    private fun findHourIndex(tokens: List<String>): Int? {
        // Prefer the number right after "ساعت" / "at".
        for (i in tokens.indices) {
            if ((tokens[i] == "ساعت" || tokens[i] == "at") && i + 1 < tokens.size) {
                if (hourOf(tokens[i + 1]) != null) return i + 1
            }
        }
        for (i in tokens.indices) {
            if (hourOf(tokens[i]) != null) return i
        }
        return null
    }

    private fun hourOf(token: String): Int? {
        token.toIntOrNull()?.let { if (it in 0..24) return it }
        val value = PersianNormalizer.numberValue(token) ?: return null
        val int = value.toInt()
        return if (int in 0..24) int else null
    }

    private fun minuteAfter(tokens: List<String>, hourIndex: Int): Int {
        var minutes = 0
        var i = hourIndex + 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "و", "and" -> Unit
                "نیم", "half" -> minutes += 30
                "ربع", "quarter" -> minutes += 15
                else -> {
                    val value = tokens[i].toIntOrNull() ?: PersianNormalizer.numberValue(tokens[i])?.toInt()
                    if (value != null && value in 0..59 && tokens.getOrNull(i - 1) != "ساعت") {
                        minutes += value
                    }
                    if (value != null && value in 0..59) Unit
                }
            }
            if (tokens[i] == "فردا" || tokens[i] == "پس" || tokens[i] == "tomorrow") break
            i++
            if (minutes > 59) break
        }
        return minutes.coerceIn(0, 59)
    }

    private fun dayOffset(norm: String, tokens: List<String>, now: LocalDateTime): Int {
        if (norm.contains("پس فردا") || norm.contains("پس‌فردا") || norm.contains("day after tomorrow")) return 2
        if (norm.contains("فردا") || norm.contains("tomorrow")) return 1
        for ((word, day) in weekdayFa) {
            if (normalizedContains(norm, word)) return daysUntil(now.dayOfWeek, day)
        }
        for ((word, day) in weekdayEn) {
            if (normalizedContains(norm, word)) return daysUntil(now.dayOfWeek, day)
        }
        return 0
    }

    private fun normalizedContains(norm: String, word: String): Boolean =
        PersianNormalizer.containsSequence(
            norm.split(' '),
            PersianNormalizer.normalize(word).split(' '),
        )

    private fun daysUntil(today: DayOfWeek, target: DayOfWeek): Int {
        val diff = target.value - today.value
        return if (diff <= 0) diff + 7 else diff
    }
}
