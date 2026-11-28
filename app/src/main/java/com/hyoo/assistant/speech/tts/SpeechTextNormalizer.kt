package com.hyoo.assistant.speech.tts

import com.hyoo.assistant.domain.model.Lang

/**
 * Turns assistant responses into text that a Persian (or English) TTS voice
 * reads naturally.
 *
 * Persian voices handle Persian words well but stumble over Latin brand names,
 * percentage signs, times and decimals, so those are spelled out here before
 * the text reaches the engine. Pure Kotlin on purpose: it is unit-tested and
 * runs without Android.
 */
object SpeechTextNormalizer {

    /** Latin product names that Persian voices mispronounce or spell out. */
    private val persianTerms: List<Pair<Regex, String>> = buildList {
        fun term(pattern: String, spoken: String) {
            add(Regex("(?iu)(?<![\\p{L}\\d])$pattern(?![\\p{L}\\d])") to spoken)
        }
        term("wi[-\\s]?fi", "وای فای")
        term("wifi", "وای فای")
        term("vpn", "وی پی ان")
        term("bluetooth", "بلوتوث")
        term("youtube", "یوتیوب")
        term("telegram", "تلگرام")
        term("instagram", "اینستاگرام")
        term("whatsapp", "واتس اپ")
        term("google", "گوگل")
        term("android", "اندروید")
        term("gps", "جی پی اس")
        term("nfc", "ان اف سی")
        term("usb", "یو اس بی")
        term("sms", "پیامک")
        term("dnd", "مزاحم نشوید")
        term("otp", "کد یک بار مصرف")
        term("api", "ای پی آی")
        term("ok", "باشه")
    }

    /** English abbreviations that sound poor when read letter by letter. */
    private val englishTerms: List<Pair<Regex, String>> = listOf(
        Regex("(?iu)(?<![\\p{L}\\d])wi[-\\s]?fi(?![\\p{L}\\d])") to "wye fye",
        Regex("(?iu)(?<![\\p{L}\\d])vpn(?![\\p{L}\\d])") to "vee pee en",
        Regex("(?iu)(?<![\\p{L}\\d])sms(?![\\p{L}\\d])") to "text message",
        Regex("(?iu)(?<![\\p{L}\\d])otp(?![\\p{L}\\d])") to "one time code",
        Regex("(?iu)(?<![\\p{L}\\d])dnd(?![\\p{L}\\d])") to "do not disturb",
    )

    fun normalize(text: String, lang: Lang): String {
        if (text.isBlank()) return ""
        var out = text

        // Markdown and decorative characters are read out by some engines.
        out = out.replace(Regex("[*_`#>]+"), " ")
        out = out.replace(Regex("[\\u2190-\\u21FF\\u2600-\\u27BF\\uD83C-\\uDBFF\\uDC00-\\uDFFF]"), " ")

        // Persian/Arabic variants and joiners.
        out = out.replace('ي', 'ی').replace('ك', 'ک').replace('ة', 'ه')
        out = out.replace('\u200c', ' ').replace('\u200d', ' ')

        if (lang == Lang.FA) {
            persianTerms.forEach { (pattern, spoken) -> out = pattern.replace(out, spoken) }
        } else {
            englishTerms.forEach { (pattern, spoken) -> out = pattern.replace(out, spoken) }
        }

        // Percentages and decimals (Latin and Persian digits).
        out = out.replace(Regex("([0-9۰-۹]+)\\s*[%٪]"), "$1 درصد")
        out = out.replace(Regex("([0-9۰-۹]+)[.٫]([0-9۰-۹]+)"), "$1 ممیز $2")

        // Clock times: 12:30 -> 12 و 30.
        out = out.replace(Regex("([0-9۰-۹]{1,2}):([0-9۰-۹]{2})"), "$1 و $2")

        // Dates written with slashes are read as numbers; keep the separators
        // but drop repeated punctuation that makes voices pause oddly.
        out = out.replace(Regex("[\\u2026\\.]{2,}"), "،")
        out = out.replace(Regex("[!?؟]{2,}"), "!")
        out = out.replace(Regex("\\s*([،؛,;])\\s*"), "$1 ")
        out = out.replace(Regex("\\s+"), " ").trim()

        if (lang == Lang.FA) out = toPersianDigits(out)
        return out
    }

    private fun toPersianDigits(input: String): String {
        val map = mapOf(
            '0' to '۰', '1' to '۱', '2' to '۲', '3' to '۳', '4' to '۴',
            '5' to '۵', '6' to '۶', '7' to '۷', '8' to '۸', '9' to '۹',
        )
        return buildString(input.length) {
            input.forEach { ch -> append(map[ch] ?: ch) }
        }
    }

    /**
     * Auto language selection: a reply that is mostly Latin script is better
     * read by the English voice even when the UI language is Persian.
     */
    fun speechLanguageFor(text: String, requested: Lang, autoLanguage: Boolean): Lang {
        if (!autoLanguage) return requested
        var persian = 0
        var latin = 0
        text.forEach { ch ->
            when {
                ch in '\u0600'..'\u06FF' -> persian++
                ch in 'a'..'z' || ch in 'A'..'Z' -> latin++
            }
        }
        return when {
            persian == 0 && latin > 0 -> Lang.EN
            latin > persian * 2 && latin > 8 -> Lang.EN
            persian > 0 -> Lang.FA
            else -> requested
        }
    }
}
