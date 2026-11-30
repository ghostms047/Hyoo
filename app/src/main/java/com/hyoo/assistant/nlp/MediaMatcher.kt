package com.hyoo.assistant.nlp

/**
 * Ranked search over the names on the device: songs, playlists and files.
 *
 * The same rules as app search apply — exact and prefix hits first, then
 * contains, then token coverage, and only after that a tolerant comparison so
 * a Persian spelling (`چشمات`) still reaches a Latin title (`Cheshmat`).
 */
object MediaMatcher {

    data class Candidate(
        val id: Long,
        val title: String,
        val artist: String = "",
        val album: String = "",
    )

    /** Words that describe the request rather than the item. */
    private val noise = setOf(
        "آهنگ", "اهنگ", "ترک", "موزیک", "موسیقی", "صدا", "song", "songs", "track", "tracks",
        "music", "audio", "پخش", "پلی", "کن", "کنم", "بزنی", "بزن", "play", "پخشش",
        "برای", "از", "رو", "را", "یه", "یک", "واسه", "the", "a", "an", "of", "by",
        "please", "my", "لیست", "پخش", "فایل", "file", "نشون", "بده", "باز",
    )

    /** Query with request words removed, e.g. "آهنگ چشمات رو پخش کن" → "چشمات". */
    fun cleanQuery(raw: String): String = PersianNormalizer.normalize(raw)
        .split(' ')
        .filter { it.isNotBlank() && it !in noise }
        .joinToString(" ")

    fun rank(query: String, candidates: List<Candidate>, limit: Int = 8): List<Candidate> =
        rankScored(query, candidates, limit).map { it.first }

    /**
     * Ranked candidates with their scores. Anything at or above [STRONG_SCORE]
     * is a confident hit and can be acted on without asking.
     */
    fun rankScored(query: String, candidates: List<Candidate>, limit: Int = 8): List<Pair<Candidate, Int>> {
        val cleaned = cleanQuery(query)
        if (cleaned.isBlank()) return emptyList()
        val scored = candidates.mapNotNull { candidate ->
            score(cleaned, candidate)?.let { candidate to it }
        }.sortedByDescending { it.second }
        val strong = scored.filter { it.second >= STRONG_SCORE }
        val result = if (strong.isNotEmpty()) strong else scored
        return result.distinctBy { it.first.id }.take(limit)
    }

    const val STRONG_SCORE = 86

    private fun score(query: String, candidate: Candidate): Int? {
        val title = PersianNormalizer.normalize(candidate.title)
        if (title.isBlank()) return null
        val artist = PersianNormalizer.normalize(candidate.artist)
        val album = PersianNormalizer.normalize(candidate.album)
        if (title == query) return 100
        if (title.startsWith(query)) return 95
        if (query.length >= 2 && title.contains(query)) return 90
        if (artist.isNotBlank() && artist == query) return 88
        if (album.isNotBlank() && album == query) return 84
        if (artist.isNotBlank() && artist.contains(query)) return 80
        if (album.isNotBlank() && album.contains(query)) return 76
        val words = query.split(' ').filter { it.length >= 2 }
        if (words.isNotEmpty() && words.all { word ->
                title.contains(word) || artist.contains(word) || album.contains(word)
            }
        ) {
            return 74 + minOf(6, words.size)
        }
        // Persian spelling of a Latin name, or a small typing/ASR mistake.
        val latinQuery = PersianNormalizer.latinize(query)
        val latinTitle = PersianNormalizer.latinize(title)
        if (latinQuery.length >= 3 && latinTitle.contains(latinQuery)) return 72
        if (query.length >= 4 && PersianNormalizer.levenshtein(title, query, 2) <= 2) return 68
        if (words.isNotEmpty()) {
            val nameWords = listOf(title, artist, album)
                .flatMap { it.split(' ') }
                .filter { it.length >= 2 }
            val hits = words.count { word ->
                val latinWord = PersianNormalizer.latinize(word)
                nameWords.any { name ->
                    val latinName = PersianNormalizer.latinize(name)
                    PersianNormalizer.tokenEquals(name, word) ||
                        (
                            latinWord.length >= 3 && latinName.length >= 3 &&
                                PersianNormalizer.levenshtein(latinName, latinWord, 2) <= 2
                            )
                }
            }
            if (hits == words.size) return 66
        }
        return null
    }
}
