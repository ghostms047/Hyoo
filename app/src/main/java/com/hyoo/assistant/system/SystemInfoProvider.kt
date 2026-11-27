package com.hyoo.assistant.system

import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import com.hyoo.assistant.BuildConfig
import com.hyoo.assistant.domain.model.InfoKey
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.Loc
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

/** Answers about the device, read straight from Android system services. */
class SystemInfoProvider(
    private val context: Context,
    private val permissions: PermissionManager,
    private val device: DeviceController,
    private val apps: AppController,
    private val files: FilesController,
) {

    fun answer(key: InfoKey, lang: Lang): Loc = when (key) {
        InfoKey.TIME -> {
            val text = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
            Loc("ساعت $text است.", "It's $text.")
        }
        InfoKey.DATE -> {
            val text = DateFormat.getDateInstance(DateFormat.FULL).format(Date())
            Loc("امروز $text است.", "Today is $text.")
        }
        InfoKey.DAY -> {
            val text = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date())
            Loc("امروز $text است.", "Today is $text.")
        }
        InfoKey.BATTERY_PERCENT -> {
            val percent = batteryPercent()
            Loc("باتری روی $percent درصده.", "Battery is at $percent%.")
        }
        InfoKey.BATTERY_HEALTH -> {
            val status = batteryStatus(lang)
            val percent = batteryPercent()
            Loc("باتری $percent درصد است و $status.", "Battery is at $percent% and $status.")
        }
        InfoKey.BATTERY_TEMPERATURE -> {
            val temp = batteryTemperature()
            Loc("دمای باتری حدود $temp درجه سلسیوس است.", "Battery temperature is about $temp°C.")
        }
        InfoKey.BATTERY_CHARGING -> {
            val charging = isCharging()
            Loc(
                if (charging) "بله، گوشی در حال شارژ است." else "نه، گوشی در حال شارژ نیست.",
                if (charging) "Yes, the phone is charging." else "No, the phone isn't charging.",
            )
        }
        InfoKey.BATTERY_SAVER_STATUS -> {
            val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            Loc(
                if (power.isPowerSaveMode) "بله، ذخیره باتری روشن است." else "نه، ذخیره باتری خاموش است.",
                if (power.isPowerSaveMode) "Yes, battery saver is on." else "No, battery saver is off.",
            )
        }
        InfoKey.DEVICE_MODEL -> {
            val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            Loc("مدل دستگاه $model است.", "This device is a $model.")
        }
        InfoKey.ANDROID_VERSION -> Loc(
            "اندروید ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) است.",
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}).",
        )
        InfoKey.APP_VERSION -> Loc(
            "نسخه هیو ${BuildConfig.VERSION_NAME} است.",
            "Hyoo is version ${BuildConfig.VERSION_NAME}.",
        )
        InfoKey.UPTIME -> {
            val millis = SystemClock.elapsedRealtime()
            val hours = millis / 3_600_000
            val minutes = (millis % 3_600_000) / 60_000
            Loc(
                "گوشی $hours ساعت و $minutes دقیقه است که روشن است.",
                "The phone has been on for $hours hours and $minutes minutes.",
            )
        }
        InfoKey.RAM -> {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
            val totalGb = info.totalMem.toDouble() / (1024.0 * 1024 * 1024)
            val freeGb = info.availMem.toDouble() / (1024.0 * 1024 * 1024)
            Loc(
                String.format(Locale.US, "%.1f گیگابایت رم داری و %.1f گیگابایت آزاد است.", totalGb, freeGb),
                String.format(Locale.US, "You have %.1f GB of RAM, with %.1f GB free.", totalGb, freeGb),
            )
        }
        InfoKey.STORAGE -> Loc(files.storageSummary(Lang.FA), files.storageSummary(Lang.EN))
        InfoKey.CPU -> Loc(
            "پردازنده ${Build.SUPPORTED_ABIS.firstOrNull() ?: "نامشخص"} روی سخت‌افزار ${Build.HARDWARE}.",
            "Processor ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"} on ${Build.HARDWARE} hardware.",
        )
        InfoKey.SECURITY_PATCH -> Loc(
            "وصله امنیتی ${Build.VERSION.SECURITY_PATCH} است.",
            "The security patch level is ${Build.VERSION.SECURITY_PATCH}.",
        )
        InfoKey.BUILD_NUMBER -> Loc("شماره ساخت ${Build.DISPLAY} است.", "Build number is ${Build.DISPLAY}.")
        InfoKey.SCREEN -> screenInfo(lang)
        InfoKey.SYSTEM_LANGUAGE -> {
            val language = Locale.getDefault().displayLanguage
            Loc("زبان سیستم $language است.", "The system language is $language.")
        }
        InfoKey.TIMEZONE -> {
            val zone = TimeZone.getDefault()
            Loc("منطقه زمانی ${zone.id} است.", "The time zone is ${zone.id}.")
        }
        InfoKey.IP_ADDRESS -> {
            val ip = localIp()
            if (ip != null) {
                Loc("آی‌پی محلی $ip است.", "Your local IP is $ip.")
            } else {
                Loc("آی‌پی محلی را پیدا نکردم.", "I couldn't find a local IP address.")
            }
        }
        InfoKey.NETWORK -> networkStatus()
        InfoKey.WIFI_STATUS -> wifiStatus()
        InfoKey.BLUETOOTH_STATUS -> bluetoothStatus()
        InfoKey.DND_STATUS -> Loc(
            if (device.dndActive()) "بله، مزاحم نشوید روشن است." else "نه، مزاحم نشوید خاموش است.",
            if (device.dndActive()) "Yes, Do Not Disturb is on." else "No, Do Not Disturb is off.",
        )
        InfoKey.BRIGHTNESS -> {
            val percent = device.brightnessPercent()
            Loc("روشنایی صفحه $percent درصد است.", "Screen brightness is $percent%.")
        }
        InfoKey.VOLUME, InfoKey.VOLUME_STATUS -> {
            val percent = device.volumePercent()
            Loc("صدای رسانه $percent درصد است.", "Media volume is $percent%.")
        }
        InfoKey.LOCATION_STATUS -> {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val enabled = manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            Loc(
                if (enabled) "موقعیت مکانی روشن است." else "موقعیت مکانی خاموش است.",
                if (enabled) "Location is on." else "Location is off.",
            )
        }
        InfoKey.INSTALLED_APP_COUNT -> {
            val count = apps.installedApps().size
            Loc("$count برنامه روی گوشی نصب است.", "$count apps are installed.")
        }
    }

    private fun batteryPercent(): Int {
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }

    private fun batteryStatus(lang: Lang): String {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return if (charging) {
            if (lang == Lang.FA) "در حال شارژ" else "charging"
        } else {
            if (lang == Lang.FA) "در حال مصرف" else "discharging"
        }
    }

    private fun isCharging(): Boolean {
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return battery.isCharging
    }

    private fun batteryTemperature(): String {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return String.format(Locale.US, "%.1f", tenths / 10.0)
    }

    private fun screenInfo(lang: Lang): Loc {
        val metrics = context.resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.density.roundToLong()
        return Loc(
            "صفحه $width در $height پیکسل با تراکم ${density}x است.",
            "Your screen is $width × $height pixels.",
        )
    }

    private fun localIp(): String? = try {
        NetworkInterface.getNetworkInterfaces().toList()
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress
    } catch (error: Exception) {
        null
    }

    private fun networkStatus(): Loc {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork
        val capabilities = manager.getNetworkCapabilities(network)
        if (capabilities == null) {
            return Loc("در حال حاضر اینترنت نداری.", "You're offline right now.")
        }
        val type = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "وای‌فای" to "Wi-Fi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "دیتای موبایل" to "mobile data"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "اترنت" to "Ethernet"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN" to "VPN"
            else -> "شبکه" to "a network"
        }
        val online = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        return if (online) {
            Loc("به ${type.first} وصل هستی.", "You're connected via ${type.second}.")
        } else {
            Loc("اتصال ${type.first} اینترنت ندارد.", "The ${type.second} connection has no internet.")
        }
    }

    @Suppress("DEPRECATION")
    private fun wifiStatus(): Loc {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        if (!wifi.isWifiEnabled) return Loc("وای‌فای خاموش است.", "Wi-Fi is off.")
        val info = try {
            wifi.connectionInfo
        } catch (error: SecurityException) {
            null
        }
        val ssid = info?.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
        return if (ssid != null) {
            Loc("وای‌فای روشن است و به $ssid وصل هستی.", "Wi-Fi is on and connected to $ssid.")
        } else {
            Loc("وای‌فای روشن است.", "Wi-Fi is on.")
        }
    }

    private fun bluetoothStatus(): Loc {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            ?: return Loc("این دستگاه بلوتوث ندارد.", "This device has no Bluetooth.")
        val enabled = try {
            adapter.isEnabled
        } catch (error: SecurityException) {
            false
        }
        return Loc(
            if (enabled) "بلوتوث روشن است." else "بلوتوث خاموش است.",
            if (enabled) "Bluetooth is on." else "Bluetooth is off.",
        )
    }
}
