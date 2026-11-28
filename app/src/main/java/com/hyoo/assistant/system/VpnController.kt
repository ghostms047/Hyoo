package com.hyoo.assistant.system

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.service.accessibility.HyooAccessibilityService

/**
 * VPN discovery and guidance using only documented Android APIs.
 *
 * Android deliberately gives no app the power to choose the system VPN or to
 * connect one silently: that is a user/system decision. Hyoo therefore detects
 * installed VPN apps, remembers a preferred one, opens the exact system screen
 * and, when the user has enabled accessibility, opens the app's own UI. It never
 * claims a tunnel exists when Android has not established one.
 */
class VpnController(
    private val context: Context,
    private val apps: AppController,
) {

    data class VpnApp(val packageName: String, val label: String)

    fun installedVpnApps(): List<VpnApp> {
        val fromServices = runCatching {
            context.packageManager
                .queryIntentServices(Intent(ACTION_VPN_SERVICE), 0)
                .mapNotNull { it.serviceInfo?.packageName }
        }.getOrDefault(emptyList())
        val fromKeywords = apps.search("vpn", 8).map { it.packageName }
        return (fromServices + fromKeywords)
            .distinct()
            .filter { apps.isInstalled(it) }
            .map { VpnApp(it, apps.labelOf(it)) }
            .sortedBy { it.label.lowercase() }
    }

    fun preferredPackage(configured: String?): String? =
        configured?.takeIf { it.isNotBlank() && apps.isInstalled(it) }

    fun isConnected(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    fun status(lang: Lang): ActionResult {
        val connected = isConnected()
        val vpnApps = installedVpnApps()
        val list = if (vpnApps.isEmpty()) {
            if (lang == Lang.FA) "برنامه VPN نصب‌شده‌ای پیدا نکردم." else "I didn't find any installed VPN app."
        } else {
            vpnApps.joinToString("، ") { it.label }
        }
        return if (connected) {
            ActionResult.Success(
                loc("اتصال VPN برقرار است.", "A VPN connection is active."),
                detail = loc("برنامه‌های VPN: $list", "VPN apps: $list"),
            )
        } else {
            ActionResult.Success(
                loc("در حال حاضر اتصال VPN فعالی نیست.", "There is no active VPN connection."),
                detail = loc("برنامه‌های VPN: $list", "VPN apps: $list"),
            )
        }
    }

    fun openVpnSettings(): ActionResult = try {
        context.startActivity(
            Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        ActionResult.Success(
            loc(
                "تنظیمات VPN اندروید باز شد؛ انتخاب و اتصال نهایی را خود اندروید تأیید می‌کند.",
                "Android's VPN settings opened; Android itself confirms the final choice and connection.",
            ),
            autoDismiss = false,
        )
    } catch (error: Exception) {
        try {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ActionResult.Success(
                loc("این دستگاه صفحه VPN اختصاصی ندارد؛ تنظیمات اصلی را باز کردم.", "No dedicated VPN screen here; opened main Settings."),
                autoDismiss = false,
            )
        } catch (second: Exception) {
            ActionResult.Failure(loc("تنظیمات باز نشد.", "Couldn't open settings."))
        }
    }

    fun describePreferred(configured: String?, lang: Lang): ActionResult {
        val preferred = preferredPackage(configured)
        return if (preferred == null) {
            ActionResult.Success(
                loc(
                    "هنوز VPN پیش‌فرضی انتخاب نکرده‌ای. بگو «VPN پیش‌فرضم رو روی ... بذار».",
                    "No preferred VPN is saved yet. Try \"set my default VPN to ...\".",
                ),
                autoDismiss = false,
            )
        } else {
            ActionResult.Success(
                loc("VPN پیش‌فرض تو ${apps.labelOf(preferred)} است.", "Your preferred VPN is ${apps.labelOf(preferred)}."),
                detail = loc(
                    "اندروید اجازه نمی‌دهد برنامه‌ای VPN را بدون تأیید سیستم وصل کند.",
                    "Android does not let an app connect a VPN without system confirmation.",
                ),
            )
        }
    }

    fun openPreferredApp(configured: String?, lang: Lang): ActionResult {
        val preferred = preferredPackage(configured)
            ?: return ActionResult.Failure(
                loc(
                    "اول بگو کدام برنامه VPN را استفاده می‌کنی.",
                    "First tell me which VPN app you use.",
                ),
            )
        val label = apps.labelOf(preferred)
        val launch = context.packageManager.getLaunchIntentForPackage(preferred)
            ?: return ActionResult.Failure(loc("$label صفحه اصلی ندارد.", "$label has no launch screen."))
        return try {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            ActionResult.Success(
                loc(
                    "$label باز شد. اتصال را از داخل خودش تأیید کن.",
                    "$label opened. Confirm the connection inside it.",
                ),
                autoDismiss = false,
            )
        } catch (error: Exception) {
            ActionResult.Failure(loc("$label باز نشد.", "$label did not open."))
        }
    }

    fun automationReady(): Boolean = HyooAccessibilityService.instance != null

    companion object {
        const val ACTION_VPN_SERVICE = "android.net.VpnService"
    }
}
