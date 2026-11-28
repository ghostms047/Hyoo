package com.hyoo.assistant.service.accessibility

import android.content.Context
import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import com.hyoo.assistant.automation.AutomationBridge
import com.hyoo.assistant.automation.ScreenSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The real [AutomationBridge]. Every call runs on the main thread, requires the
 * live service, and returns false (never a fake success) when the action could
 * not be performed.
 */
class AccessibilityAutomationBridge(private val context: Context) : AutomationBridge {

    private val service: HyooAccessibilityService? get() = HyooAccessibilityService.instance

    override fun isReady(): Boolean = service != null

    override suspend fun snapshot(): ScreenSnapshot = withContext(Dispatchers.Main) {
        service?.snapshot() ?: ScreenSnapshot()
    }

    override suspend fun click(key: String): Boolean = withContext(Dispatchers.Main) {
        service?.clickKey(key) ?: false
    }

    override suspend fun setText(key: String, text: String): Boolean = withContext(Dispatchers.Main) {
        service?.setTextKey(key, text) ?: false
    }

    override suspend fun scroll(forward: Boolean): Boolean = withContext(Dispatchers.Main) {
        service?.scrollScreen(forward) ?: false
    }

    override suspend fun back(): Boolean = withContext(Dispatchers.Main) {
        service?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK) ?: false
    }

    override suspend fun home(): Boolean = withContext(Dispatchers.Main) {
        service?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME) ?: false
    }

    override suspend fun openQuickSettings(): Boolean = withContext(Dispatchers.Main) {
        service?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) ?: false
    }

    override suspend fun openApp(packageName: String): Boolean = withContext(Dispatchers.Main) {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return@withContext false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { context.startActivity(launch) }.isSuccess
    }

    override suspend fun currentPackage(): String? = withContext(Dispatchers.Main) {
        service?.currentPackageName()
    }

    /** Convenience for one-off reads that need the focused editable node. */
    suspend fun focusedEditableKey(): String? = withContext(Dispatchers.Main) {
        val root = service ?: return@withContext null
        root.snapshot().elements.firstOrNull { it.editable && !it.password }?.key
    }

    @Suppress("unused")
    private fun nodeAction(node: AccessibilityNodeInfo, action: Int): Boolean = node.performAction(action)
}
