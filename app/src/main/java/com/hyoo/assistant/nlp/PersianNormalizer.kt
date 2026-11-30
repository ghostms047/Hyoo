package com.hyoo.assistant.nlp

/**
 * Persian-first text normalisation shared by the matcher and the entity
 * extractor. Speech recognisers commonly return Arabic yeh/kaf, ZWNJ, Arabic
 * digits and extra punctuation; all of that is folded to one canonical form.
 */
object PersianNormalizer {

    private val charMap: Map<Char, Char> = mapOf(
        'ي' to 'ی', 'ك' to 'ک', 'ة' to 'ه', 'ۀ' to 'ه', 'ٱ' to 'ا',
        'أ' to 'ا', 'إ' to 'ا', 'آ' to 'ا', 'ؤ' to 'و', 'ئ' to 'ی',
        'ء' to ' ', 'ـ' to ' ',
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
    )

    private val numberWords: Map<String, Double> = buildMap {
        putAll(
            mapOf(
                "صفر" to 0.0, "یک" to 1.0, "یه" to 1.0, "دو" to 2.0, "سه" to 3.0,
                "چهار" to 4.0, "پنج" to 5.0, "شش" to 6.0, "هفت" to 7.0, "هشت" to 8.0,
                "نه" to 9.0, "ده" to 10.0, "یازده" to 11.0, "دوازده" to 12.0,
                "سیزده" to 13.0, "چهارده" to 14.0, "پانزده" to 15.0, "پونزده" to 15.0,
                "شانزده" to 16.0, "شونزده" to 16.0, "هفده" to 17.0, "هیفده" to 17.0,
                "هجده" to 18.0, "هیجده" to 18.0, "نوزده" to 19.0, "بیست" to 20.0,
                "سی" to 30.0, "چهل" to 40.0, "پنجاه" to 50.0, "شصت" to 60.0,
                "هفتاد" to 70.0, "هشتاد" to 80.0, "نود" to 90.0, "صد" to 100.0,
                "یکصد" to 100.0, "دویست" to 200.0, "سیصد" to 300.0, "چهارصد" to 400.0,
                "پانصد" to 500.0, "ششصد" to 600.0, "هفتصد" to 700.0, "هشتصد" to 800.0,
                "نهصد" to 900.0, "هزار" to 1000.0, "نیم" to 0.5, "نصف" to 0.5,
                "ربع" to 0.25,
                "zero" to 0.0, "one" to 1.0, "two" to 2.0, "three" to 3.0,
                "four" to 4.0, "five" to 5.0, "six" to 6.0, "seven" to 7.0,
                "eight" to 8.0, "nine" to 9.0, "ten" to 10.0, "eleven" to 11.0,
                "twelve" to 12.0, "thirteen" to 13.0, "fourteen" to 14.0,
                "fifteen" to 15.0, "sixteen" to 16.0, "seventeen" to 17.0,
                "eighteen" to 18.0, "nineteen" to 19.0, "twenty" to 20.0,
                "thirty" to 30.0, "forty" to 40.0, "fifty" to 50.0, "sixty" to 60.0,
                "seventy" to 70.0, "eighty" to 80.0, "ninety" to 90.0,
                "hundred" to 100.0, "thousand" to 1000.0, "half" to 0.5,
                "quarter" to 0.25,
            ),
        )
    }

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val out = StringBuilder(input.length)
        for (raw in input) {
            val ch = charMap[raw] ?: raw
            when {
                ch == '\u200c' || ch == '\u200d' || ch == '\u200e' || ch == '\u200f' -> out.append(' ')
                ch.isWhitespace() -> out.append(' ')
                ch in '۰'..'۹' -> out.append('0' + (ch - '۰'))
                ch.isLetterOrDigit() || ch == ':' || ch == '%' || ch == '.' || ch == '/' || ch == '-' -> {
                    if (ch == '-') out.append(' ') else out.append(ch.lowercaseChar())
                }
                else -> out.append(' ')
            }
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }

    fun tokens(input: String): List<String> =
        normalize(input).split(' ').filter { it.isNotBlank() }

