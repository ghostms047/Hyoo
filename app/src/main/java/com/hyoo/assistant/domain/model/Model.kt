package com.hyoo.assistant.domain.model

/**
 * Core, Android-free domain model. Keeping this pure lets the whole command
 * registry and the intent parser run in JVM unit tests.
 */

enum class Lang(val tag: String) {
    FA("fa-IR"),
    EN("en-US");

    companion object {
        fun fromTag(tag: String?): Lang =
            if (tag?.lowercase()?.startsWith("fa") == true) FA else EN
    }
}

/** A bilingual string carried by commands and responses. */
data class Loc(val fa: String, val en: String) {
    fun get(lang: Lang): String = if (lang == Lang.FA) fa else en
}

fun loc(fa: String, en: String) = Loc(fa, en)

enum class CommandCategory(val id: String, val title: Loc) {
    DEVICE("device", loc("دستگاه", "Device")),
    APPS("apps", loc("برنامه‌ها", "Apps")),
    COMMUNICATION("communication", loc("ارتباطات", "Communication")),
    MEDIA("media", loc("رسانه", "Media")),
    CAMERA("camera", loc("دوربین", "Camera")),
    FILES("files", loc("فایل‌ها", "Files")),
    CALENDAR("calendar", loc("تقویم و زمان", "Calendar & time")),
    NOTIFICATIONS("notifications", loc("اعلان‌ها", "Notifications")),
    SETTINGS("settings", loc("تنظیمات", "Settings")),
    LOCATION("location", loc("مکان", "Location")),
    WEB("web", loc("وب", "Web")),
    SYSTEM("system", loc("اطلاعات سیستم", "System info")),
    ACCESSIBILITY("accessibility", loc("کنترل سیستم", "System control")),
    ROUTINES("routines", loc("روتین‌ها", "Routines")),
}

enum class SafetyLevel { SAFE, CONFIRM, RESTRICTED }

/** A device capability that a command needs in order to really execute. */
enum class Capability {
    MICROPHONE,
    CAMERA,
    FLASHLIGHT,
    WRITE_SETTINGS,
    SYSTEM_ALERT_WINDOW,
    CONTACTS,
    CALL,
    SMS,
    CALENDAR_READ,
    CALENDAR_WRITE,
    LOCATION,
    MEDIA_IMAGES,
    MEDIA_AUDIO,
    NOTIFICATION_LISTENER,
    ACCESSIBILITY,
    DND_ACCESS,
    DEFAULT_ASSISTANT,
    NOTIFICATIONS_POST,
}

/** Things Hyoo can switch, fully or partially, depending on Android version. */
enum class Feature {
    WIFI,
    BLUETOOTH,
    AIRPLANE,
    MOBILE_DATA,
    HOTSPOT,
    NFC,
    FLASHLIGHT,
    LOCATION,
    DND,
    BATTERY_SAVER,
    AUTO_ROTATE,
    AUTO_BRIGHTNESS,
    DARK_MODE,
}

enum class State { ON, OFF, TOGGLE }

enum class VolumeStream { MUSIC, RING, ALARM, NOTIFICATION, CALL, SYSTEM }

enum class RingerMode { SILENT, VIBRATE, NORMAL }

enum class MediaAction { PLAY, PAUSE, PLAY_PAUSE, NEXT, PREVIOUS, STOP }

enum class GlobalAction { BACK, HOME, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, LOCK, POWER_DIALOG }

enum class SearchProvider { WEB, YOUTUBE, MAPS, IMAGES, VIDEOS, NEWS, SHOPPING, PLAY_STORE, WIKIPEDIA, TRANSLATE }

enum class MediaCollection { IMAGES, VIDEOS, AUDIO, DOCUMENTS, DOWNLOADS }

