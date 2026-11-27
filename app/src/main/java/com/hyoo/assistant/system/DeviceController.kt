package com.hyoo.assistant.system

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Feature
import com.hyoo.assistant.domain.model.RingerMode
import com.hyoo.assistant.domain.model.State
import com.hyoo.assistant.domain.model.VolumeStream
import com.hyoo.assistant.domain.model.loc

/**
 * Real device control. Where Android forbids direct changes (Wi-Fi on Android
 * 10+, airplane mode, NFC, hotspot, mobile data) Hyoo opens the exact system
 * panel instead of pretending the change happened.
 */
class DeviceController(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Volatile
    private var torchEnabled = false

    fun setFeature(feature: Feature, state: State): ActionResult {
        val desiredOn = when (state) {
            State.ON -> true
            State.OFF -> false
            State.TOGGLE -> !isOn(feature)
        }
        return when (feature) {
            Feature.WIFI -> setWifi(desiredOn)
            Feature.BLUETOOTH -> setBluetooth(desiredOn)
            Feature.FLASHLIGHT -> setTorch(desiredOn)
            Feature.DND -> setDnd(desiredOn)
            Feature.AUTO_ROTATE -> setRotation(desiredOn)
            Feature.AUTO_BRIGHTNESS -> setAutoBrightness(desiredOn)
            Feature.AIRPLANE -> openWithExplanation(
                "android.settings.AIRPLANE_MODE_SETTINGS",
                loc("اندروید اجازه تغییر مستقیم حالت پرواز را به برنامه‌ها نمی‌دهد؛ تنظیماتش را باز کردم.", "Android doesn't let apps toggle airplane mode; opened its settings."),
            )
            Feature.MOBILE_DATA -> openWithExplanation(
                "android.settings.DATA_USAGE_SETTINGS",
                loc("دیتای موبایل فقط از تنظیمات سیستم قابل تغییر است؛ آن را باز کردم.", "Mobile data can only be changed in system settings; opened it."),
            )
            Feature.HOTSPOT -> openWithExplanation(
                "android.settings.WIRELESS_SETTINGS",
                loc("هات‌اسپات نیاز به دسترسی سیستمی دارد؛ تنظیمات شبکه را باز کردم.", "Hotspot needs system privileges; opened network settings."),
            )
            Feature.NFC -> openWithExplanation(
                "android.settings.NFC_SETTINGS",
                loc("NFC را فقط کاربر می‌تواند تغییر دهد؛ تنظیماتش را باز کردم.", "NFC can only be changed by you; opened its settings."),
            )
            Feature.LOCATION -> openWithExplanation(
                "android.settings.LOCATION_SOURCE_SETTINGS",
                loc("موقعیت مکانی از اندروید ۱۰ فقط دستی تغییر می‌کند؛ تنظیماتش را باز کردم.", "Location must be changed manually since Android 10; opened its settings."),
            )
            Feature.BATTERY_SAVER -> openWithExplanation(
                "android.settings.BATTERY_SAVER_SETTINGS",
                loc("ذخیره باتری فقط از تنظیمات سیستم قابل تغییر است؛ آن را باز کردم.", "Battery saver can only be changed in system settings; opened it."),
            )
            Feature.DARK_MODE -> openWithExplanation(
                "android.settings.DISPLAY_SETTINGS",
                loc("حالت تاریک سیستم نیاز به دسترسی ویژه دارد؛ تنظیمات نمایش را باز کردم.", "System dark mode needs a privileged permission; opened display settings."),
            )
        }
    }

    private fun isOn(feature: Feature): Boolean = when (feature) {
        Feature.WIFI -> {
            @Suppress("DEPRECATION")
            (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
        }
        Feature.BLUETOOTH -> bluetoothAdapter()?.isEnabled == true
        Feature.FLASHLIGHT -> torchEnabled
        Feature.DND -> notificationManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        else -> false
    }

    private fun setWifi(enable: Boolean): ActionResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            val ok = (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager)
                .setWifiEnabled(enable)
            if (ok) {
                return ActionResult.Success(
                    loc(
                        if (enable) "وای‌فای روشن شد." else "وای‌فای خاموش شد.",
                        if (enable) "Wi-Fi turned on." else "Wi-Fi turned off.",
                    ),
                )
            }
        }
        launchSystemAction(Intent("android.settings.panel.action.INTERNET_CONNECTIVITY"))
        return ActionResult.Success(
            loc(
                "پنل وای‌فای باز شد. اندروید ۱۰ به بعد تغییر مستقیم را به برنامه‌ها نمی‌دهد، پس با یک لمس تأیید کن.",
                "Opened the Wi-Fi panel. Android 10+ doesn't let apps switch Wi-Fi directly, so confirm with one tap.",
            ),
            detail = loc("میکروفون و دوربین در این کار نقشی ندارند.", "The microphone and camera play no part in this action."),
            autoDismiss = false,
        )
    }

    private fun bluetoothAdapter(): BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private fun setBluetooth(enable: Boolean): ActionResult {
        val adapter = bluetoothAdapter()
            ?: return ActionResult.Unsupported(loc("این دستگاه بلوتوث ندارد.", "This device has no Bluetooth."))
        return try {
            if (enable) {
                if (!adapter.isEnabled) {
                    context.startActivity(
                        Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                    return ActionResult.Success(
                        loc("درخواست روشن کردن بلوتوث نمایش داده شد؛ تأییدش کن.", "Showed the Bluetooth request; please confirm."),
                    )
                }
                ActionResult.Success(loc("بلوتوث روشن است.", "Bluetooth is already on."))
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                    ActionResult.Success(
                        loc(
                            "تنظیمات بلوتوث باز شد؛ خاموش کردنش را از همان‌جا تأیید کن.",
                            "Opened Bluetooth settings; switch it off there.",
                        ),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    val ok = adapter.disable()
                    if (ok) {
                        ActionResult.Success(loc("بلوتوث خاموش شد.", "Bluetooth turned off."))
                    } else {
                        openWithExplanation(
                            "android.settings.BLUETOOTH_SETTINGS",
                            loc("بلوتوث خاموش نشد؛ تنظیماتش را باز کردم.", "Couldn't turn Bluetooth off; opened its settings."),
                        )
                    }
                }
            }
        } catch (security: SecurityException) {
            openWithExplanation(
                "android.settings.BLUETOOTH_SETTINGS",
                loc("برای تغییر بلوتوث اجازه لازم است؛ تنظیماتش را باز کردم.", "Bluetooth needs permission; opened its settings."),
            )
        }
    }

    private fun cameraManager(): CameraManager =
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private fun setTorch(enable: Boolean): ActionResult {
        return try {
            val manager = cameraManager()
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ActionResult.Unsupported(loc("این دستگاه چراغ قوه ندارد.", "This device has no flashlight."))
            manager.setTorchMode(cameraId, enable)
            torchEnabled = enable
            ActionResult.Success(
                loc(
                    if (enable) "چراغ قوه روشن شد." else "چراغ قوه خاموش شد.",
                    if (enable) "Flashlight on." else "Flashlight off.",
                ),
            )
        } catch (error: Exception) {
            ActionResult.Failure(loc("چراغ قوه در دسترس نیست: ${error.message}", "Flashlight unavailable: ${error.message}"))
        }
    }

    private fun setDnd(enable: Boolean): ActionResult {
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            return ActionResult.NeedsPermission(
                Capability.DND_ACCESS,
                loc("برای حالت مزاحم نشوید به دسترسی آن نیاز دارم.", "I need Do Not Disturb access for that."),
            )
        }
        val filter = if (enable) {
            NotificationManager.INTERRUPTION_FILTER_NONE
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        notificationManager.setInterruptionFilter(filter)
        return ActionResult.Success(
            loc(
                if (enable) "حالت مزاحم نشوید روشن شد." else "حالت مزاحم نشوید خاموش شد.",
                if (enable) "Do Not Disturb is on." else "Do Not Disturb is off.",
            ),
        )
    }

    private fun setRotation(enable: Boolean): ActionResult {
        if (!Settings.System.canWrite(context)) {
            return ActionResult.NeedsPermission(
                Capability.WRITE_SETTINGS,
                loc("برای چرخش صفحه به اجازه تغییر تنظیمات نیاز دارم.", "I need permission to modify system settings for rotation."),
            )
        }
        val ok = Settings.System.putInt(
            context.contentResolver,
            Settings.System.ACCELEROMETER_ROTATION,
            if (enable) 1 else 0,
        )
        return if (ok) {
            ActionResult.Success(
                loc(
                    if (enable) "چرخش خودکار روشن شد." else "چرخش خودکار خاموش شد.",
                    if (enable) "Auto-rotate on." else "Auto-rotate off.",
                ),
            )
        } else {
            ActionResult.Failure(loc("تنظیم چرخش انجام نشد.", "Changing rotation failed."))
        }
    }

    private fun setAutoBrightness(enable: Boolean): ActionResult {
        if (!Settings.System.canWrite(context)) {
            return ActionResult.NeedsPermission(
                Capability.WRITE_SETTINGS,
                loc("برای روشنایی خودکار به اجازه تغییر تنظیمات نیاز دارم.", "I need permission to modify system settings for adaptive brightness."),
            )
        }
        val mode = if (enable) {
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        } else {
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        }
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, mode)
        return ActionResult.Success(
            loc(
                if (enable) "روشنایی خودکار روشن شد." else "روشنایی خودکار خاموش شد.",
                if (enable) "Adaptive brightness on." else "Adaptive brightness off.",
            ),
        )
    }

    fun setBrightness(percent: Int, step: Int? = null): ActionResult {
        if (!Settings.System.canWrite(context)) {
            return ActionResult.NeedsPermission(
                Capability.WRITE_SETTINGS,
                loc("برای تغییر روشنایی به اجازه تغییر تنظیمات نیاز دارم.", "I need permission to modify system settings for brightness."),
            )
        }
        val target = when {
            step != null && step >= 100 -> 100
            step != null -> currentBrightnessPercent() + step
            else -> percent
        }.coerceIn(0, 100)
        val raw = target * 255 / 100
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
        val ok = Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, raw)
        return if (ok) {
            ActionResult.Success(
                loc("روشنایی روی $target درصد تنظیم شد.", "Brightness set to $target%."),
            )
        } else {
            ActionResult.Failure(loc("تنظیم روشنایی انجام نشد.", "Changing brightness failed."))
        }
    }

    fun currentBrightnessPercent(): Int {
        val raw = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        return (raw * 100 / 255).coerceIn(0, 100)
    }

    private fun audioStream(stream: VolumeStream): Int = when (stream) {
        VolumeStream.MUSIC -> AudioManager.STREAM_MUSIC
        VolumeStream.RING -> AudioManager.STREAM_RING
        VolumeStream.ALARM -> AudioManager.STREAM_ALARM
        VolumeStream.NOTIFICATION -> AudioManager.STREAM_NOTIFICATION
        VolumeStream.CALL -> AudioManager.STREAM_VOICE_CALL
        VolumeStream.SYSTEM -> AudioManager.STREAM_SYSTEM
    }

    private fun streamName(stream: VolumeStream): Pair<String, String> = when (stream) {
        VolumeStream.MUSIC -> "صدای رسانه" to "media volume"
        VolumeStream.RING -> "صدای زنگ" to "ringtone volume"
        VolumeStream.ALARM -> "صدای آلارم" to "alarm volume"
        VolumeStream.NOTIFICATION -> "صدای اعلان" to "notification volume"
        VolumeStream.CALL -> "صدای تماس" to "call volume"
        VolumeStream.SYSTEM -> "صدای سیستم" to "system volume"
    }

    fun setVolume(stream: VolumeStream, percent: Int): ActionResult {
        val audioStream = audioStream(stream)
        val max = audioManager.getStreamMaxVolume(audioStream).coerceAtLeast(1)
        val index = (percent.coerceIn(0, 100) * max / 100).coerceIn(0, max)
        return try {
            audioManager.setStreamVolume(audioStream, index, AudioManager.FLAG_SHOW_UI)
            val (fa, en) = streamName(stream)
            ActionResult.Success(
                loc("$fa روی $percent درصد تنظیم شد.", "$en set to $percent%."),
            )
        } catch (security: SecurityException) {
            ActionResult.Failure(loc("تغییر صدا مجاز نیست.", "Changing volume isn't allowed."))
        }
    }

    fun adjustVolume(stream: VolumeStream, direction: Int): ActionResult {
        val audioStream = audioStream(stream)
        val max = audioManager.getStreamMaxVolume(audioStream)
        val current = audioManager.getStreamVolume(audioStream)
        val target = (current + direction).coerceIn(0, max)
        audioManager.setStreamVolume(audioStream, target, AudioManager.FLAG_SHOW_UI)
        val percent = if (max == 0) 0 else target * 100 / max
        val (fa, en) = streamName(stream)
        return ActionResult.Success(
            loc("$fa روی $percent درصد است.", "$en is at $percent%."),
        )
    }

    fun setRingerMode(mode: RingerMode): ActionResult {
        if (mode == RingerMode.SILENT && !notificationManager.isNotificationPolicyAccessGranted) {
            return ActionResult.NeedsPermission(
                Capability.DND_ACCESS,
                loc("برای حالت بی‌صدا به دسترسی مزاحم نشوید نیاز دارم.", "I need Do Not Disturb access for silent mode."),
            )
        }
        if (mode == RingerMode.SILENT) {
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
            return ActionResult.Success(loc("گوشی بی‌صدا شد.", "Phone is on silent."))
        }
        val androidMode = if (mode == RingerMode.VIBRATE) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
        return try {
            audioManager.ringerMode = androidMode
            ActionResult.Success(
                loc(
                    if (mode == RingerMode.VIBRATE) "گوشی روی لرزش است." else "زنگ گوشی روشن شد.",
                    if (mode == RingerMode.VIBRATE) "Phone is on vibrate." else "Ringer is on.",
                ),
            )
        } catch (security: SecurityException) {
            ActionResult.Failure(loc("تغییر حالت زنگ مجاز نیست.", "Changing ringer mode isn't allowed."))
        }
    }

    fun setScreenTimeout(seconds: Int): ActionResult {
        if (!Settings.System.canWrite(context)) {
            return ActionResult.NeedsPermission(
                Capability.WRITE_SETTINGS,
                loc("برای زمان خاموشی صفحه به اجازه تنظیمات نیاز دارم.", "I need system-settings permission for screen timeout."),
            )
        }
        val millis = if (seconds <= 0) Int.MAX_VALUE else seconds * 1000
        val ok = Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, millis)
        return if (ok) {
            val text = when {
                seconds >= 3600 -> "${seconds / 3600} ساعت"
                seconds >= 60 -> "${seconds / 60} دقیقه"
                seconds <= 0 -> "هرگز"
                else -> "$seconds ثانیه"
            }
            ActionResult.Success(loc("خاموشی صفحه روی $text تنظیم شد.", "Screen timeout set."))
        } else {
            ActionResult.Failure(loc("تغییر زمان خاموشی انجام نشد.", "Changing screen timeout failed."))
        }
    }

    fun dndActive(): Boolean =
        notificationManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL

    fun brightnessPercent(): Int = currentBrightnessPercent()

    fun volumePercent(stream: VolumeStream = VolumeStream.MUSIC): Int {
        val audioStream = audioStream(stream)
        val max = audioManager.getStreamMaxVolume(audioStream).coerceAtLeast(1)
        return audioManager.getStreamVolume(audioStream) * 100 / max
    }

    fun ringerMode(): RingerMode = when (audioManager.ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> RingerMode.SILENT
        AudioManager.RINGER_MODE_VIBRATE -> RingerMode.VIBRATE
        else -> RingerMode.NORMAL
    }

    private fun openWithExplanation(action: String, message: com.hyoo.assistant.domain.model.Loc): ActionResult {
        val launched = launchSystemAction(Intent(action))
        return if (launched) {
            ActionResult.Success(message, autoDismiss = false)
        } else {
            ActionResult.Unsupported(message)
        }
    }

    private fun launchSystemAction(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (error: Exception) {
        false
    }
}
