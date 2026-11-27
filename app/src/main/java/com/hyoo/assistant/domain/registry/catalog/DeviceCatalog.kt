package com.hyoo.assistant.domain.registry.catalog

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Feature
import com.hyoo.assistant.domain.model.InfoKey
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.SafetyLevel
import com.hyoo.assistant.domain.model.State
import com.hyoo.assistant.domain.model.VolumeStream
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.spec

/**
 * Device features, sound, display, battery and system information commands.
 */
object DeviceCatalog {

    private data class FeatureWords(
        val feature: Feature,
        val faNoun: String,
        val faTitle: String,
        val enNoun: String,
        val enTitle: String,
        val capabilities: Set<Capability> = emptySet(),
    )

    private val features = listOf(
        FeatureWords(
            Feature.WIFI,
            "وای فای|وایفای|وای-فای|wifi|wi-fi|وایرلس|اینترنت وای فای",
            "وای‌فای",
            "wifi|wi-fi|wireless|wifi network",
            "Wi-Fi",
        ),
        FeatureWords(
            Feature.BLUETOOTH,
            "بلوتوث|بلوتوس|بلوتوث گوشی|bluetooth|هندزفری",
            "بلوتوث",
            "bluetooth|bluetooth headset",
            "Bluetooth",
        ),
        FeatureWords(
            Feature.AIRPLANE,
            "حالت پرواز|ایرفلایت|پرواز|airplane|flight mode",
            "حالت پرواز",
            "airplane mode|flight mode|airplane",
            "Airplane mode",
        ),
        FeatureWords(
            Feature.MOBILE_DATA,
            "دیتا|دیتای موبایل|داده همراه|اینترنت همراه|ترافیک اینترنت|mobile data|cellular data",
            "دیتای موبایل",
            "mobile data|cellular data|mobile network|data",
            "Mobile data",
        ),
        FeatureWords(
            Feature.HOTSPOT,
            "هات اسپات|هات‌اسپات|هات‌ اسپات|hotspot|اشتراک اینترنت|شبکه اشتراکی",
            "هات‌اسپات",
            "hotspot|mobile hotspot|tethering",
            "Hotspot",
        ),
        FeatureWords(
            Feature.NFC,
            "nfc|ان اف سی|ان‌اف‌سی|نزدیک‌فیلد",
            "NFC",
            "nfc|near field communication",
            "NFC",
        ),
        FeatureWords(
            Feature.FLASHLIGHT,
            "چراغ قوه|چراغ‌قوه|فلاشر|فلش|تورچ|flashlight|torch",
            "چراغ قوه",
            "flashlight|torch|light",
            "Flashlight",
            setOf(Capability.FLASHLIGHT),
        ),
        FeatureWords(
            Feature.LOCATION,
            "موقعیت مکانی|مکانیاب|مکان‌یاب|جی پی اس|gps|لوکیشن|سرویس مکان",
            "موقعیت مکانی",
            "location|location services|gps|location access",
            "Location",
        ),
        FeatureWords(
            Feature.DND,
            "مزاحم نشوید|مزاحم‌نشوید|عدم مزاحمت|مزاحمت|dnd|do not disturb|حالت سکوت کامل",
            "حالت مزاحم نشوید",
            "do not disturb|dnd|disturb mode",
            "Do not disturb",
            setOf(Capability.DND_ACCESS),
        ),
        FeatureWords(
            Feature.BATTERY_SAVER,
            "ذخیره باتری|مصرف باتری|صرفه‌جویی باتری|battery saver|power saving",
            "حالت ذخیره باتری",
            "battery saver|power saving mode|battery saving",
            "Battery saver",
        ),
        FeatureWords(
            Feature.AUTO_ROTATE,
            "چرخش خودکار|چرخش صفحه|چرخش|auto rotate|screen rotation",
            "چرخش خودکار صفحه",
            "auto rotate|screen rotation|rotation lock",
            "Auto rotate",
            setOf(Capability.WRITE_SETTINGS),
        ),
        FeatureWords(
            Feature.AUTO_BRIGHTNESS,
            "روشنایی خودکار|نور خودکار|auto brightness|adaptive brightness",
            "روشنایی خودکار",
            "auto brightness|automatic brightness|adaptive brightness",
            "Auto brightness",
            setOf(Capability.WRITE_SETTINGS),
        ),
        FeatureWords(
            Feature.DARK_MODE,
            "حالت تاریک|تم تاریک|دارک مود|dark mode|dark theme|night mode",
            "حالت تاریک",
            "dark mode|dark theme|night mode",
            "Dark mode",
        ),
    )

