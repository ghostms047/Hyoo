package com.hyoo.assistant.automation

import com.hyoo.assistant.nlp.PersianNormalizer

enum class MatchMode { ANY, TEXT, DESCRIPTION, RESOURCE_ID, ROLE }

data class ElementQuery(
    val value: String,
    val mode: MatchMode = MatchMode.ANY,
    val requireClickable: Boolean = false,
    val requireEditable: Boolean = false,
) {
    val isBlankValue: Boolean get() = value.isBlank()
}

/**
 * Semantic element matching. Never uses screen coordinates for identification:
 * text, content description, resource id, class/role and accessible state are
 * what decide. Approximate matching tolerates the differences between a spoken
 * phrase and a button label.
 */
object UiMatcher {

    private const val MIN_SCORE = 55

    private val inputHints = listOf(
        "message", "پیام", "متن", "بنویس", "type", "chat", "گفتگو", "reply", "پاسخ", "search", "جستجو",
    )

    private val sendWords = listOf(
        "send", "ارسال", "بفرست", "send message", "send button", "ارسال پیام", "submit",
    )

    fun score(element: UiElement, query: ElementQuery): Int {
        if (!element.visible || !element.enabled) return 0
        if (query.requireClickable && !element.clickable) return 0
        if (query.requireEditable && !element.editable) return 0
        val target = PersianNormalizer.normalize(query.value)
        if (target.isBlank()) return 0
        var best = when (query.mode) {
            MatchMode.TEXT -> scoreString(element.text, target)
            MatchMode.DESCRIPTION -> scoreString(element.description, target)
            MatchMode.RESOURCE_ID -> scoreResource(element.resourceId, target)
            MatchMode.ROLE -> scoreRole(element, target)
            MatchMode.ANY -> maxOf(
                scoreString(element.text, target),
                scoreString(element.description, target),
                scoreString(element.hint, target),
                scoreResource(element.resourceId, target),
                scoreRole(element, target),
            )
        }
        if (best <= 0) return 0
        if (element.clickable) best += 4
        if (element.editable && query.requireEditable) best += 4
        return best
    }

    fun matches(element: UiElement, query: ElementQuery): Boolean = score(element, query) >= MIN_SCORE

    fun best(elements: List<UiElement>, query: ElementQuery): UiElement? =
        elements
            .map { it to score(it, query) }
            .filter { it.second >= MIN_SCORE }
            .maxByOrNull { it.second }
            ?.first

