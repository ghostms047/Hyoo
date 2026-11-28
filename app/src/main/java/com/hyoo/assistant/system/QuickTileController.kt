package com.hyoo.assistant.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.hyoo.assistant.automation.AutomationBridge
import com.hyoo.assistant.automation.ElementQuery
import com.hyoo.assistant.automation.UiMatcher
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.loc
import kotlinx.coroutines.delay

/**
 * Quick Settings awareness.
 *
 * Android has no public API for an app to flip another app's Quick Settings
 * tile, so Hyoo never pretends it did. It can:
 *  - discover which installed apps publish a tile (via the documented QS_TILE
 *    service intent),
 *  - open the real Quick Settings panel,
 *  - with accessibility granted, find the tile by its label in the panel and tap
 *    it like a user would,
 *  - otherwise hand the user the exact panel and say what to tap.
 */
class QuickTileController(
    private val context: Context,
    private val apps: AppController,
) {

    data class TileProvider(val packageName: String, val label: String)

    fun providers(): List<TileProvider> = runCatching {
        context.packageManager
            .queryIntentServices(Intent(ACTION_QS_TILE), PackageManager.MATCH_ALL)
            .mapNotNull { it.serviceInfo?.packageName }
            .distinct()
            .filter { it != context.packageName }
            .map { TileProvider(it, apps.labelOf(it)) }
            .sortedBy { it.label.lowercase() }
    }.getOrDefault(emptyList())

    fun findProvider(query: String): TileProvider? {
        if (query.isBlank()) return null
        val candidates = providers()
        return candidates.firstOrNull { it.label.equals(query, ignoreCase = true) }
            ?: candidates.firstOrNull { it.label.contains(query, ignoreCase = true) }
            ?: apps.search(query, 1).firstOrNull()?.let { app ->
                candidates.firstOrNull { it.packageName == app.packageName }
            }
    }

    suspend fun tapTile(query: String, label: String, bridge: AutomationBridge): ActionResult {
        if (!bridge.isReady()) {
            return ActionResult.NeedsPermission(
                com.hyoo.assistant.domain.model.Capability.ACCESSIBILITY,
                loc(
                    "برای پیدا کردن کاشی $label در پنل تنظیمات سریع به سرویس دسترس‌پذیری نیاز دارم.",
                    "I need accessibility to find the $label tile inside Quick Settings.",
                ),
            )
        }
        if (!bridge.openQuickSettings()) {
            return ActionResult.Failure(loc("پنل تنظیمات سریع باز نشد.", "Quick Settings did not open."))
        }
        val deadline = System.currentTimeMillis() + 4_000
        while (System.currentTimeMillis() < deadline) {
            delay(350)
            val snapshot = bridge.snapshot()
            val tile = UiMatcher.best(
                snapshot.elements,
                ElementQuery(query.ifBlank { label }, requireClickable = true),
            ) ?: snapshot.elements.firstOrNull { element ->
                element.clickable && element.label.contains(query, ignoreCase = true)
            }
            if (tile != null) {
                if (bridge.click(tile.key)) {
                    delay(400)
                    return ActionResult.Success(
                        loc(
                            "کاشی «${tile.label.ifBlank { label }}» در تنظیمات سریع لمس شد.",
                            "Tapped the \"${tile.label.ifBlank { label }}\" tile in Quick Settings.",
                        ),
                        detail = loc(
                            "وضعیت نهایی را خود اندروید و برنامه کاشی تعیین می‌کند.",
                            "Android and the tile's own app decide the final state.",
                        ),
                    )
                }
                return ActionResult.Failure(
                    loc("کاشی پیدا شد اما لمس نشد.", "The tile was found but could not be tapped."),
                )
            }
            // Expand the collapsed shade once and look again.
            if (System.currentTimeMillis() + 1_500 < deadline) bridge.scroll(true)
        }
        return ActionResult.Unsupported(
            loc(
                "پنل تنظیمات سریع باز شد اما کاشی «$label» را در آن پیدا نکردم. اگر کاشی پنهان است، از ویرایش کاشی‌ها اضافه‌اش کن.",
                "I opened Quick Settings but couldn't find the \"$label\" tile. If it's hidden, add it from the tile editor.",
            ),
        )
    }

    companion object {
        const val ACTION_QS_TILE = "android.service.quicksettings.action.QS_TILE"
    }
}