enum class InfoKey {
    TIME,
    DATE,
    DAY,
    BATTERY_PERCENT,
    BATTERY_HEALTH,
    BATTERY_TEMPERATURE,
    BATTERY_CHARGING,
    BATTERY_SAVER_STATUS,
    DEVICE_MODEL,
    ANDROID_VERSION,
    APP_VERSION,
    UPTIME,
    RAM,
    STORAGE,
    CPU,
    SECURITY_PATCH,
    BUILD_NUMBER,
    SCREEN,
    SYSTEM_LANGUAGE,
    TIMEZONE,
    IP_ADDRESS,
    NETWORK,
    WIFI_STATUS,
    BLUETOOTH_STATUS,
    DND_STATUS,
    BRIGHTNESS,
    VOLUME,
    VOLUME_STATUS,
    LOCATION_STATUS,
    INSTALLED_APP_COUNT,
}

/**
 * Real Android settings screens Hyoo can open. Values are the documented
 * `Settings.ACTION_*` strings; unknown pages fall back to the main settings app.
 */
enum class SettingsPage(val action: String) {
    MAIN("android.settings.SETTINGS"),
    WIFI("android.settings.WIFI_SETTINGS"),
    NETWORK("android.settings.WIRELESS_SETTINGS"),
    DATA_USAGE("android.settings.DATA_USAGE_SETTINGS"),
    ROAMING("android.settings.DATA_ROAMING_SETTINGS"),
    BLUETOOTH("android.settings.BLUETOOTH_SETTINGS"),
    AIRPLANE("android.settings.AIRPLANE_MODE_SETTINGS"),
    NFC("android.settings.NFC_SETTINGS"),
    NFC_PAYMENT("android.settings.NFC_PAYMENT_SETTINGS"),
    LOCATION("android.settings.LOCATION_SOURCE_SETTINGS"),
    SECURITY("android.settings.SECURITY_SETTINGS"),
    PRIVACY("android.settings.PRIVACY_SETTINGS"),
    APPS("android.settings.APPLICATION_SETTINGS"),
    MANAGE_APPS("android.settings.MANAGE_APPLICATIONS_SETTINGS"),
    ALL_APPS("android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS"),
    DEFAULT_APPS("android.settings.MANAGE_DEFAULT_APPS_SETTINGS"),
    SPECIAL_ACCESS("android.settings.MANAGE_SPECIAL_APP_ACCESS"),
    NOTIFICATIONS("android.settings.NOTIFICATION_SETTINGS"),
    NOTIFICATION_HISTORY("android.settings.NOTIFICATION_HISTORY"),
    NOTIFICATION_ACCESS("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"),
    NOTIFICATION_POLICY("android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS"),
    DND("android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS"),
    SOUND("android.settings.SOUND_SETTINGS"),
    DISPLAY("android.settings.DISPLAY_SETTINGS"),
    NIGHT_DISPLAY("android.settings.NIGHT_DISPLAY_SETTINGS"),
    BATTERY("android.settings.BATTERY_SAVER_SETTINGS"),
    BATTERY_OPTIMIZATION("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS"),
    DEVICE_INFO("android.settings.DEVICE_INFO_SETTINGS"),
    SYSTEM_UPDATE("android.settings.SYSTEM_UPDATE_SETTINGS"),
    STORAGE("android.settings.INTERNAL_STORAGE_SETTINGS"),
    MEMORY_CARD("android.settings.MEMORY_CARD_SETTINGS"),
    ACCESSIBILITY("android.settings.ACCESSIBILITY_SETTINGS"),
    LANGUAGE("android.settings.LOCALE_SETTINGS"),
    INPUT_METHOD("android.settings.INPUT_METHOD_SETTINGS"),
    INPUT_SUBTYPE("android.settings.INPUT_METHOD_SUBTYPE_SETTINGS"),
    HARD_KEYBOARD("android.settings.HARD_KEYBOARD_SETTINGS"),
    DATE("android.settings.DATE_SETTINGS"),
    TIME("android.settings.TIME_SETTINGS"),
    VOICE_INPUT("android.settings.VOICE_INPUT_SETTINGS"),
    SEARCH("android.settings.SEARCH_SETTINGS"),
    SYNC("android.settings.SYNC_SETTINGS"),
    ACCOUNTS("android.settings.ADD_ACCOUNT_SETTINGS"),
    USER_DICTIONARY("android.settings.USER_DICTIONARY_SETTINGS"),
    CAST("android.settings.CAST_SETTINGS"),
    PRINT("android.settings.PRINT_SETTINGS"),
    VPN("android.settings.VPN_SETTINGS"),
    CAPTIONING("android.settings.CAPTIONING_SETTINGS"),
    TTS("android.settings.TTS_SETTINGS"),
    USAGE_ACCESS("android.settings.USAGE_ACCESS_SETTINGS"),
    OVERLAY("android.settings.action.MANAGE_OVERLAY_PERMISSION"),
    WRITE_SETTINGS("android.settings.action.MANAGE_WRITE_SETTINGS"),
    DEVELOPER("android.settings.APPLICATION_DEVELOPMENT_SETTINGS"),
    BACKUP("android.settings.BACKUP_AND_RESET_SETTINGS"),
    SIM("android.settings.SIM_SETTINGS"),
    DEVICE_ADMIN("android.settings.DEVICE_ADMIN_SETTINGS"),
    FINGERPRINT("android.settings.SECURITY_SETTINGS"),
    SCREEN_LOCK("android.settings.SECURITY_SETTINGS"),
    GESTURES("android.settings.SETTINGS"),
    STORAGE_MANAGER("android.settings.INTERNAL_STORAGE_SETTINGS"),
    MEMORY("android.settings.INTERNAL_STORAGE_SETTINGS"),
    AUTOSTART("android.settings.APPLICATION_SETTINGS"),
    ASSISTANT("android.settings.VOICE_INPUT_SETTINGS"),
    HOME_APP("android.settings.HOME_SETTINGS"),
    DREAM("android.settings.DREAM_SETTINGS"),
    VR("android.settings.VR_LISTENER_SETTINGS"),
    ZEN("android.settings.ZEN_MODE_SETTINGS"),
}

