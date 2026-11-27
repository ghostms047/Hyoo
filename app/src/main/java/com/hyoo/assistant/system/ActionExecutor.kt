package com.hyoo.assistant.system

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.AssistantIntent
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Choice
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.GlobalAction
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.Loc
import com.hyoo.assistant.domain.model.MediaAction
import com.hyoo.assistant.domain.model.SearchProvider
import com.hyoo.assistant.domain.model.State
import com.hyoo.assistant.domain.model.VolumeStream
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.system.CommunicationController.ContactMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.UUID

/**
 * Runs a validated [AssistantIntent]. Every branch is a real Android call or a
 * precise "this needs a permission / isn't possible" answer.
 */
class ActionExecutor(
    private val context: Context,
    private val permissions: PermissionManager,
    private val device: DeviceController,
    private val apps: AppController,
    private val comm: CommunicationController,
    private val media: MediaSessionBridge,
    private val notifications: NotificationStore,
    private val clock: ClockCalendarController,
    private val files: FilesController,
    private val location: LocationController,
    private val info: SystemInfoProvider,
) {

    private val pendingDeletes = mutableMapOf<String, IntentSender>()

    fun takePendingDelete(token: String): IntentSender? = pendingDeletes.remove(token)

    /** Opens a file chosen from a NeedsChoice result. */
    fun openFileUri(uri: String): ActionResult = try {
        val parsed = Uri.parse(uri)
        val mime = context.contentResolver.getType(parsed) ?: "*/*"
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(parsed, mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        ActionResult.Success(loc("فایل باز شد.", "File opened."))
    } catch (error: Exception) {
        ActionResult.Failure(loc("برنامه‌ای برای باز کردن این فایل نیست.", "No app can open that file."))
    }

    suspend fun execute(intent: AssistantIntent, lang: Lang): ActionResult = withContext(Dispatchers.Main) {
        val spec = intent.spec
        val entities = intent.entities
        when (spec.action) {
            ActionKind.SET_FEATURE -> {
                val feature = spec.feature
                    ?: return@withContext ActionResult.Failure(loc("ویژگی مشخص نیست.", "Feature missing."))
                val state = spec.targetState ?: entities.state ?: State.TOGGLE
                when (feature) {
                    com.hyoo.assistant.domain.model.Feature.AUTO_ROTATE,
                    com.hyoo.assistant.domain.model.Feature.AUTO_BRIGHTNESS,
                    -> when {
                        !permissions.has(Capability.WRITE_SETTINGS) ->
                            mismatch(Capability.WRITE_SETTINGS)
                        else -> device.setFeature(feature, state)
                    }
                    com.hyoo.assistant.domain.model.Feature.DND ->
                        if (permissions.has(Capability.DND_ACCESS)) {
                            device.setFeature(feature, state)
                        } else {
                            mismatch(Capability.DND_ACCESS)
                        }
                    else -> device.setFeature(feature, state)
                }
            }
            ActionKind.SET_BRIGHTNESS -> device.setBrightness(
                percent = entities.percent ?: spec.step ?: 50,
                step = spec.step,
            )
            ActionKind.ADJUST_BRIGHTNESS -> device.setBrightness(
                percent = 0,
                step = spec.step ?: 10,
            )
            ActionKind.SET_VOLUME -> {
                val stream = spec.stream ?: VolumeStream.MUSIC
                val percent = when {
                    spec.step == 0 -> 0
                    spec.step != null && spec.step >= 100 -> 100
                    entities.percent != null -> entities.percent
                    else -> return@withContext ActionResult.Failure(
                        loc("چند درصد باشد؟", "What percentage should it be?"),
                    )
                }
                device.setVolume(stream, percent)
            }
            ActionKind.ADJUST_VOLUME -> device.adjustVolume(
                spec.stream ?: VolumeStream.MUSIC,
                spec.step ?: 1,
            )
            ActionKind.SET_RINGER_MODE -> device.setRingerMode(
                spec.ringerMode ?: com.hyoo.assistant.domain.model.RingerMode.NORMAL,
            )
            ActionKind.SET_SCREEN_TIMEOUT -> {
                val seconds = spec.timeoutSeconds
                    ?: entities.number?.toInt()?.times(60)
                    ?: 60
                device.setScreenTimeout(seconds)
            }
            ActionKind.OPEN_SETTINGS_PAGE -> openSettingsPage(spec)
            ActionKind.ANSWER_INFO, ActionKind.BATTERY_INFO, ActionKind.STORAGE_INFO,
            ActionKind.NETWORK_INFO, ActionKind.SYSTEM_INFO,
            -> {
                val key = spec.infoKey
                    ?: return@withContext ActionResult.Failure(loc("این اطلاعات در دسترس نیست.", "That information isn't available."))
                ActionResult.Success(info.answer(key, lang))
            }
            ActionKind.OPEN_APP -> {
                val app = resolveApp(spec, intent) ?: return@withContext ActionResult.Failure(
                    loc(
                        "برنامه‌ای با این نام پیدا نکردم.",
                        "I couldn't find an app with that name.",
                    ),
                )
                apps.openApp(app)
            }
            ActionKind.OPEN_APP_SCREEN -> {
                val query = entities.query ?: entities.contact
                if (spec.intentUri?.contains("{phone}") == true) {
                    return@withContext resolveContact(entities.contact) { match ->
                        apps.openScreen(spec, match.number)
                    }
                }
                apps.openScreen(spec, query)
            }
            ActionKind.APP_INFO, ActionKind.APP_NOTIFICATIONS, ActionKind.APP_STORAGE,
            ActionKind.APP_PERMISSIONS, ActionKind.UNINSTALL_APP, ActionKind.APP_STORE_PAGE,
            -> {
                val packageName = resolvePackage(spec, intent)
                    ?: return@withContext ActionResult.Failure(loc("برنامه پیدا نشد.", "App not found."))
                val label = apps.labelOf(packageName)
                when (spec.action) {
                    ActionKind.APP_INFO -> apps.openAppInfo(packageName)
                    ActionKind.APP_NOTIFICATIONS -> apps.openAppNotifications(packageName)
                    ActionKind.APP_STORAGE -> apps.openAppStorage(packageName)
                    ActionKind.APP_PERMISSIONS -> apps.openAppPermissions(packageName)
                    ActionKind.UNINSTALL_APP -> apps.uninstall(packageName, label)
                    else -> if (apps.openStorePage(packageName)) {
                        ActionResult.Success(loc("صفحه استور $label باز شد.", "Opened $label on the store."))
                    } else {
                        ActionResult.Failure(loc("استور باز نشد.", "Couldn't open the store."))
                    }
                }
            }
            ActionKind.CALL_CONTACT -> {
                val raw = entities.contact
                    ?: return@withContext ActionResult.Failure(loc("با چه کسی تماس بگیرم؟", "Who should I call?"))
                resolveContact(raw) { match -> comm.call(match.number, match.name.ifBlank { raw }) }
            }
            ActionKind.OPEN_DIALER -> comm.openDialer()
            ActionKind.OPEN_CALL_LOG -> comm.openCallLog()
            ActionKind.OPEN_CONTACTS -> comm.openContacts()
            ActionKind.SEARCH_CONTACT -> {
                val query = entities.query ?: entities.contact
                    ?: return@withContext ActionResult.Failure(loc("چه مخاطبی؟", "Which contact?"))
                val matches = comm.findContacts(query)
                when {
                    matches.isEmpty() -> ActionResult.Failure(
                        loc("مخاطبی با «$query» پیدا نکردم.", "No contact matched \"$query\"."),
                    )
                    matches.size == 1 -> comm.openContact(matches.first().contactId)
                    else -> ActionResult.NeedsChoice(
                        prompt = loc("چند مخاطب پیدا شد:", "I found several contacts:"),
                        choices = comm.contactChoices(matches),
                        token = UUID.randomUUID().toString(),
                    )
                }
            }
            ActionKind.CREATE_CONTACT -> comm.createContact(entities.query)
            ActionKind.SEND_SMS -> {
                if (!permissions.has(Capability.SMS)) return@withContext mismatch(Capability.SMS)
                val text = entities.messageText
                    ?: return@withContext ActionResult.Failure(loc("متن پیام را بگو.", "What should the message say?"))
                val raw = entities.contact
                    ?: return@withContext ActionResult.Failure(loc("برای چه کسی؟", "Who is it for?"))
                resolveContact(raw) { match -> comm.sendSms(match.number, text) }
            }
            ActionKind.DRAFT_SMS -> {
                val text = entities.messageText
                    ?: return@withContext ActionResult.Failure(loc("متن پیام را بگو.", "What should the message say?"))
                val raw = entities.contact
                    ?: return@withContext ActionResult.Failure(loc("برای چه کسی؟", "Who is it for?"))
                resolveContact(raw) { match -> comm.draftSms(match.number, text) }
            }
            ActionKind.OPEN_SMS_INBOX -> comm.openInbox()
            ActionKind.OPEN_SMS_THREAD -> {
                val raw = entities.contact
                    ?: return@withContext ActionResult.Failure(loc("با چه کسی؟", "With whom?"))
                resolveContact(raw) { match -> comm.openThread(match.number) }
            }
            ActionKind.OPEN_CAMERA -> openCamera(spec)
            ActionKind.OPEN_GALLERY -> files.showCollection(com.hyoo.assistant.domain.model.MediaCollection.IMAGES)
            ActionKind.SHOW_RECENT_PHOTOS -> {
                val photo = files.recentPhotos(1).firstOrNull()
                if (photo != null) {
                    files.open(photo)
                } else {
                    files.showCollection(com.hyoo.assistant.domain.model.MediaCollection.IMAGES)
                }
            }
            ActionKind.MEDIA_CONTROL -> media.control(spec.mediaAction ?: MediaAction.PLAY_PAUSE)
            ActionKind.MEDIA_SEARCH -> {
                val query = entities.query
                    ?: return@withContext ActionResult.Failure(loc("چه چیزی پخش کنم؟", "What should I play?"))
                apps.openScreen(spec, query)
            }
            ActionKind.OPEN_MUSIC_APP -> apps.openMusicApp()
            ActionKind.YOUTUBE_SEARCH -> {
                val query = entities.query
                    ?: return@withContext ActionResult.Failure(loc("چه چیزی را جستجو کنم؟", "What should I search?"))
                search(SearchProvider.YOUTUBE, query)
            }
            ActionKind.SET_ALARM -> {
                val millis = entities.timeMillis
                    ?: return@withContext ActionResult.Failure(loc("برای چه ساعتی؟", "For what time?"))
                val calendar = Calendar.getInstance().apply { timeInMillis = millis }
                clock.setAlarm(
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    entities.query,
                )
            }
            ActionKind.SHOW_ALARMS -> clock.showAlarms()
            ActionKind.SET_TIMER -> {
                val duration = entities.durationMs ?: spec.timeoutSeconds?.times(1000L)
                ?: return@withContext ActionResult.Failure(loc("تایمر برای چند دقیقه؟", "How long should the timer be?"))
                clock.setTimer(duration, entities.query)
            }
            ActionKind.SHOW_TIMERS -> clock.showTimers()
            ActionKind.CANCEL_TIMER -> clock.cancelTimer()
            ActionKind.CALENDAR_CREATE -> {
                val millis = entities.timeMillis
                    ?: return@withContext ActionResult.Failure(loc("برای چه زمانی؟", "For what time?"))
                val title = entities.query?.takeIf { it.isNotBlank() }
                    ?: spec.title.get(lang)
                clock.createEvent(title, millis)
            }
            ActionKind.CALENDAR_AGENDA -> clock.agenda(spec.step ?: 0, lang)
            ActionKind.CALENDAR_NEXT -> clock.nextEvent()
            ActionKind.CALENDAR_SEARCH -> {
                val query = entities.query
                    ?: return@withContext ActionResult.Failure(loc("چه رویدادی?", "Which event?"))
                clock.searchEvents(query)
            }
            ActionKind.CALENDAR_DELETE -> {
                val query = entities.query
                    ?: return@withContext ActionResult.Failure(loc("کدام رویداد؟", "Which event?"))
                clock.deleteEvent(query)
            }
            ActionKind.OPEN_FILES -> files.showCollection(com.hyoo.assistant.domain.model.MediaCollection.DOCUMENTS)
            ActionKind.SEARCH_FILES -> {
                val query = entities.query
                    ?: return@withContext ActionResult.Failure(loc("دنبال چه فایلی بگردم؟", "Which file should I look for?"))
                val results = files.searchFiles(query)
                when {
                    results.isEmpty() -> ActionResult.Failure(
                        loc("فایلی با «$query» پیدا نشد.", "No file matched \"$query\"."),
                    )
                    results.size == 1 -> files.open(results.first())
                    else -> ActionResult.NeedsChoice(
                        prompt = loc("${results.size} فایل پیدا شد:", "I found ${results.size} files:"),
                        choices = results.map { Choice(it.uri.toString(), it.name) },
                        token = UUID.randomUUID().toString(),
                    )
                }
            }
            ActionKind.OPEN_FILE -> {
                val query = entities.query
                    ?: return@withContext ActionResult.Failure(loc("کدام فایل؟", "Which file?"))
                val file = files.searchFiles(query, 1).firstOrNull()
                    ?: return@withContext ActionResult.Failure(
                        loc("فایلی با «$query» پیدا نشد.", "No file matched \"$query\"."),
                    )
                files.open(file)
            }
            ActionKind.SHOW_MEDIA_COLLECTION -> files.showCollection(
                spec.mediaCollection ?: com.hyoo.assistant.domain.model.MediaCollection.IMAGES,
            )
            ActionKind.SHARE_LAST_PHOTO -> files.shareLastPhoto()
            ActionKind.DELETE_DOWNLOADS -> {
                val (count, sender) = files.prepareDeleteDownloads()
                when {
                    count == 0 -> ActionResult.Success(
                        loc("دانلودی برای حذف وجود ندارد.", "There are no downloads to delete."),
                    )
                    sender == null -> ActionResult.Unsupported(
                        loc(
                            "برای حذف دائمی، اندروید باید خودش تأیید بگیرد؛ از برنامه فایل‌ها این کار را انجام بده.",
                            "Android requires its own confirmation for permanent deletion; use the Files app.",
                        ),
                    )
                    else -> {
                        val token = UUID.randomUUID().toString()
                        pendingDeletes[token] = sender
                        ActionResult.PendingSystemConfirm(
                            message = loc(
                                "برای حذف $count فایل، تأیید سیستم باز می‌شود.",
                                "Android's confirmation will open to delete $count files.",
                            ),
                            token = token,
                        )
                    }
                }
            }
            ActionKind.NOTIFICATIONS_LIST -> notifications.list(lang)
            ActionKind.NOTIFICATIONS_SUMMARIZE -> notifications.summarize(lang)
            ActionKind.NOTIFICATIONS_CLEAR -> notifications.clearAll()
            ActionKind.OPEN_LAST_NOTIFICATION -> notifications.openLast()
            ActionKind.WHERE_AM_I -> location.whereAmI(lang)
            ActionKind.OPEN_MAPS -> location.openMaps()
            ActionKind.NAVIGATE -> {
                val query = entities.query
                    ?: return@withContext ActionResult.Failure(loc("به کجا؟", "Where to?"))
                location.navigate(query, walking = spec.intentUri == "walking")
            }
            ActionKind.NEARBY_SEARCH -> location.openUri(
                spec.intentUri ?: return@withContext ActionResult.Failure(loc("نوع مکان مشخص نیست.", "Place type missing.")),
            )
            ActionKind.WEB_SEARCH -> {
                val query = entities.query
                    ?: return@withContext ActionResult.Failure(loc("چه چیزی را جستجو کنم؟", "What should I search?"))
                search(spec.searchProvider ?: SearchProvider.WEB, query)
            }
            ActionKind.OPEN_URL -> openUrl(spec, intent)
            ActionKind.GLOBAL_ACTION -> GlobalActions.perform(spec.globalAction ?: GlobalAction.BACK)
            ActionKind.LOCK_SCREEN -> GlobalActions.perform(GlobalAction.LOCK)
            ActionKind.HELP -> ActionResult.Success(
                loc(
                    "وای‌فای، بلوتوث، چراغ قوه، صدا، روشنایی، باز کردن برنامه‌ها، تماس و پیامک، تقویم، آلارم و تایمر، فایل‌ها، اعلان‌ها، نقشه و جستجوی وب را می‌توانم انجام دهم. بگو چه کاری می‌خواهی.",
                    "I can handle Wi-Fi, Bluetooth, flashlight, volume, brightness, apps, calls, texts, calendar, alarms and timers, files, notifications, maps and web search. Just ask.",
                ),
                autoDismiss = false,
            )
            ActionKind.RUN_ROUTINE, ActionKind.REPEAT_LAST, ActionKind.CANCEL_ACTION ->
                ActionResult.Failure(loc("این دستور توسط موتور پردازش می‌شود.", "Handled by the engine."))
        }
    }

    private fun openSettingsPage(spec: CommandSpec): ActionResult {
        val page = spec.page ?: return ActionResult.Failure(loc("صفحه تنظیمات مشخص نیست.", "Settings page missing."))
        val intent = Intent(page.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            ActionResult.Success(loc("${spec.title.fa} باز شد.", "${spec.title.en} opened."))
        } catch (error: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                ActionResult.Success(
                    loc("این صفحه روی دستگاهت نبود؛ تنظیمات اصلی را باز کردم.", "That page isn't on this device; opened main Settings."),
                    autoDismiss = false,
                )
            } catch (second: Exception) {
                ActionResult.Failure(loc("تنظیمات باز نشد.", "Couldn't open Settings."))
            }
        }
    }

    private fun resolveApp(spec: CommandSpec, intent: AssistantIntent): AppController.AppInfo? {
        apps.resolve(spec, intent.lang)?.let { return it }
        val query = intent.entities.appQuery ?: intent.entities.query
            ?: spec.appLabel?.get(intent.lang)
        return query?.let { apps.findByName(it) }
    }

    private fun resolvePackage(spec: CommandSpec, intent: AssistantIntent): String? =
        resolveApp(spec, intent)?.packageName

    private fun resolveContact(raw: String?, action: (ContactMatch) -> ActionResult): ActionResult {
        if (raw.isNullOrBlank()) {
            return ActionResult.Failure(loc("با چه کسی؟", "With whom?"))
        }
        val digitsOnly = raw.count { it.isDigit() } >= 3 && raw.none { it.isLetter() }
        if (digitsOnly) {
            return action(ContactMatch("", raw, 0))
        }
        if (!permissions.has(Capability.CONTACTS)) {
            return ActionResult.NeedsPermission(
                Capability.CONTACTS,
                loc("برای پیدا کردن مخاطب به اجازه مخاطبین نیاز دارم.", "I need contacts permission to find that person."),
            )
        }
        val matches = comm.findContacts(raw)
        if (matches.isEmpty()) {
            return ActionResult.Failure(
                loc("مخاطبی با نام «$raw» پیدا نکردم.", "I couldn't find a contact named \"$raw\"."),
            )
        }
        val distinct = matches.distinctBy { it.number }
        if (distinct.size > 1) {
            return ActionResult.NeedsChoice(
                prompt = loc("چند مخاطب با این نام پیدا شد:", "I found several contacts:"),
                choices = distinct.mapIndexed { index, match ->
                    Choice(
                        id = match.number,
                        label = "${match.name} (${match.number})",
                        secondary = if (index == 0) null else null,
                    )
                },
                token = UUID.randomUUID().toString(),
            )
        }
        return action(distinct.first())
    }

    private fun openCamera(spec: CommandSpec): ActionResult {
        val action = spec.intentAction
            ?: if (spec.intentUri == "selfie") {
                MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
            } else {
                MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
            }
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            ActionResult.Success(
                loc(
                    if (spec.intentUri == "selfie") {
                        "دوربین باز شد؛ انتخاب لنز جلو به برنامه دوربین دستگاه بستگی دارد."
                    } else {
                        "دوربین باز شد."
                    },
                    if (spec.intentUri == "selfie") {
                        "Camera opened; switching to the front lens depends on the device camera app."
                    } else {
                        "Camera opened."
                    },
                ),
                autoDismiss = false,
            )
        } catch (error: Exception) {
            try {
                context.startActivity(
                    Intent(MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                ActionResult.Success(loc("دوربین باز شد.", "Camera opened."), autoDismiss = false)
            } catch (second: Exception) {
                ActionResult.Failure(loc("دوربین در دسترس نیست.", "The camera isn't available."))
            }
        }
    }

    private fun search(provider: SearchProvider, query: String): ActionResult {
        val encoded = Uri.encode(query)
        val uri = when (provider) {
            SearchProvider.WEB -> "https://www.google.com/search?q=$encoded"
            SearchProvider.IMAGES -> "https://www.google.com/search?tbm=isch&q=$encoded"
            SearchProvider.VIDEOS -> "https://www.youtube.com/results?search_query=$encoded"
            SearchProvider.NEWS -> "https://news.google.com/search?q=$encoded"
            SearchProvider.SHOPPING -> "https://www.google.com/search?tbm=shop&q=$encoded"
            SearchProvider.PLAY_STORE -> "https://play.google.com/store/search?q=$encoded"
            SearchProvider.WIKIPEDIA -> "https://fa.wikipedia.org/wiki/Special:Search?search=$encoded"
            SearchProvider.TRANSLATE -> "https://translate.google.com/?text=$encoded"
            SearchProvider.YOUTUBE -> "https://www.youtube.com/results?search_query=$encoded"
            SearchProvider.MAPS -> "https://www.google.com/maps/search/?api=1&query=$encoded"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (provider == SearchProvider.YOUTUBE) {
            intent.setPackage("com.google.android.youtube")
        }
        return try {
            context.startActivity(intent)
            ActionResult.Success(loc("جستجو برای «$query» باز شد.", "Searching for \"$query\"."), autoDismiss = false)
        } catch (error: Exception) {
            return try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                ActionResult.Success(loc("در مرورگر جستجو شد.", "Opened the search in the browser."))
            } catch (second: Exception) {
                ActionResult.Failure(loc("جستجو باز نشد.", "Couldn't open the search."))
            }
        }
    }

    private fun openUrl(spec: CommandSpec, intent: AssistantIntent): ActionResult {
        val template = spec.intentUri
        val query = intent.entities.query
        val url = intent.entities.url
            ?: template?.replace("{query}", Uri.encode(query ?: ""))
            ?: query?.let { "https://www.google.com/search?q=${Uri.encode(it)}" }
            ?: return ActionResult.Failure(loc("چه سایتی؟", "Which website?"))
        val normalized = if (url.startsWith("http") || url.contains("://")) url else "https://$url"
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ActionResult.Success(
                loc("سایت باز شد.", "Website opened."),
                autoDismiss = false,
            )
        } catch (error: Exception) {
            ActionResult.Failure(loc("سایت باز نشد.", "Couldn't open the website."))
        }
    }

    private fun mismatch(capability: Capability): ActionResult = ActionResult.NeedsPermission(
        capability,
        loc(
            "برای این کار به ${permissions.label(capability).fa} نیاز دارم.",
            "I need ${permissions.label(capability).en} for that.",
        ),
    )

    @Suppress("unused")
    private fun percentOf(value: Int): String = String.format(Locale.US, "%d%%", value)
}