    private val onFa = "روشن|روشنش|روشن کن|فعال|فعالش|وصل|بزن"
    private val offFa = "خاموش|خاموشش|خاموش کن|قطع|ببند|بستن|غیرفعال|بی‌صدا نکن"
    private val onEn = "on|enable|turn on|activate|switch on"
    private val offEn = "off|disable|turn off|deactivate|switch off"

    fun commands(): List<CommandSpec> = buildList {
        features.forEach { w ->
            add(
                spec("device.${w.feature.name.lowercase()}.on", CommandCategory.DEVICE, ActionKind.SET_FEATURE, "روشن کردن ${w.faTitle}", "Turn on ${w.enTitle}") {
                    fa("${w.faNoun} ; $onFa")
                    en("${w.enNoun} ; $onEn")
                    example(loc("${w.faTitle} رو روشن کن", "Turn on ${w.enTitle}"))
                    feature = w.feature
                    targetState = State.ON
                    safety = SafetyLevel.SAFE
                    w.capabilities.forEach { needs(it) }
                },
            )
            add(
                spec("device.${w.feature.name.lowercase()}.off", CommandCategory.DEVICE, ActionKind.SET_FEATURE, "خاموش کردن ${w.faTitle}", "Turn off ${w.enTitle}") {
                    fa("${w.faNoun} ; $offFa")
                    en("${w.enNoun} ; $offEn")
                    example(loc("${w.faTitle} رو خاموش کن", "Turn off ${w.enTitle}"))
                    feature = w.feature
                    targetState = State.OFF
                    safety = SafetyLevel.SAFE
                    w.capabilities.forEach { needs(it) }
                },
            )
            add(
                spec("device.${w.feature.name.lowercase()}.toggle", CommandCategory.DEVICE, ActionKind.SET_FEATURE, "تغییر وضعیت ${w.faTitle}", "Toggle ${w.enTitle}") {
                    fa("${w.faNoun} ; تغییر|تغییرش|سوییچ|toggle")
                    en("${w.enNoun} ; toggle|switch")
                    example(loc("وضعیت ${w.faTitle} رو تغییر بده", "Toggle ${w.enTitle}"))
                    feature = w.feature
                    targetState = State.TOGGLE
                    safety = SafetyLevel.SAFE
                    w.capabilities.forEach { needs(it) }
                },
            )
        }
        addBrightness(this)
        addVolume(this)
        addRinger(this)
        addScreenTimeout(this)
        addBattery(this)
        addSystemInfo(this)
        addNetwork(this)
        addTimeAndDate(this)
    }

