package com.hyoo.assistant.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.catalog.AppCatalog
import com.hyoo.assistant.nlp.PersianNormalizer

/** Launching apps, deep links and app-management screens. */
class AppController(private val context: Context) {

    private val packageManager: PackageManager get() = context.packageManager

    data class AppInfo(val packageName: String, val label: String)

    fun installedApps(): List<AppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .map { AppInfo(it.packageName, packageManager.getApplicationLabel(it).toString()) }
            .sortedBy { it.label.lowercase() }
    }

    fun resolve(spec: CommandSpec, lang: Lang): AppInfo? {
        for (candidate in spec.appPackageCandidates) {
            if (isInstalled(candidate)) {
                return AppInfo(candidate, labelOf(candidate))
            }
        }
        val query = spec.appLabel?.get(lang) ?: return null
        return findByName(query)
    }

    data class AppMatch(val info: AppInfo, val score: Int)

    private companion object {
        /** Label, package or keyword matches; token guesses score lower. */
        const val STRONG_MATCH = 72
        const val CACHE_TTL_MS = 5 * 60_000L
    }

    private var cachedApps: List<AppInfo> = emptyList()
    private var cachedAt = 0L

    private fun appCache(): List<AppInfo> {
        val now = System.currentTimeMillis()
        if (cachedApps.isEmpty() || now - cachedAt > CACHE_TTL_MS) {
            cachedApps = installedApps()
            cachedAt = now
        }
        return cachedApps
    }

    /** Re-reads the installed app list; returns how many apps are indexed. */
    fun refresh(): Int {
        cachedApps = installedApps()
        cachedAt = System.currentTimeMillis()
        return cachedApps.size
    }

    fun invalidateCache() {
        cachedApps = emptyList()
        cachedAt = 0L
    }

    /**
     * Intelligent application search used by every app-facing command.
     *
     * It understands Persian and English names, partial and spoken forms,
     * common abbreviations, transliterations (آرمان → Arman) and a handful of
     * category words such as "VPN" or "مرورگر". Results are ranked so ambiguous
     * requests can be offered back to the user.
     */
    fun search(query: String, limit: Int = 6): List<AppInfo> {
        // Scores at or above this are label/package matches, not token guesses.
        val normalized = PersianNormalizer.normalize(query)
        if (normalized.isBlank()) return emptyList()
        val cleaned = normalized
            // Spoken Persian for VPN, folded so "آرمان وی‌پی‌ان" finds "Arman VPN".
            .replace("وی پی ان", "vpn")
            .replace("ویپیان", "vpn")
            .split(' ')
            .filter { it.isNotBlank() && it !in appNoise }
            .joinToString(" ")
            .ifBlank { normalized }
        val direct = rankInstalled(cleaned, limit)
        // An exact or near-exact label match is already the answer.
        if (direct.any { it.score >= STRONG_MATCH }) return direct.toApps(limit)
        // A Persian name spelled differently from the installed label: try the
        // English app name from the catalog (آفیس → Microsoft Office).
        val english = englishNames(cleaned)
            .flatMap { name -> rankInstalled(PersianNormalizer.normalize(name), limit) }
            .sortedByDescending { it.score }
        if (english.isNotEmpty()) return english.toApps(limit)
        // Weak direct hits still beat guessing from the whole installed list.
        if (direct.isNotEmpty()) return direct.toApps(limit)
        // Still nothing: offer the closest installed names instead of a bare
        // "not found", so the user can pick the app they meant.
        return similarInstalled(cleaned, limit)
    }

    private fun List<AppMatch>.toApps(limit: Int): List<AppInfo> =
        distinctBy { it.info.packageName }.take(limit).map { it.info }

    private fun rankInstalled(query: String, limit: Int): List<AppMatch> {
        val transliterated = PersianNormalizer.latinize(query)
        val keywordHints = expandKeywords(query)
        return appCache()
            .map { app -> AppMatch(app, scoreApp(app, query, transliterated, keywordHints)) }
            .filter { it.score >= 55 }
            .sortedByDescending { it.score }
            .distinctBy { it.info.packageName }
            .take(limit)
    }

    private val persianEnglishNames: Map<String, String> by lazy {
        buildMap {
            AppCatalog.namePairs().forEach { (fa, en) ->
                val key = PersianNormalizer.normalize(fa)
                if (key.isNotBlank()) putIfAbsent(key, en)
            }
        }
    }

    /**
     * English names a Persian query could stand for.
     *
     * Every word is translated on its own and unknown words are dropped, so
     * "واتساپ بیزینس" still reaches WhatsApp instead of failing as a phrase.
     * Near-miss Persian spellings (تلگرم, اینستگرام) are accepted too.
     */
    private fun englishNames(query: String): List<String> {
        persianEnglishNames[query]?.let { return listOf(it) }
        val tokens = query.split(' ').filter { it.isNotBlank() }
        val translated = tokens.mapNotNull { token -> catalogName(token) }
        if (translated.isEmpty()) return emptyList()
        return buildList {
            add(translated.distinct().joinToString(" "))
            addAll(translated)
        }.filter { it.isNotBlank() }.distinct()
    }

    /** The English app name for one Persian word, exact or one spelling away. */
    private fun catalogName(token: String): String? {
        persianEnglishNames[token]?.let { return it }
        if (token.length < 3) return null
        var best: String? = null
        var bestDistance = 3
        for ((fa, en) in persianEnglishNames) {
            if (fa.length !in token.length - 2..token.length + 2) continue
            val distance = PersianNormalizer.levenshtein(fa, token, 2)
            if (distance < bestDistance) {
                bestDistance = distance
                best = en
            }
        }
        return best
    }

    private fun similarInstalled(query: String, limit: Int): List<AppInfo> {
        if (query.length < 2) return emptyList()
        val wanted = PersianNormalizer.latinize(query)
        if (wanted.length < 2) return emptyList()
        return appCache()
            .mapNotNull { app ->
                val label = PersianNormalizer.normalize(app.label)
                val letters = PersianNormalizer.latinize(label)
                val tokens = label.split(' ')
                    .map { PersianNormalizer.latinize(it) }
                    .filter { it.length >= 2 }
                val score = when {
                    label.startsWith(query) || query.startsWith(label) -> 62
                    tokens.any { it.startsWith(wanted) || wanted.startsWith(it) } -> 58
                    wanted.length >= 3 && letters.isNotEmpty() &&
                        PersianNormalizer.levenshtein(letters, wanted, 3) <= 3 -> 56
                    else -> 0
                }
                if (score == 0) null else app to score
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.packageName }
            .take(limit)
    }

    /** Apps that look like VPN clients, used by the VPN commands. */
    fun vpnLike(): List<AppInfo> = appCache().filter { app ->
        val haystack = PersianNormalizer.normalize(app.label + " " + app.packageName)
        vpnWords.any { haystack.contains(it) }
    }

    fun findByName(query: String): AppInfo? = search(query, 1).firstOrNull()

    private fun scoreApp(
        app: AppInfo,
        query: String,
        transliterated: String,
        keywordHints: List<String>,
    ): Int {
        val label = PersianNormalizer.normalize(app.label)
        val packageName = PersianNormalizer.normalize(app.packageName)
        val labelLetters = label.replace(" ", "")
        val packageLetters = packageName.replace(".", "")
        if (label == query) return 100
        if (label.startsWith(query)) return 95
        if (label.contains(query)) return 88
        if (query.length >= 3 && labelLetters.contains(transliterated) && transliterated.length >= 3) return 86
        if (query.length >= 3 && labelLetters.contains(query.replace(" ", ""))) return 84
        if (packageName.contains(query.replace(" ", ""))) return 80
        if (keywordHints.isNotEmpty() && keywordHints.any { label.contains(it) || packageName.contains(it) }) return 78
        val queryTokens = query.split(' ').filter { it.length >= 2 }
        if (queryTokens.isNotEmpty()) {
            val hits = queryTokens.count { token ->
                label.contains(token) || packageLetters.contains(token) ||
                    PersianNormalizer.tokenEquals(label.substringBefore(' '), token)
            }
            if (hits == queryTokens.size) return 72
            if (hits > 0) return 60
        }
        if (query.length >= 4 && label.length >= 4 &&
            PersianNormalizer.levenshtein(labelLetters, query.replace(" ", ""), 2) <= 2
        ) {
            return 58
        }
        return 0
    }

    private fun expandKeywords(query: String): List<String> {
        val results = mutableListOf<String>()
        for ((key, words) in keywordGroups) {
            if (query.contains(key) || words.any { query.contains(it) }) {
                results += words
            }
        }
        return results.distinct()
    }

    private val appNoise = setOf(
        "برنامه", "اپلیکیشن", "اپ", "app", "application", "رو", "را", "باز", "کن", "بازکن",
        "اجرا", "open", "launch", "start", "the", "my", "please", "که", "برای", "استفاده",
        "میکنم", "می‌کنم", "می کنم", "روی", "گوشی", "نصب", "شده", "دنبال", "بگرد", "پیدا",
    )

    private val vpnWords = listOf(
        "vpn", "v2ray", "tunnel", "proxy", "shadowsocks", "wireguard", "hiddify", "outline",
        "openvpn", "arman", "psiphon", "expressvpn", "nordvpn", "surfshark", "windscribe",
    )

    private val keywordGroups = mapOf(
        "vpn" to vpnWords,
        "messenger" to listOf("messenger", "chat", "telegram", "whatsapp", "eitaa", "rubika", "bale", "soroush", "signal"),
        "پیام‌رسان" to listOf("messenger", "chat", "telegram", "whatsapp", "eitaa", "rubika"),
        "browser" to listOf("browser", "chrome", "firefox", "opera", "brave", "edge"),
        "مرورگر" to listOf("browser", "chrome", "firefox", "opera", "brave", "edge"),
        "music" to listOf("music", "spotify", "player", "soundcloud"),
        "موسیقی" to listOf("music", "spotify", "player"),
        "camera" to listOf("camera", "دوربین"),
        "دوربین" to listOf("camera", "دوربین"),
        "gallery" to listOf("gallery", "photos", "گالری"),
        "گالری" to listOf("gallery", "photos"),
        "maps" to listOf("maps", "waze", "balad", "نقشه"),
        "نقشه" to listOf("maps", "waze", "balad"),
    )

    fun isInstalled(packageName: String): Boolean = try {
        packageManager.getApplicationInfo(packageName, 0)
        true
    } catch (error: PackageManager.NameNotFoundException) {
        false
    }

    fun labelOf(packageName: String): String = try {
        val info = packageManager.getApplicationInfo(packageName, 0)
        packageManager.getApplicationLabel(info).toString()
    } catch (error: PackageManager.NameNotFoundException) {
        packageName
    }

    fun openApp(info: AppInfo): ActionResult {
        val launch = packageManager.getLaunchIntentForPackage(info.packageName)
            ?: return storeFallback(info)
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            context.startActivity(launch)
            ActionResult.Success(loc("${info.label} باز شد.", "${info.label} opened."), autoDismiss = true)
        } catch (error: Exception) {
            ActionResult.Failure(loc("${info.label} باز نشد.", "Couldn't open ${info.label}."))
        }
    }

    private fun storeFallback(info: AppInfo): ActionResult {
        val opened = openStorePage(info.packageName)
        return if (opened) {
            ActionResult.Success(
                loc("${info.label} نصب نیست؛ صفحه استور را باز کردم.", "${info.label} isn't installed; opened its store page."),
            )
        } else {
            ActionResult.Failure(loc("${info.label} پیدا نشد.", "${info.label} wasn't found."))
        }
    }

    fun openAppInfo(packageName: String): ActionResult = launch(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
        loc("اطلاعات برنامه باز شد.", "App info opened."),
    )

    fun openAppNotifications(packageName: String): ActionResult = launch(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
        loc("تنظیمات اعلان برنامه باز شد.", "App notification settings opened."),
    )

    fun openAppStorage(packageName: String): ActionResult = launch(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
        loc(
            "اطلاعات برنامه باز شد؛ مصرف حافظه در همان صفحه است.",
            "Opened app info; storage usage is listed there.",
        ),
    )

    fun openAppPermissions(packageName: String): ActionResult = launch(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
        loc("صفحه دسترسی‌های برنامه باز شد.", "Opened the app permission screen."),
    )

    fun uninstall(packageName: String, label: String): ActionResult = launch(
        Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")),
        loc("درخواست حذف $label نمایش داده شد؛ تأییدش کن.", "Showed the uninstall request for $label; please confirm."),
    )

    fun openStorePage(packageName: String): Boolean {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(market)
            true
        } catch (error: Exception) {
            try {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=$packageName"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                true
            } catch (second: Exception) {
                false
            }
        }
    }

    fun forceStop(packageName: String, label: String): ActionResult {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val stopped = try {
            activityManager.killBackgroundProcesses(packageName)
            true
        } catch (error: Exception) {
            false
        }
        return if (stopped) {
            ActionResult.Success(
                loc(
                    "درخواست بستن $label ارسال شد. اگر برنامه دوباره باز شد، از صفحه اطلاعاتش «توقف اجباری» را بزن.",
                    "Asked Android to stop $label. If it restarts, use Force stop on its info screen.",
                ),
            )
        } else {
            openAppInfo(packageName)
        }
    }

    fun openScreen(spec: CommandSpec, query: String?): ActionResult {
        val uriTemplate = spec.intentUri
            ?: return ActionResult.Unsupported(loc("این صفحه در دسترس نیست.", "That screen isn't available."))
        val hasPlaceholder = uriTemplate.contains("{query}") || uriTemplate.contains("{phone}")
        if (hasPlaceholder && query.isNullOrBlank()) {
            return ActionResult.Failure(loc("چه چیزی را جستجو کنم؟", "What should I search for?"))
        }
        val uri = uriTemplate
            .replace("{query}", Uri.encode(query ?: ""))
            .replace("{phone}", query?.filter { it.isDigit() } ?: "")
        val intent = Intent(spec.intentAction ?: Intent.ACTION_VIEW, Uri.parse(uri))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        spec.intentPackage?.let { intent.setPackage(it) }
        return try {
            context.startActivity(intent)
            ActionResult.Success(
                loc("${spec.title.fa} باز شد.", "${spec.title.en} opened."),
            )
        } catch (error: Exception) {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(webIntent)
                ActionResult.Success(
                    loc("در مرورگر باز شد.", "Opened in the browser."),
                )
            } catch (second: Exception) {
                ActionResult.Failure(
                    loc("برنامه مربوط نصب نیست.", "The app for that screen isn't installed."),
                )
            }
        }
    }

    fun openMusicApp(): ActionResult {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_APP_MUSIC)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            ActionResult.Success(loc("پخش‌کننده موسیقی باز شد.", "Music player opened."))
        } catch (error: Exception) {
            openStorePage("com.spotify.music")
            ActionResult.Success(loc("پخش‌کننده‌ای پیدا نشد؛ استور را باز کردم.", "No music player found; opened the store."))
        }
    }

    private fun launch(intent: Intent, message: com.hyoo.assistant.domain.model.Loc): ActionResult = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ActionResult.Success(message)
    } catch (error: Exception) {
        ActionResult.Failure(loc("صفحه مربوط باز نشد.", "Couldn't open that screen."))
    }
}