    private val latinMap: Map<Char, String> = mapOf(
        'ا' to "a", 'ب' to "b", 'پ' to "p", 'ت' to "t", 'ث' to "s",
        'ج' to "j", 'چ' to "ch", 'ح' to "h", 'خ' to "kh", 'د' to "d", 'ذ' to "z",
        'ر' to "r", 'ز' to "z", 'ژ' to "zh", 'س' to "s", 'ش' to "sh", 'ص' to "s",
        'ض' to "z", 'ط' to "t", 'ظ' to "z", 'ع' to "a", 'غ' to "gh", 'ف' to "f",
        'ق' to "gh", 'ک' to "k", 'گ' to "g", 'ل' to "l", 'م' to "m", 'ن' to "n",
        'و' to "v", 'ه' to "h", 'ی' to "i",
    )

    /**
     * Folds Persian letters into a rough Latin form, so a name spoken or typed
     * in Persian can still be compared with the English spelling saved on the
     * device (`علی` ↔ `Ali`, `آرمان` ↔ `Arman`).
     */
    fun latinize(input: String): String = buildString {
        for (char in normalize(input)) {
            if (char == ' ') continue
            val mapped = latinMap[char]
            if (mapped != null) append(mapped) else if (char.isLetterOrDigit()) append(char)
        }
    }

    /**
     * Token equality tolerant of common Persian suffixes and one ASR edit:
     * `عکسهامو` matches `عکسها`, `وایفای` matches `وای فای` after normalising.
     */
    fun tokenEquals(a: String, b: String): Boolean {
        if (a == b) return true
        val minLen = minOf(a.length, b.length)
        val longer = if (a.length >= b.length) a else b
        val shorter = if (a.length >= b.length) b else a
        // Plural and possessive suffixes on short stems: عکس‌هامو ↔ عکس‌ها.
        if (minLen >= 2 && longer.startsWith(shorter) &&
            longer.substring(shorter.length) in PERSIAN_SUFFIXES
        ) {
            return true
        }
        // One Persian ending on a short stem: صدای ↔ صدا, چقدره ↔ چقدر,
        // گوشیم ↔ گوشی. Latin endings ("mode" vs "model") stay different.
        if (minLen >= 3 && longer.length == shorter.length + 1 && longer.startsWith(shorter) &&
            (longer.last() == 'ه' || longer.last() == 'ی' || longer.last() == 'م')
        ) {
            return true
        }
        if (minLen < 4) return false
        if (longer.startsWith(shorter)) {
            val extra = longer.substring(shorter.length)
            // Only longer stems tolerate a short ending; "mode" must not
            // swallow "model" or "تو" swallow "توی".
            if (minLen >= 5 && extra.length <= 2) return true
            if (extra.length <= 4 && extra.startsWith("ها")) return true
        }
        // One ASR edit, but only for longer words that still start the same;
        // this keeps "درباره" (about) from matching "دوباره" (again).
        return minLen >= 6 && a.take(2) == b.take(2) && levenshtein(a, b, 1) <= 1
    }

    private val PERSIAN_SUFFIXES = setOf(
        "م", "یی", "ها", "های", "هام", "هات", "هامو", "مون", "تون", "شون", "شان", "مو",
    )

    fun containsSequence(haystack: List<String>, needle: List<String>): Boolean {
        if (needle.isEmpty() || haystack.isEmpty()) return false
        var j = 0
        for (token in haystack) {
            if (tokenEquals(token, needle[j])) {
                j++
                if (j == needle.size) return true
            }
        }
        return false
    }

