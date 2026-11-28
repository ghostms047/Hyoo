package com.hyoo.assistant.automation

import com.hyoo.assistant.nlp.PersianNormalizer

/** Live device facts routines can branch on. */
data class DeviceFacts(
    val batteryPercent: Int? = null,
    val charging: Boolean? = null,
    val wifi: Boolean? = null,
    val bluetooth: Boolean? = null,
    val vpn: Boolean? = null,
    val network: Boolean? = null,
    val currentPackage: String? = null,
    val currentAppLabel: String? = null,
    val accessibility: Boolean = false,
    val lastStepSucceeded: Boolean? = null,
)

/**
 * Small, explicit condition language shared by the routine builder and the
 * engine. Machine-readable expressions such as `battery < 20`, `wifi == off`,
 * `app == ir.arman`, `exists "Germany"` and `last == success` are understood,
 * as are the same ideas typed in Persian.
 */
object ConditionEvaluator {

    private val persianToCanonical = mapOf(
        "باتری" to "battery",
        "شارژ" to "charging",
        "شارژر" to "charging",
        "وای" to "wifi",
        "وایفای" to "wifi",
        "وای‌فای" to "wifi",
        "بلوتوث" to "bluetooth",
        "وی" to "vpn",
        "پی" to "vpn",
        "ان" to "vpn",
        "شبکه" to "network",
        "اینترنت" to "network",
        "برنامه" to "app",
        "اپ" to "app",
        "مرحله" to "last",
        "قبلی" to "last",
        "روشن" to "on",
        "فعال" to "on",
        "وصل" to "on",
        "متصل" to "on",
        "خاموش" to "off",
        "غیرفعال" to "off",
        "قطع" to "off",
        "موفق" to "success",
        "درست" to "success",
        "ناموفق" to "failure",
        "شکست" to "failure",
        "بود" to "",
        "باشد" to "",
        "است" to "",
        "اگر" to "",
        "که" to "",
        "زیر" to "<",
        "کمتر" to "<",
        "بالای" to ">",
        "بیشتر" to ">",
        "برابر" to "==",
        "هست" to "exists",
        "موجود" to "exists",
        "نیست" to "notexists",
        "وجود" to "",
        "ندارد" to "notexists",
        "دارد" to "exists",
    )

    fun evaluate(expression: String, facts: DeviceFacts, snapshot: () -> ScreenSnapshot): Boolean? {
        val raw = expression.trim()
        if (raw.isBlank()) return null
        val normalized = canonicalize(raw)
        if (normalized.isBlank()) return null

        when (normalized) {
            "always", "true" -> return true
            "never", "false" -> return false
        }

        Regex("^battery\\s*(<=|>=|<|>|==)\\s*(\\d{1,3})\\s*%?$").find(normalized)?.let { match ->
            val battery = facts.batteryPercent ?: return null
            val value = match.groupValues[2].toIntOrNull() ?: return null
            return compare(battery, match.groupValues[1], value)
        }
        Regex("^(charging|wifi|bluetooth|vpn|network|accessibility)\\s*(==|=)?\\s*(on|off)$").find(normalized)?.let { match ->
            val actual = when (match.groupValues[1]) {
                "charging" -> facts.charging
                "wifi" -> facts.wifi
                "bluetooth" -> facts.bluetooth
                "vpn" -> facts.vpn
                "network" -> facts.network
                else -> facts.accessibility
            } ?: return null
            val wanted = match.groupValues[3] == "on"
            return actual == wanted
        }
        Regex("^(charging|wifi|bluetooth|vpn|network|accessibility)$").find(normalized)?.let { match ->
            val actual = when (match.groupValues[1]) {
                "charging" -> facts.charging
                "wifi" -> facts.wifi
                "bluetooth" -> facts.bluetooth
                "vpn" -> facts.vpn
                "network" -> facts.network
                else -> facts.accessibility
            } ?: return null
            return actual
        }
        Regex("^last\\s*(==|=)?\\s*(success|failure)$").find(normalized)?.let { match ->
            val actual = facts.lastStepSucceeded ?: return null
            return if (match.groupValues[2] == "success") actual else !actual
        }
        Regex("^app\\s*(==|=)\\s*(.+)$").find(normalized)?.let { match ->
            val wanted = match.groupValues[2].trim()
            val current = "${facts.currentPackage.orEmpty()} ${facts.currentAppLabel.orEmpty()}".lowercase()
            if (current.isBlank()) return null
            return current.contains(wanted)
        }
        Regex("^app\\s*(!=)\\s*(.+)$").find(normalized)?.let { match ->
            val wanted = match.groupValues[2].trim()
            val current = "${facts.currentPackage.orEmpty()} ${facts.currentAppLabel.orEmpty()}".lowercase()
            if (current.isBlank()) return null
            return !current.contains(wanted)
        }
        Regex("^(notexists|exists)\\s+(.+)$").find(normalized)?.let { match ->
            val negate = match.groupValues[1] == "notexists"
            val target = match.groupValues[2].trim().trim('"', '\'', '«', '»')
            if (target.isBlank()) return null
            val found = UiMatcher.best(snapshot().elements, ElementQuery(target)) != null
            return if (negate) !found else found
        }
        return null
    }

    fun canonicalize(expression: String): String {
        // Comparators must survive: the general Persian normaliser drops them.
        // One pass, so a two-character operator is never split again.
        val spaced = expression.lowercase()
            .replace(Regex("(>=|<=|==|!=|>|<|=)"), " $1 ")
        val words = spaced.split(Regex("\\s+")).filter { it.isNotBlank() }
        val mapped = words.map { raw ->
            val token = fold(raw)
            persianToCanonical[token] ?: token
        }.filter { it.isNotBlank() }
        return mapped.joinToString(" ").trim().removePrefix("if ")
    }

    /** Folds Persian letters, Arabic forms and Persian digits without dropping symbols. */
    private fun fold(raw: String): String {
        val builder = StringBuilder(raw.length)
        for (char in raw) {
            when (char) {
                'ي' -> builder.append('ی')
                'ك' -> builder.append('ک')
                'آ', 'أ', 'إ' -> builder.append('ا')
                'ۀ', 'ة' -> builder.append('ه')
                '\u200c', '\u200d', '\u200e', '\u200f' -> Unit
                in '۰'..'۹' -> builder.append('0' + (char - '۰'))
                else -> builder.append(char)
            }
        }
        return builder.toString()
    }

    private fun compare(left: Int, operator: String, right: Int): Boolean = when (operator) {
        "<" -> left < right
        "<=" -> left <= right
        ">" -> left > right
        ">=" -> left >= right
        else -> left == right
    }

    /** Friendly list shown in the builder. */
    fun presets(): List<String> = listOf(
        "battery < 20",
        "charging == on",
        "wifi == on",
        "wifi == off",
        "bluetooth == on",
        "vpn == on",
        "vpn == off",
        "network == on",
        "last == success",
        "last == failure",
        "always",
    )
}