    private fun addBrightness(out: MutableList<CommandSpec>) = with(out) {
        add(
            spec("device.brightness.up", CommandCategory.DEVICE, ActionKind.ADJUST_BRIGHTNESS, "زیاد کردن روشنایی", "Increase brightness") {
                fa("روشنایی|نور صفحه|نور|brightness ; زیاد|بالا|بیشتر|up|increase|raise")
                en("brightness|screen brightness|screen light ; up|increase|raise|higher")
                example(loc("روشنایی رو زیاد کن", "Increase the brightness"))
                needs(Capability.WRITE_SETTINGS)
                step = 10
            },
        )
        add(
            spec("device.brightness.down", CommandCategory.DEVICE, ActionKind.ADJUST_BRIGHTNESS, "کم کردن روشنایی", "Decrease brightness") {
                fa("روشنایی|نور صفحه|نور|brightness ; کم|پایین|کمتر|down|decrease|lower")
                en("brightness|screen brightness|screen light ; down|decrease|lower|reduce")
                example(loc("روشنایی صفحه رو کم کن", "Reduce the screen brightness"))
                needs(Capability.WRITE_SETTINGS)
                step = -10
            },
        )
        add(
            spec("device.brightness.set", CommandCategory.DEVICE, ActionKind.SET_BRIGHTNESS, "تنظیم روشنایی", "Set brightness") {
                fa("روشنایی|نور صفحه|نور|brightness ; نصف|درصد|تنظیم|بذار|کن|set|percent")
                en("brightness|screen brightness ; to|set|percent|at")
                forbidFa("زیاد", "کم", "بالا", "پایین")
                forbidEn("up", "down", "increase", "decrease")
                example(loc("روشنایی رو روی ۳۰ درصد بذار", "Set brightness to 30%"))
                requireParam(ParamType.PERCENT)
                needs(Capability.WRITE_SETTINGS)
            },
        )
        add(
            spec("device.brightness.auto", CommandCategory.DEVICE, ActionKind.SET_FEATURE, "روشن کردن روشنایی خودکار", "Turn on adaptive brightness") {
                fa("روشنایی خودکار|نور خودکار|adaptive brightness ; روشن|فعال|on|enable")
                en("auto brightness|adaptive brightness ; on|enable|turn on")
                example(loc("روشنایی خودکار رو روشن کن", "Turn on adaptive brightness"))
                feature = Feature.AUTO_BRIGHTNESS
                targetState = State.ON
                needs(Capability.WRITE_SETTINGS)
            },
        )
        add(
            spec("device.brightness.auto.off", CommandCategory.DEVICE, ActionKind.SET_FEATURE, "خاموش کردن روشنایی خودکار", "Turn off adaptive brightness") {
                fa("روشنایی خودکار|نور خودکار|adaptive brightness ; خاموش|غیرفعال|off|disable")
                en("auto brightness|adaptive brightness ; off|disable|turn off")
                example(loc("روشنایی خودکار رو خاموش کن", "Turn off adaptive brightness"))
                feature = Feature.AUTO_BRIGHTNESS
                targetState = State.OFF
                needs(Capability.WRITE_SETTINGS)
            },
        )
        add(
            spec("device.brightness.max", CommandCategory.DEVICE, ActionKind.SET_BRIGHTNESS, "حداکثر روشنایی", "Maximize brightness") {
                fa("روشنایی|نور ; حداکثر|آخر|تمام|max|maximum")
                en("brightness ; max|maximum|full|brightest")
                example(loc("روشنایی رو ببر روی حداکثر", "Set brightness to maximum"))
                needs(Capability.WRITE_SETTINGS)
                step = 100
            },
        )
    }

    private data class StreamWords(val stream: VolumeStream, val fa: String, val faTitle: String, val en: String, val enTitle: String)

    private val streams = listOf(
        StreamWords(VolumeStream.MUSIC, "صدای موسیقی|صدای رسانه|صدای پخش|موسیقی|media|music|صدای گوشی|صدا", "صدای رسانه", "media|music|media volume|volume", "media volume"),
        StreamWords(VolumeStream.RING, "صدای زنگ|زنگ گوشی|رینگتون|ringtone|ring", "صدای زنگ", "ringtone|ring volume|ringer|ring", "ringtone volume"),
        StreamWords(VolumeStream.ALARM, "صدای زنگ ساعت|صدای آلارم|آلارم|alarm", "صدای آلارم", "alarm volume|alarm|alarms", "alarm volume"),
        StreamWords(VolumeStream.NOTIFICATION, "صدای اعلان|صدای نوتیفیکیشن|نوتیفیکیشن|notification", "صدای اعلان", "notification volume|notifications|notification", "notification volume"),
        StreamWords(VolumeStream.CALL, "صدای تماس|صدای مکالمه|in-call|call volume", "صدای تماس", "call volume|in-call volume|in call", "call volume"),
        StreamWords(VolumeStream.SYSTEM, "صدای سیستم|سیستم|system", "صدای سیستم", "system volume|system sounds|system", "system volume"),
    )