    fun all(elements: List<UiElement>, query: ElementQuery, limit: Int = 8): List<UiElement> =
        elements
            .map { it to score(it, query) }
            .filter { it.second >= MIN_SCORE }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.key }
            .take(limit)

    /**
     * Picks the most likely message/search field. Returns null when several
     * equally plausible fields exist, so callers can ask instead of typing into
     * an unrelated box.
     */
    fun findTextInput(elements: List<UiElement>, preferMessage: Boolean = true): UiElement? {
        val editable = elements.filter { it.editable && it.enabled && it.visible && !it.password }
        if (editable.isEmpty()) return null
        val scored = editable.map { element ->
            var score = 0
            val haystack = PersianNormalizer.normalize(
                listOf(element.hint, element.description, element.text, element.resourceId).joinToString(" "),
            )
            if (preferMessage) {
                if (inputHints.any { haystack.contains(it) }) score += 40
            }
            val type = element.className.lowercase()
            if (type.contains("edittext") || type.contains("textinput") || type.contains("textfield")) score += 20
            if (element.clickable) score += 2
            // Prefer the field nearest the bottom of the screen (message composers).
            element.bounds?.let { score += (it.bottom / 40).coerceAtMost(20) }
            element to score
        }
        val top = scored.maxByOrNull { it.second } ?: return null
        if (top.second < 8) return null
        val rivals = scored.filter { it !== top && it.second >= top.second - 4 && top.second >= 20 }
        return if (rivals.isNotEmpty()) null else top.first
    }

    /** Finds a send control, preferring a real button description. */
    fun findSendAction(elements: List<UiElement>): UiElement? {
        val candidates = elements.filter { it.clickable && it.visible && it.enabled && !it.editable }
        val scored = candidates.mapNotNull { element ->
            val haystack = PersianNormalizer.normalize(
                listOf(element.description, element.text, element.resourceId).joinToString(" "),
            )
            val word = sendWords.firstOrNull { haystack.contains(it) } ?: return@mapNotNull null
            var score = if (haystack == word) 100 else 80
            if (element.className.contains("Button", ignoreCase = true) ||
                element.className.contains("ImageButton", ignoreCase = true)
            ) {
                score += 10
            }
            element to score
        }
        return scored.maxByOrNull { it.second }?.first
    }

    /** Finds a search box (used to jump to a conversation inside a messaging app). */
    fun findSearchInput(elements: List<UiElement>): UiElement? {
        val editable = elements.filter { it.editable && it.enabled && it.visible && !it.password }
        return editable.firstOrNull { element ->
            val haystack = PersianNormalizer.normalize(
                listOf(element.hint, element.description, element.resourceId).joinToString(" "),
            )
            haystack.contains("search") || haystack.contains("جستجو") || haystack.contains("جست‌وجو")
        }
    }

    fun findByPositionHint(elements: List<UiElement>, hint: String): UiElement? {
        val editable = elements.filter { it.editable && it.enabled && it.visible && !it.password }
        if (editable.isEmpty()) return null
        return when {
            hint.contains("bottom") || hint.contains("پایین") ->
                editable.maxByOrNull { it.bounds?.top ?: 0 }
            hint.contains("top") || hint.contains("بالا") ->
                editable.minByOrNull { it.bounds?.top ?: Int.MAX_VALUE }
            else -> findTextInput(elements)
        }
    }

    private fun scoreString(raw: String, target: String): Int {
        val value = PersianNormalizer.normalize(raw)
        if (value.isBlank()) return 0
        if (value == target) return 100
        if (value.startsWith(target)) return 92
        if (value.contains(target)) return 84
        if (target.contains(value) && value.length >= 3) return 78
        val valueTokens = value.split(' ')
        val targetTokens = target.split(' ')
        val overlap = targetTokens.count { token -> valueTokens.any { PersianNormalizer.tokenEquals(it, token) } }
        if (overlap > 0 && overlap == targetTokens.size) return 70
        if (overlap > 0) return 60 + (overlap * 5)
        if (target.length >= 3 && value.length >= 3) {
            val distance = PersianNormalizer.levenshtein(value, target, 2)
            if (distance <= 2) return 62
        }
        return 0
    }

    private fun scoreResource(resourceId: String, target: String): Int {
        if (resourceId.isBlank()) return 0
        val id = PersianNormalizer.normalize(resourceId)
        return when {
            id == target -> 100
            id.endsWith(":id/${target.replace(' ', '_')}") -> 96
            id.endsWith("/${target.replace(' ', '_')}") -> 96
            id.contains(target.replace(' ', '_')) -> 80
            else -> 0
        }
    }

    private fun scoreRole(element: UiElement, target: String): Int {
        val role = element.role
        val type = element.className.lowercase()
        val wantsInput = target in setOf("input", "edit", "field", "textbox", "کادر", "ورودی", "فیلد")
        val wantsButton = target in setOf("button", "دکمه", "btn")
        val wantsToggle = target in setOf("toggle", "switch", "سوییچ", "کلید")
        return when {
            wantsInput && element.editable -> 100
            wantsButton && (element.clickable || type.contains("button")) -> 90
            wantsToggle && element.checkable -> 90
            target == role -> 85
            target.isNotBlank() && type.contains(target) -> 75
            else -> 0
        }
    }
}
