package com.hyoo.assistant.automation

/**
 * Android-free description of what is currently on screen. The accessibility
 * bridge fills it from the real node tree; everything above this layer (routine
 * engine, messaging automation, unit tests) only sees this plain data, which
 * keeps UI reasoning semantic instead of coordinate based.
 */

data class RectI(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val area: Int get() = width * height
}

data class UiElement(
    /** Stable path inside the node tree, used to act on this exact element later. */
    val key: String,
    val text: String = "",
    val description: String = "",
    val hint: String = "",
    val resourceId: String = "",
    val className: String = "",
    val packageName: String = "",
    val editable: Boolean = false,
    val clickable: Boolean = false,
    val scrollable: Boolean = false,
    val checkable: Boolean = false,
    val checked: Boolean = false,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val password: Boolean = false,
    val visible: Boolean = true,
    val depth: Int = 0,
    val bounds: RectI? = null,
) {
    val label: String get() = text.ifBlank { description }.ifBlank { hint }
    val role: String
        get() = when {
            editable -> "input"
            checkable -> "toggle"
            className.contains("Button", ignoreCase = true) || clickable -> "button"
            scrollable -> "scroll"
            else -> "text"
        }
    val shortType: String
        get() = className.substringAfterLast('.').ifBlank { role }
}

data class ScreenSnapshot(
    val packageName: String = "",
    val elements: List<UiElement> = emptyList(),
) {
    val isEmpty: Boolean get() = elements.isEmpty()
}