/** Parameter slots that the entity extractor fills. */
enum class ParamType {
    STATE,
    NUMBER,
    PERCENT,
    DURATION,
    TIME,
    CONTACT,
    QUERY,
    MESSAGE_TEXT,
    URL,
    ROUTINE_NAME,
    APP,
}

/** What a semantic UI command does with the element it found. */
enum class UiOperation {
    CLICK,
    FIND,
    TYPE,
    SCROLL_FORWARD,
    SCROLL_BACKWARD,
}

enum class ActionKind {
    SET_FEATURE,
    SET_BRIGHTNESS,
    ADJUST_BRIGHTNESS,
    SET_VOLUME,
    ADJUST_VOLUME,
    SET_RINGER_MODE,
    SET_SCREEN_TIMEOUT,
    OPEN_SETTINGS_PAGE,

    ANSWER_INFO,
    BATTERY_INFO,
    STORAGE_INFO,
    NETWORK_INFO,
    SYSTEM_INFO,

    OPEN_APP,
    APP_SEARCH,
    OPEN_APP_SCREEN,
    APP_INFO,
    APP_NOTIFICATIONS,
    APP_STORAGE,
    APP_PERMISSIONS,
    UNINSTALL_APP,
    APP_STORE_PAGE,

    CALL_CONTACT,
    OPEN_DIALER,
    OPEN_CALL_LOG,
    OPEN_CONTACTS,
    SEARCH_CONTACT,
    CREATE_CONTACT,

    SEND_SMS,
    DRAFT_SMS,
    OPEN_SMS_INBOX,
    OPEN_SMS_THREAD,

    OPEN_CAMERA,
    OPEN_GALLERY,
    SHOW_RECENT_PHOTOS,

    MEDIA_CONTROL,
    MEDIA_SEARCH,
    OPEN_MUSIC_APP,

