package com.hyoo.assistant.speech

/**
 * Fixes the recognition slips Hyoo sees most often for Persian commands before
 * the transcript reaches the intent matcher.
 *
 * Only unambiguous spellings are rewritten: common spellings of product names
 * and split compound verbs. Names and everything else are left untouched so a
 * wrong correction can never redirect a command to another person or app.
 * Pure Kotlin, so it is unit-tested.
 */
object SpeechTextCorrector {

    private val rules: List<Pair<Regex, String>> = listOf(
        phrase("(?:وای[\\s‌]*فای|وای[\\s‌]*فی|وایفای|wifi|wi[\\s-]?fi)", "وایفای"),
        phrase("(?:بلوتوس|بلوتوذ|بلوتوت)", "بلوتوث"),
        phrase("(?:تلگرم|تلگرام|telegram)", "تلگرام"),
        phrase("(?:اینستگرام|اینستاگرم|اینستا|instagram)", "اینستاگرام"),
        phrase("(?:یو[\\s‌]*تیوب|یوتوب|youtube)", "یوتیوب"),
        phrase("(?:واتساپ|واتس[\\s‌]*اپ|whatsapp)", "واتساپ"),
        phrase("(?:ماین[\\s‌]*کرافت|ماینکرفت|minecraft)", "Minecraft"),
        phrase("هیو", "هیو"),
        phrase("(?:روشن[\\s‌]*کن|روشنکن)", "روشن کن"),
        phrase("(?:خاموش[\\s‌]*کن|خاموشکن)", "خاموش کن"),
        phrase("(?:پخش[\\s‌]*کن|پخشکن)", "پخش کن"),
        phrase("(?:باز[\\s‌]*کن|بازکن)", "باز کن"),
        phrase("(?:تماس[\\s‌]*بگیر|تماسبگیر)", "تماس بگیر"),
        phrase("(?:پیام[\\s‌]*بده|پیامبده)", "پیام بده"),
        phrase("(?:سرچ[\\s‌]*کن|سرچکن)", "جستجو کن"),
    )

    private fun phrase(pattern: String, replacement: String): Pair<Regex, String> =
        Regex("(?iu)(?<![\\p{L}])$pattern(?![\\p{L}])") to replacement

    fun correct(text: String): String {
        if (text.isBlank()) return text
        var out = text
        rules.forEach { (pattern, replacement) ->
            out = pattern.replace(out, replacement)
        }
        return out.replace(Regex("\\s+"), " ").trim()
    }
}