    fun levenshtein(a: String, b: String, limit: Int = Int.MAX_VALUE): Int {
        if (a == b) return 0
        if (kotlin.math.abs(a.length - b.length) > limit) return limit + 1
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            var rowMin = current[0]
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(current[j - 1] + 1, previous[j] + 1, previous[j - 1] + cost)
                if (current[j] < rowMin) rowMin = current[j]
            }
            if (rowMin > limit) return limit + 1
            val tmp = previous
            previous = current
            current = tmp
        }
        return previous[b.length]
    }

    fun numberValue(token: String): Double? = numberWords[token]

    fun parseNumber(raw: String): Int? {
        val norm = normalize(raw)
        Regex("\\d+").find(norm)?.let { return it.value.toIntOrNull() }
        var current = 0.0
        var found = false
        for (token in norm.split(' ')) {
            if (token == "و" || token == "and") continue
            val value = numberWords[token] ?: continue
            found = true
            current = when (value) {
                1000.0 -> (if (current == 0.0) 1.0 else current) * 1000.0
                100.0 -> (if (current == 0.0) 1.0 else current) * 100.0
                else -> current + value
            }
        }
        return if (found) current.toInt() else null
    }

    fun parsePercent(raw: String): Int? {
        val norm = normalize(raw)
        Regex("(\\d{1,3})\\s*(?:%|درصد|percent)").find(norm)?.let {
            return it.groupValues[1].toIntOrNull()?.coerceIn(0, 100)
        }
        if (norm.contains("سه چهارم") || norm.contains("three quarters") || norm.contains("three fourths")) return 75
        if (norm.contains("نصف") || norm.contains("نیم") || norm.contains("half")) return 50
        if (norm.contains("ربع") || norm.contains("quarter")) return 25
        Regex("(\\d{1,3})\\s*%").find(norm)?.let {
            return it.groupValues[1].toIntOrNull()?.coerceIn(0, 100)
        }
        return null
    }

    private fun unitMillis(token: String): Long? = when (token) {
        "ثانیه", "ثانیه‌ای", "ثانیه‌ی", "second", "seconds", "sec", "secs" -> 1_000L
        "دقیقه", "دقیقه‌ای", "دقیقه‌ی", "minute", "minutes", "min", "mins" -> 60_000L
        "ساعت", "ساعته", "ساعتی", "hour", "hours", "hr", "hrs" -> 3_600_000L
        "روز", "روزه", "day", "days" -> 86_400_000L
        else -> null
    }

    fun parseDurationMs(raw: String): Long? {
        val norm = normalize(raw)
        if (norm.isBlank()) return null
        val tokens = norm.split(' ').filter { it.isNotBlank() && it != "و" && it != "and" }
        var total = 0L
        var any = false
        for (index in tokens.indices) {
            val unit = unitMillis(tokens[index]) ?: continue
            var amount = 0.0
            var hasAmount = false
            var back = index - 1
            var steps = 0
            while (back >= 0 && steps < 3) {
                val token = tokens[back]
                if (token == "نیم" || token == "half") {
                    amount += 0.5; hasAmount = true
                } else if (token == "ربع" || token == "quarter") {
                    amount += 0.25; hasAmount = true
                } else {
                    val value = numberWords[token] ?: break
                    amount += value; hasAmount = true
                }
                back--
                steps++
            }
            if (!hasAmount) amount = 1.0
            total += (amount * unit).toLong()
            any = true
        }
        // "یک ساعت و نیم" / "one and a half hours"
        if (Regex("(ساعت|hour).*(نیم|half)").containsMatchIn(norm)) total += 30 * 60_000L
        if (Regex("(ساعت|hour).*(ربع|quarter)").containsMatchIn(norm)) total += 15 * 60_000L
        return if (any && total > 0) total else null
    }

    private val stopwordsFa = setOf(
        "به", "با", "از", "برای", "یه", "یک", "رو", "را", "که", "و", "در", "توی", "تو",
        "برام", "لطفا", "الان", "همین", "این", "اون", "کن", "بکن", "بده", "بدهید", "ام",
    )

    private val stopwordsEn = setOf(
        "to", "for", "a", "an", "the", "my", "please", "now", "this", "that", "me",
        "on", "in", "of", "can", "you", "would", "could", "i", "want", "it",
    )

    fun isStopword(token: String): Boolean = token in stopwordsFa || token in stopwordsEn

    /** Remaining words once command trigger words and stopwords are removed. */
    fun residualTokens(all: List<String>, matched: Set<String>): List<String> =
        all.filter { token ->
            token.isNotBlank() &&
                token != "و" && token != "and" &&
                !isStopword(token) &&
                matched.none { tokenEquals(token, it) }
        }
}
