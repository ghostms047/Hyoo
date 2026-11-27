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

    fun findByName(query: String): AppInfo? {
        val normalized = PersianNormalizer.normalize(query)
        if (normalized.isBlank()) return null
        val apps = installedApps()
        return apps.firstOrNull { PersianNormalizer.normalize(it.label) == normalized }
            ?: apps.firstOrNull {
                val label = PersianNormalizer.normalize(it.label)
                label.startsWith(normalized) || normalized.startsWith(label) ||
                    (label.length >= 3 && normalized.length >= 3 &&
                        (label.contains(normalized) || normalized.contains(label)))
            }
    }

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