    private fun addVolume(out: MutableList<CommandSpec>) = with(out) {
        streams.forEach { s ->
            val key = s.stream.name.lowercase()
            add(
                spec("volume.$key.up", CommandCategory.DEVICE, ActionKind.ADJUST_VOLUME, "زیاد کردن ${s.faTitle}", "Increase ${s.enTitle}") {
                    fa("${s.fa} ; زیاد|بالا|بیشتر|up|increase|raise")
                    en("${s.en} ; up|increase|raise|louder")
                    example(loc("${s.faTitle} رو زیاد کن", "Increase ${s.enTitle}"))
                    stream = s.stream
                    step = 1
                },
            )
            add(
                spec("volume.$key.down", CommandCategory.DEVICE, ActionKind.ADJUST_VOLUME, "کم کردن ${s.faTitle}", "Decrease ${s.enTitle}") {
                    fa("${s.fa} ; کم|پایین|کمتر|down|decrease|lower")
                    en("${s.en} ; down|decrease|lower|quieter")
                    example(loc("${s.faTitle} رو کم کن", "Decrease ${s.enTitle}"))
                    stream = s.stream
                    step = -1
                },
            )
            add(
                spec("volume.$key.mute", CommandCategory.DEVICE, ActionKind.SET_VOLUME, "بی‌صدا کردن ${s.faTitle}", "Mute ${s.enTitle}") {
                    fa("${s.fa} ; بی صدا|بی‌صدا|قطع صدا|خفه|صفر|mute|silence")
                    en("${s.en} ; mute|silence|off|zero")
                    example(loc("${s.faTitle} رو قطع کن", "Mute ${s.enTitle}"))
                    stream = s.stream
                    step = 0
                },
            )
            add(
                spec("volume.$key.set", CommandCategory.DEVICE, ActionKind.SET_VOLUME, "تنظیم ${s.faTitle}", "Set ${s.enTitle}") {
                    fa("${s.fa} ; نصف|درصد|تنظیم|بذار|سطح|set|percent|level")
                    en("${s.en} ; to|set|percent|level|at")
                    forbidFa("زیاد", "کم", "بالا", "پایین", "بی صدا")
                    forbidEn("up", "down", "increase", "decrease", "mute")
                    example(loc("${s.faTitle} رو روی ۴۰ درصد بذار", "Set ${s.enTitle} to 40%"))
                    requireParam(ParamType.PERCENT)
                    stream = s.stream
                },
            )
            add(
                spec("volume.$key.max", CommandCategory.DEVICE, ActionKind.SET_VOLUME, "حداکثر ${s.faTitle}", "Maximize ${s.enTitle}") {
                    fa("${s.fa} ; حداکثر|آخر|تمام|max|maximum|full")
                    en("${s.en} ; max|maximum|full|loudest")
                    example(loc("${s.faTitle} رو ببر روی حداکثر", "Set ${s.enTitle} to maximum"))
                    stream = s.stream
                    step = 100
                },
            )
        }
    }

