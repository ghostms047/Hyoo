package com.hyoo.assistant.automation

/**
 * The only door between Hyoo's reasoning and the device UI. Implemented by the
 * accessibility service; when the service is not enabled the [Unavailable]
 * implementation answers honestly instead of pretending anything happened.
 */
interface AutomationBridge {

    fun isReady(): Boolean

    suspend fun snapshot(): ScreenSnapshot

    suspend fun click(key: String): Boolean

    suspend fun setText(key: String, text: String): Boolean

    suspend fun scroll(forward: Boolean): Boolean

    suspend fun back(): Boolean

    suspend fun home(): Boolean

    suspend fun openQuickSettings(): Boolean

    suspend fun openApp(packageName: String): Boolean

    suspend fun currentPackage(): String?

    /** Polls the live screen until [query] matches or the timeout passes. */
    suspend fun waitForElement(query: ElementQuery, timeoutMs: Long): UiElement? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val match = UiMatcher.best(snapshot().elements, query)
            if (match != null) return match
            kotlinx.coroutines.delay(300)
        }
        return null
    }

    suspend fun waitForPackage(packageName: String, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (currentPackage() == packageName) return true
            kotlinx.coroutines.delay(250)
        }
        return currentPackage() == packageName
    }

    /** Used in unit tests and when the user has not granted accessibility. */
    class Unavailable : AutomationBridge {
        override fun isReady(): Boolean = false
        override suspend fun snapshot(): ScreenSnapshot = ScreenSnapshot()
        override suspend fun click(key: String): Boolean = false
        override suspend fun setText(key: String, text: String): Boolean = false
        override suspend fun scroll(forward: Boolean): Boolean = false
        override suspend fun back(): Boolean = false
        override suspend fun home(): Boolean = false
        override suspend fun openQuickSettings(): Boolean = false
        override suspend fun openApp(packageName: String): Boolean = false
        override suspend fun currentPackage(): String? = null
    }
}
