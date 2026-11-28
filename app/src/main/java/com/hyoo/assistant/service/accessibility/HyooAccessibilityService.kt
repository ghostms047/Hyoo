package com.hyoo.assistant.service.accessibility

import android.accessibilityservice.AccessibilityService
import android.graphics.Path
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.hyoo.assistant.automation.RectI
import com.hyoo.assistant.automation.RoutineRecorder
import com.hyoo.assistant.automation.ScreenSnapshot
import com.hyoo.assistant.automation.UiElement

/**
 * Accessibility service with two clearly separated jobs, both of which the user
 * must switch on explicitly:
 *
 *  1. Global actions (back, home, recents, shade, quick settings, lock).
 *  2. Interface automation the user asked for: reading the visible node tree so
 *     routines and messaging can find elements by their accessible name instead
 *     of guessing screen coordinates.
 *
 * It never runs on its own: snapshots are only taken while an action Hyoo was
 * asked to perform needs them.
 */
class HyooAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !RoutineRecorder.isRecording()) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val packageName = event.packageName?.toString() ?: return
                val label = runCatching {
                    val info = packageManager.getApplicationInfo(packageName, 0)
                    packageManager.getApplicationLabel(info).toString()
                }.getOrNull()
                RoutineRecorder.recordWindow(packageName, label)
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                val packageName = event.packageName?.toString() ?: return
                val node = event.source ?: return
                RoutineRecorder.recordClick(
                    packageName = packageName,
                    text = node.text?.toString(),
                    description = node.contentDescription?.toString(),
                    resourceId = node.viewIdResourceName,
                    isPassword = node.isPassword,
                    editable = node.isEditable,
                )
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun currentPackageName(): String? = runCatching {
        rootInActiveWindow?.packageName?.toString()
    }.getOrNull()

    /**
     * Flattens the live window into [UiElement]s. The key of every element is its
     * child-index path from the root, which stays valid while the screen does not
     * change and lets a later call act on exactly that element.
     */
    fun snapshot(): ScreenSnapshot {
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return ScreenSnapshot()
        val elements = mutableListOf<UiElement>()
        val packageName = root.packageName?.toString().orEmpty()
        traverse(root, "", 0, elements)
        return ScreenSnapshot(packageName, elements)
    }

    private fun traverse(
        node: AccessibilityNodeInfo,
        path: String,
        depth: Int,
        out: MutableList<UiElement>,
    ) {
        if (depth > MAX_DEPTH || out.size >= MAX_NODES) return
        val text = node.text?.toString().orEmpty()
        val description = node.contentDescription?.toString().orEmpty()
        val hint = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            node.hintText?.toString().orEmpty()
        } else {
            ""
        }
        val clickable = node.isClickable
        val editable = node.isEditable
        val scrollable = node.isScrollable
        val checkable = node.isCheckable
        val interesting = text.isNotBlank() || description.isNotBlank() || hint.isNotBlank() ||
            clickable || editable || scrollable || checkable
        if (interesting) {
            val bounds = Rect().also { node.getBoundsInScreen(it) }
            out += UiElement(
                key = path.ifBlank { "root" },
                text = text,
                description = description,
                hint = hint,
                resourceId = node.viewIdResourceName.orEmpty(),
                className = node.className?.toString().orEmpty(),
                packageName = node.packageName?.toString().orEmpty(),
                editable = editable,
                clickable = clickable,
                scrollable = scrollable,
                checkable = checkable,
                checked = node.isChecked,
                selected = node.isSelected,
                enabled = node.isEnabled,
                password = node.isPassword,
                visible = node.isVisibleToUser,
                depth = depth,
                bounds = RectI(bounds.left, bounds.top, bounds.right, bounds.bottom),
            )
        }
        for (index in 0 until node.childCount) {
            val child = runCatching { node.getChild(index) }.getOrNull() ?: continue
            val childPath = if (path.isBlank()) index.toString() else "$path/$index"
            traverse(child, childPath, depth + 1, out)
        }
    }

    private fun nodeAt(key: String): AccessibilityNodeInfo? {
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return null
        if (key == "root" || key.isBlank()) return root
        var current: AccessibilityNodeInfo = root
        for (part in key.split('/')) {
            val index = part.toIntOrNull() ?: return null
            current = runCatching { current.getChild(index) }.getOrNull() ?: return null
        }
        return current
    }

    fun clickKey(key: String): Boolean {
        var node = nodeAt(key) ?: return false
        repeat(6) {
            if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            node = node.parent ?: return false
        }
        return false
    }

    fun setTextKey(key: String, text: String): Boolean {
        val node = nodeAt(key) ?: return false
        if (node.isPassword) return false
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val arguments = android.os.Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
    }

    fun scrollScreen(forward: Boolean): Boolean {
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return false
        val scrollable = findScrollable(root) ?: return swipe(forward)
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        return scrollable.performAction(action) || swipe(forward)
    }

    private fun findScrollable(node: AccessibilityNodeInfo, depth: Int = 0): AccessibilityNodeInfo? {
        if (depth > 12) return null
        if (node.isScrollable && node.isVisibleToUser) return node
        for (index in 0 until node.childCount) {
            val child = runCatching { node.getChild(index) }.getOrNull() ?: continue
            findScrollable(child, depth + 1)?.let { return it }
        }
        return null
    }

    /** Gesture fallback for apps that expose no scrollable node. */
    private fun swipe(forward: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels / 2f
        val path = Path()
        if (forward) {
            path.moveTo(centerX, metrics.heightPixels * 0.72f)
            path.lineTo(centerX, metrics.heightPixels * 0.30f)
        } else {
            path.moveTo(centerX, metrics.heightPixels * 0.34f)
            path.lineTo(centerX, metrics.heightPixels * 0.74f)
        }
        val gesture = android.accessibilityservice.GestureDescription.Builder()
            .addStroke(
                android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 260),
            )
            .build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        private const val MAX_DEPTH = 28
        private const val MAX_NODES = 500

        @Volatile
        var instance: HyooAccessibilityService? = null
            private set
    }
}