    private fun addRinger(out: MutableList<CommandSpec>) = with(out) {
        add(
            spec("device.ringer.silent", CommandCategory.DEVICE, ActionKind.SET_RINGER_MODE, "حالت بی‌صدا", "Silent mode") {
                fa("گوشی|حالت ; بی صدا|بی‌صدا|سایلنت|سکوت|silent|mute")
                en("phone|ringer ; silent|silence|mute")
                example(loc("گوشی رو بی صدا کن", "Put the phone on silent"))
                ringerMode = com.hyoo.assistant.domain.model.RingerMode.SILENT
                needs(Capability.DND_ACCESS)
            },
        )
        add(
            spec("device.ringer.vibrate", CommandCategory.DEVICE, ActionKind.SET_RINGER_MODE, "حالت لرزش", "Vibrate mode") {
                fa("گوشی|حالت ; لرزش|ویبره|ویبرات|vibrate|vibration")
                en("phone|ringer ; vibrate|vibration")
                example(loc("گوشی رو روی لرزش بذار", "Put the phone on vibrate"))
                ringerMode = com.hyoo.assistant.domain.model.RingerMode.VIBRATE
            },
        )
        add(
            spec("device.ringer.normal", CommandCategory.DEVICE, ActionKind.SET_RINGER_MODE, "حالت زنگ", "Ringer on") {
                fa("گوشی|حالت ; زنگ|صدای زنگ|عادی|normal|ring")
                en("phone|ringer ; ring|normal|sound on")
                example(loc("گوشی رو روی زنگ بذار", "Turn the ringer on"))
                ringerMode = com.hyoo.assistant.domain.model.RingerMode.NORMAL
            },
        )
    }

    private fun addScreenTimeout(out: MutableList<CommandSpec>) = with(out) {
        val nounFa = "زمان خاموشی صفحه|خاموشی صفحه|تایم اوت|screen timeout|زمان قفل"
        val nounEn = "screen timeout|sleep timeout|display timeout|screen off time"
        listOf(15, 30, 60, 300, 600, 1800).forEach { seconds ->
            val faLabel = when (seconds) {
                15 -> "۱۵ ثانیه"
                30 -> "۳۰ ثانیه"
                60 -> "یک دقیقه"
                300 -> "۵ دقیقه"
                600 -> "۱۰ دقیقه"
                else -> "۳۰ دقیقه"
            }
            val enLabel = when (seconds) {
                15 -> "15 seconds"
                30 -> "30 seconds"
                60 -> "1 minute"
                300 -> "5 minutes"
                600 -> "10 minutes"
                else -> "30 minutes"
            }
            val faNumbers = when (seconds) {
                15 -> "۱۵|15"
                30 -> "۳۰|30"
                60 -> "۱|یک|60"
                300 -> "۵|پنج|300"
                600 -> "۱۰|ده|600"
                else -> "۳۰|30|1800"
            }
            val enNumbers = when (seconds) {
                15 -> "15"
                30 -> "30"
                60 -> "1|one|60"
                300 -> "5|five|300"
                600 -> "10|ten|600"
                else -> "30|thirty|1800"
            }
            add(
                spec("device.timeout.$seconds", CommandCategory.DEVICE, ActionKind.SET_SCREEN_TIMEOUT, "تنظیم خاموشی صفحه روی $faLabel", "Set screen timeout to $enLabel") {
                    fa("$nounFa ; $faNumbers")
                    en("$nounEn ; $enNumbers")
                    example(loc("خاموشی صفحه رو روی $faLabel بذار", "Set screen timeout to $enLabel"))
                    timeoutSeconds = seconds
                    needs(Capability.WRITE_SETTINGS)
                },
            )
        }
        add(
            spec("device.timeout.custom", CommandCategory.DEVICE, ActionKind.SET_SCREEN_TIMEOUT, "تنظیم زمان خاموشی صفحه", "Set screen timeout") {
                fa("$nounFa ; دقیقه|minutes|minute|set|تنظیم")
                en("$nounEn ; minutes|minute|set|to")
                forbidFa("۵|۱۰|۳۰|۱۵", "30", "10", "5")
                forbidEn("5", "10", "30")
                example(loc("خاموشی صفحه رو روی ۲ دقیقه بذار", "Set screen timeout to 2 minutes"))
                requireParam(ParamType.NUMBER)
                needs(Capability.WRITE_SETTINGS)
            },
        )
    }