    SET_ALARM,
    SHOW_ALARMS,
    SET_TIMER,
    SHOW_TIMERS,
    CANCEL_TIMER,

    CALENDAR_CREATE,
    CALENDAR_AGENDA,
    CALENDAR_SEARCH,
    CALENDAR_DELETE,
    CALENDAR_NEXT,

    OPEN_FILES,
    SEARCH_FILES,
    SHOW_MEDIA_COLLECTION,
    OPEN_FILE,
    DELETE_DOWNLOADS,
    SHARE_LAST_PHOTO,

    NOTIFICATIONS_LIST,
    NOTIFICATIONS_SUMMARIZE,
    NOTIFICATIONS_CLEAR,
    OPEN_LAST_NOTIFICATION,

    WHERE_AM_I,
    OPEN_MAPS,
    NAVIGATE,
    NEARBY_SEARCH,

    WEB_SEARCH,
    OPEN_URL,
    YOUTUBE_SEARCH,

    GLOBAL_ACTION,
    LOCK_SCREEN,

    RUN_ROUTINE,
    REPEAT_LAST,
    HELP,
    CANCEL_ACTION,

    UI_ELEMENT,
    MESSAGE_VIA_APP,
    VPN_STATUS,
    VPN_SET_PREFERRED,
    VPN_OPEN,
    QS_TILE,
}

/**
 * One command in the registry. Phrasing lives in [triggers]; the executor only
 * ever performs the typed [action].
 */
data class CommandSpec(
    val id: String,
    val category: CommandCategory,
    val action: ActionKind,
    val title: Loc,
    val examples: List<Loc>,
    val triggers: TriggerSet,
    val safety: SafetyLevel = SafetyLevel.SAFE,
    val requiredParams: List<ParamType> = emptyList(),
    val capabilities: Set<Capability> = emptySet(),
    val feature: Feature? = null,
    val targetState: State? = null,
    val page: SettingsPage? = null,
    val stream: VolumeStream? = null,
    val infoKey: InfoKey? = null,
    val mediaAction: MediaAction? = null,
    val globalAction: GlobalAction? = null,
    val mediaCollection: MediaCollection? = null,
    val searchProvider: SearchProvider? = null,
    val ringerMode: RingerMode? = null,
    val timeoutSeconds: Int? = null,
    val step: Int? = null,
    val appPackageCandidates: List<String> = emptyList(),
    val intentAction: String? = null,
    val intentUri: String? = null,
    val intentPackage: String? = null,
    val appLabel: Loc? = null,
    val destructive: Boolean = false,
    val routineKey: String? = null,
    val uiOp: UiOperation? = null,
) {
    val requiresParams: Boolean get() = requiredParams.isNotEmpty()
}

/**
 * Trigger phrases use `;` between required groups and `|` between synonyms:
 * `"وای فای|wifi ; خاموش|قطع|ببند"`. Every group must match for a hit.
 */
data class TriggerSet(
    val fa: List<String> = emptyList(),
    val en: List<String> = emptyList(),
    val forbiddenFa: List<String> = emptyList(),
    val forbiddenEn: List<String> = emptyList(),
)

/** Values extracted from an utterance. */
data class Entities(
    val state: State? = null,
    val percent: Int? = null,
    val number: Double? = null,
    val durationMs: Long? = null,
    val timeMillis: Long? = null,
    val contact: String? = null,
    val query: String? = null,
    val messageText: String? = null,
    val url: String? = null,
    val routineName: String? = null,
    val appQuery: String? = null,
    val appPackage: String? = null,
    val raw: String = "",
) {
    fun has(param: ParamType): Boolean = when (param) {
        ParamType.STATE -> state != null
        ParamType.NUMBER -> number != null
        ParamType.PERCENT -> percent != null
        ParamType.DURATION -> durationMs != null
        ParamType.TIME -> timeMillis != null
        ParamType.CONTACT -> !contact.isNullOrBlank()
        ParamType.QUERY -> !query.isNullOrBlank()
        ParamType.MESSAGE_TEXT -> !messageText.isNullOrBlank()
        ParamType.URL -> !url.isNullOrBlank()
        ParamType.ROUTINE_NAME -> !routineName.isNullOrBlank()
        ParamType.APP -> !appQuery.isNullOrBlank()
    }
}