    private fun addBattery(out: MutableList<CommandSpec>) = with(out) {
        add(
            spec("info.battery.percent", CommandCategory.SYSTEM, ActionKind.BATTERY_INFO, "درصد باتری", "Battery percentage") {
                fa("باتری|شارژ ; چقدر|چند|درصد|level|percent|چقدره")
                en("battery|charge ; level|percent|percentage|how much|left")
                example(loc("باتری چقدره؟", "What's my battery level?"))
                infoKey = InfoKey.BATTERY_PERCENT
            },
        )
        add(
            spec("info.battery.status", CommandCategory.SYSTEM, ActionKind.BATTERY_INFO, "وضعیت باتری", "Battery status") {
                fa("وضعیت باتری|شارژ باتری|battery status ; چیه|بگو|status|what")
                en("battery status|battery state ; what|tell|status")
                example(loc("وضعیت باتری چطوره؟", "What's the battery status?"))
                infoKey = InfoKey.BATTERY_HEALTH
            },
        )
        add(
            spec("info.battery.temperature", CommandCategory.SYSTEM, ActionKind.BATTERY_INFO, "دمای باتری", "Battery temperature") {
                fa("دمای باتری|حرارت باتری|battery temperature|battery temp")
                en("battery temperature|battery temp|how hot is the battery")
                example(loc("دمای باتری چقدره؟", "What's the battery temperature?"))
                infoKey = InfoKey.BATTERY_TEMPERATURE
            },
        )
        add(
            spec("info.battery.charging", CommandCategory.SYSTEM, ActionKind.BATTERY_INFO, "وضعیت شارژ شدن", "Charging status") {
                fa("شارژ میشه|در حال شارژ|شارژ متصل|charger|charging ; آیا|وضعیت|status")
                en("charging|charger ; is|status|connected")
                example(loc("گوشی در حال شارژه؟", "Is the phone charging?"))
                infoKey = InfoKey.BATTERY_CHARGING
            },
        )
        add(
            spec("info.battery.saver", CommandCategory.SYSTEM, ActionKind.BATTERY_INFO, "وضعیت ذخیره باتری", "Battery saver status") {
                fa("ذخیره باتری|battery saver ; روشنه|فعاله|وضعیت|status|on")
                en("battery saver|power saving ; on|status|enabled")
                example(loc("ذخیره باتری روشنه؟", "Is battery saver on?"))
                infoKey = InfoKey.BATTERY_SAVER_STATUS
            },
        )
    }

    private data class InfoSpec(
        val key: InfoKey,
        val id: String,
        val faTitle: String,
        val enTitle: String,
        val fa: String,
        val en: String,
        val faExample: String,
        val enExample: String,
    )

    private val systemInfo = listOf(
        InfoSpec(InfoKey.DEVICE_MODEL, "info.device.model", "مدل گوشی", "Device model", "مدل گوشی|مدل دستگاه|device model|phone model", "device model|phone model|model", "مدل گوشیم چیه؟", "What's my phone model?"),
        InfoSpec(InfoKey.ANDROID_VERSION, "info.android.version", "نسخه اندروید", "Android version", "نسخه اندروید|ورژن اندروید|android version", "android version|os version", "نسخه اندروید چنده؟", "Which Android version is this?"),
        InfoSpec(InfoKey.APP_VERSION, "info.app.version", "نسخه هیو", "Hyoo version", "نسخه هیو|نسخه برنامه|hyoo version|app version", "hyoo version|app version", "نسخه هیو چنده؟", "What's the Hyoo version?"),
        InfoSpec(InfoKey.UPTIME, "info.uptime", "زمان روشن بودن", "Uptime", "چقدر روشنه|زمان روشن بودن|uptime|از کی روشنه", "uptime|how long has the phone been on", "گوشی از کی روشنه؟", "How long has the phone been on?"),
        InfoSpec(InfoKey.RAM, "info.ram", "حافظه رم", "RAM", "رم|حافظه رم|ram|memory usage", "ram|memory|random access memory", "رم گوشی چقدره؟", "How much RAM do I have?"),
        InfoSpec(InfoKey.CPU, "info.cpu", "پردازنده", "Processor", "پردازنده|سی پی یو|cpu|processor|چیپست", "processor|cpu|chipset", "پردازنده گوشیم چیه؟", "What processor does my phone have?"),
        InfoSpec(InfoKey.SECURITY_PATCH, "info.security.patch", "وصله امنیتی", "Security patch", "وصله امنیتی|security patch|آپدیت امنیتی", "security patch|security update", "وصله امنیتی چنده؟", "What's the security patch level?"),
        InfoSpec(InfoKey.BUILD_NUMBER, "info.build.number", "شماره ساخت", "Build number", "شماره ساخت|build number|بیلد نامبر", "build number|build", "شماره ساخت چنده؟", "What's the build number?"),
        InfoSpec(InfoKey.SCREEN, "info.screen", "اندازه صفحه", "Screen size", "اندازه صفحه|رزولوشن|screen size|resolution|صفحه نمایش", "screen size|resolution|display", "رزولوشن صفحه چقدره؟", "What's my screen resolution?"),
        InfoSpec(InfoKey.SYSTEM_LANGUAGE, "info.language", "زبان سیستم", "System language", "زبان سیستم|زبان گوشی|system language|device language", "system language|device language", "زبان گوشی چیه؟", "What's the system language?"),
        InfoSpec(InfoKey.TIMEZONE, "info.timezone", "منطقه زمانی", "Time zone", "منطقه زمانی|تایم زون|timezone|time zone", "time zone|timezone", "منطقه زمانی چیه؟", "What's the time zone?"),
        InfoSpec(InfoKey.INSTALLED_APP_COUNT, "info.app.count", "تعداد برنامه‌ها", "Installed apps", "چند تا برنامه|تعداد برنامه|installed apps|app count", "how many apps|installed apps|app count", "چند تا برنامه نصب کردم؟", "How many apps are installed?"),
    )

    private fun addSystemInfo(out: MutableList<CommandSpec>) = with(out) {
        systemInfo.forEach { i ->
            add(
                spec(i.id, CommandCategory.SYSTEM, ActionKind.SYSTEM_INFO, i.faTitle, i.enTitle) {
                    fa(i.fa)
                    en(i.en)
                    example(loc(i.faExample, i.enExample))
                    infoKey = i.key
                },
            )
        }
        add(
            spec("info.storage", CommandCategory.SYSTEM, ActionKind.STORAGE_INFO, "فضای ذخیره‌سازی", "Storage space") {
                fa("فضای ذخیره‌سازی|حافظه داخلی|فضای خالی|حافظه گوشی|storage|فضای حافظه")
                en("storage|free space|disk space|internal storage|memory space")
                example(loc("چقدر فضای ذخیره‌سازی خالی دارم؟", "How much storage is free?"))
                infoKey = InfoKey.STORAGE
            },
        )
        add(
            spec("info.storage.usage", CommandCategory.SYSTEM, ActionKind.STORAGE_INFO, "مصرف حافظه", "Storage usage") {
                fa("مصرف حافظه|چقدر حافظه پر شده|storage usage|space used")
                en("storage usage|space used|how full is storage")
                example(loc("چقدر از حافظه پر شده؟", "How full is my storage?"))
                infoKey = InfoKey.STORAGE
            },
        )
    }