enum class IntentSource { LOCAL, AI, CUSTOM_PHRASE, DIRECT, ROUTINE }

data class AssistantIntent(
    val spec: CommandSpec,
    val entities: Entities,
    val utterance: String,
    val lang: Lang,
    val confidence: Float,
    val source: IntentSource = IntentSource.LOCAL,
)

/** A selectable option offered to the user (ambiguous contact, file match...). */
data class Choice(
    val id: String,
    val label: String,
    val secondary: String? = null,
)

/** Result of running an action. Messages are shown and spoken. */
sealed interface ActionResult {
    data class Success(
        val message: Loc,
        val detail: Loc? = null,
        val autoDismiss: Boolean = true,
    ) : ActionResult

    data class NeedsPermission(
        val capability: Capability,
        val message: Loc,
    ) : ActionResult

    data class Unsupported(
        val message: Loc,
    ) : ActionResult

    data class NeedsChoice(
        val prompt: Loc,
        val choices: List<Choice>,
        val token: String,
    ) : ActionResult

    data class Failure(val message: Loc) : ActionResult

    /** A system-confirmed delete (MediaStore) that the UI must launch. */
    data class PendingSystemConfirm(
        val message: Loc,
        val token: String,
    ) : ActionResult
}

/** Pending execution waiting for user confirmation or a choice. */
data class PendingAction(
    val intent: AssistantIntent,
    val prompt: Loc,
    val choices: List<Choice> = emptyList(),
    val token: String? = null,
)

enum class Verbosity { SHORT, NORMAL, DETAILED }

/** How much Hyoo is allowed to speak out loud. */
enum class SpeechMode { ALWAYS, IMPORTANT, SILENT }

enum class AiMode { OFF, HYBRID, ALWAYS }

enum class LanguageMode { AUTO, FA, EN }

data class AssistantSettings(
    val languageMode: LanguageMode = LanguageMode.AUTO,
    val followSystemLanguage: Boolean = true,
    val speechMode: SpeechMode = SpeechMode.ALWAYS,
    val ttsRate: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val ttsVolume: Float = 0.9f,
    /** Chosen TTS engine package, or null for the system default engine. */
    val ttsEngine: String? = null,
    val ttsPersianVoice: String? = null,
    val ttsEnglishVoice: String? = null,
    val ttsAutoLanguage: Boolean = true,
    val verbosity: Verbosity = Verbosity.NORMAL,
    val autoDismiss: Boolean = true,
    val confirmSensitive: Boolean = true,
    val historyEnabled: Boolean = true,
    val highContrast: Boolean = false,
    val reduceMotion: Boolean = false,
    val haptics: Boolean = true,
    val floatingBubble: Boolean = false,
    val aiMode: AiMode = AiMode.HYBRID,
    val aiEndpoint: String = "https://api.openai.com/v1/chat/completions",
    val aiModel: String = "gpt-4o-mini",
    val aiKey: String = "",
    /** Keep recognition on the device; never fall back to cloud silently. */
    val offlineSpeechOnly: Boolean = true,
    /** Explicit opt-in for cloud recognition when no offline model exists. */
    val allowOnlineSpeech: Boolean = false,
    val preferredVpnPackage: String? = null,
) {
    val aiConfigured: Boolean get() = aiKey.isNotBlank() && aiMode != AiMode.OFF
    val speaksAtAll: Boolean get() = speechMode != SpeechMode.SILENT
}

/** One history row, also used by the UI and Room. */
data class HistoryItem(
    val id: Long,
    val utterance: String,
    val response: String,
    val commandId: String?,
    val success: Boolean,
    val timestamp: Long,
    val lang: Lang,
    val source: IntentSource,
)