    private fun addNetwork(out: MutableList<CommandSpec>) = with(out) {
        listOf(
            InfoSpec(InfoKey.NETWORK, "info.network", "وضعیت شبکه", "Network status", "وضعیت شبکه|اینترنت دارم|network status|connected|آنلاینم", "network status|am i online|connection", "اینترنت دارم؟", "Am I online?"),
            InfoSpec(InfoKey.IP_ADDRESS, "info.ip", "آی‌پی", "IP address", "آی پی|ip|ip address|آدرس شبکه", "ip address|ip", "آی پی گوشیم چیه؟", "What's my IP address?"),
            InfoSpec(InfoKey.WIFI_STATUS, "info.wifi.status", "وضعیت وای‌فای", "Wi-Fi status", "وای فای|wifi ; وصله|روشنه|وضعیت|status|connected", "wifi|wi-fi ; status|connected|on", "وای فای وصله؟", "Is Wi-Fi connected?"),
            InfoSpec(InfoKey.BLUETOOTH_STATUS, "info.bluetooth.status", "وضعیت بلوتوث", "Bluetooth status", "بلوتوث|bluetooth ; وصله|روشنه|وضعیت|status|connected", "bluetooth ; status|connected|on", "بلوتوث روشنه؟", "Is Bluetooth on?"),
            InfoSpec(InfoKey.DND_STATUS, "info.dnd.status", "وضعیت مزاحم نشوید", "Do not disturb status", "مزاحم نشوید|dnd ; روشنه|وضعیت|status|on", "do not disturb|dnd ; on|status", "حالت مزاحم نشوید روشنه؟", "Is do not disturb on?"),
            InfoSpec(InfoKey.LOCATION_STATUS, "info.location.status", "وضعیت موقعیت مکانی", "Location status", "موقعیت مکانی|مکان|location ; روشنه|وضعیت|status|on", "location|gps ; on|status", "موقعیت مکانی روشنه؟", "Is location on?"),
            InfoSpec(InfoKey.VOLUME_STATUS, "info.volume", "صدای فعلی", "Current volume", "صدا|volume ; چقدر|چند|الان|current|level", "volume ; level|current|how loud", "صدای گوشی چقدره؟", "What's the current volume?"),
            InfoSpec(InfoKey.BRIGHTNESS, "info.brightness", "روشنایی فعلی", "Current brightness", "روشنایی|brightness ; چقدر|چند|الان|current|level", "brightness ; level|current", "روشنایی صفحه چقدره؟", "What's the current brightness?"),
        ).forEach { i ->
            add(
                spec(i.id, CommandCategory.SYSTEM, ActionKind.NETWORK_INFO, i.faTitle, i.enTitle) {
                    fa(i.fa)
                    en(i.en)
                    example(loc(i.faExample, i.enExample))
                    infoKey = i.key
                },
            )
        }
    }

    private fun addTimeAndDate(out: MutableList<CommandSpec>) = with(out) {
        listOf(
            InfoSpec(InfoKey.TIME, "info.time", "ساعت", "Time", "ساعت چنده|ساعت چند|time is it|what time|زمان", "what time is it|current time|time", "ساعت چنده؟", "What time is it?"),
            InfoSpec(InfoKey.DATE, "info.date", "تاریخ", "Date", "تاریخ چنده|امروز چندم|what date|today's date|تاریخ امروز", "what's the date|today's date|date", "امروز چندمه؟", "What's today's date?"),
            InfoSpec(InfoKey.DAY, "info.day", "روز هفته", "Day of week", "چه روزیه|روز چندمه|what day|day of the week|امروز چه روزیه", "what day is it|day of week", "امروز چه روزیه؟", "What day is it today?"),
        ).forEach { i ->
            add(
                spec(i.id, CommandCategory.SYSTEM, ActionKind.ANSWER_INFO, i.faTitle, i.enTitle) {
                    fa(i.fa)
                    en(i.en)
                    example(loc(i.faExample, i.enExample))
                    infoKey = i.key
                },
            )
        }
    }
}
