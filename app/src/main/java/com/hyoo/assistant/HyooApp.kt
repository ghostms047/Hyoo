package com.hyoo.assistant

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.hyoo.assistant.automation.AutomationBridge
import com.hyoo.assistant.automation.MessagingAutomator
import com.hyoo.assistant.data.db.HyooDatabase
import com.hyoo.assistant.data.prefs.SettingsStore
import com.hyoo.assistant.data.repo.CustomPhraseRepository
import com.hyoo.assistant.data.repo.FavoriteRepository
import com.hyoo.assistant.data.repo.HistoryRepository
import com.hyoo.assistant.data.repo.RoutineRepository
import com.hyoo.assistant.domain.model.AssistantSettings
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.registry.CommandRegistry
import com.hyoo.assistant.assistant.AssistantEngine
import com.hyoo.assistant.assistant.ContextManager
import com.hyoo.assistant.nlp.EntityExtractor
import com.hyoo.assistant.nlp.IntentMatcher
import com.hyoo.assistant.nlp.ai.AiNlpBackend
import com.hyoo.assistant.service.accessibility.AccessibilityAutomationBridge
import com.hyoo.assistant.speech.TtsEngine
import com.hyoo.assistant.speech.tts.TtsCatalog
import com.hyoo.assistant.system.ActionExecutor
import com.hyoo.assistant.system.DeviceFactsProvider
import com.hyoo.assistant.system.QuickTileController
import com.hyoo.assistant.system.VpnController
import com.hyoo.assistant.system.AppController
import com.hyoo.assistant.system.ClockCalendarController
import com.hyoo.assistant.system.CommunicationController
import com.hyoo.assistant.system.DeviceController
import com.hyoo.assistant.system.FilesController
import com.hyoo.assistant.system.LocationController
import com.hyoo.assistant.system.DeviceIndex
import com.hyoo.assistant.system.MediaSessionBridge
import com.hyoo.assistant.system.MusicController
import com.hyoo.assistant.system.NotificationStore
import com.hyoo.assistant.system.PermissionManager
import com.hyoo.assistant.system.SystemInfoProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Manual dependency container. Deliberately lightweight: no annotation
 * processor, fast cold start, and every component is explicit.
 */
class AppContainer(val application: Application) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settingsStore = SettingsStore(application)
    private val database = HyooDatabase.build(application)

    val registry: CommandRegistry = CommandRegistry.DEFAULT
    val permissions = PermissionManager(application)
    private val device = DeviceController(application)
    private val apps = AppController(application)
    private val communication = CommunicationController(application, permissions)
    private val media = MediaSessionBridge(application)
    val music = MusicController(application, permissions)
    private val notifications = NotificationStore(application, permissions)
    private val clock = ClockCalendarController(application, permissions)
    private val files = FilesController(application, permissions)
    private val location = LocationController(application, permissions)
    private val info = SystemInfoProvider(application, permissions, device, apps, files)

    /** Interface automation goes through the user-enabled accessibility service. */
    val automationBridge: AutomationBridge = AccessibilityAutomationBridge(application)
    val vpnController = VpnController(application, apps)
    val quickTiles = QuickTileController(application, apps)
    private val messagingAutomator = MessagingAutomator(apps) { automationBridge }
    private val factsProvider = DeviceFactsProvider(application, permissions)

    /** Apps, files, songs and playlists scanned once so search is instant. */
    val index = DeviceIndex(apps, files, music) {
        permissions.has(Capability.MEDIA_AUDIO) || permissions.has(Capability.MEDIA_IMAGES)
    }

    val historyRepository = HistoryRepository(database.historyDao())
    val routineRepository = RoutineRepository(database.routineDao())
    val favoriteRepository = FavoriteRepository(database.favoriteDao())
    val customPhraseRepository = CustomPhraseRepository(database.customPhraseDao())

    private val _settings = MutableStateFlow(AssistantSettings())
    val settings: StateFlow<AssistantSettings> = _settings

    val tts = TtsEngine(application)
    val ttsCatalog = TtsCatalog(application)

    private val extractor = EntityExtractor()
    val matcher = IntentMatcher(registry)
    private val contextManager = ContextManager()
    private val aiBackend = AiNlpBackend { _settings.value }

    val executor = ActionExecutor(
        context = application,
        permissions = permissions,
        device = device,
        apps = apps,
        comm = communication,
        media = media,
        music = music,
        notifications = notifications,
        clock = clock,
        files = files,
        location = location,
        info = info,
        vpn = vpnController,
        tiles = quickTiles,
        messaging = messagingAutomator,
        automation = automationBridge,
        facts = factsProvider,
        settingsProvider = { _settings.value },
        savePreferredVpn = { packageName -> settingsStore.setPreferredVpn(packageName) },
    )

    val engine = AssistantEngine(
        registry = registry,
        matcher = matcher,
        extractor = extractor,
        executor = executor,
        contextManager = contextManager,
        aiBackend = aiBackend,
        apps = apps,
        routines = routineRepository,
        customPhrases = customPhraseRepository,
        settingsProvider = { _settings.value },
        automation = { automationBridge },
        facts = { factsProvider.facts() },
    )

    init {
        scope.launch {
            settingsStore.settings.collect { _settings.value = it }
        }
        createNotificationChannel()
        index.requestScan(force = true)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = application.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            FLOATING_CHANNEL_ID,
            "Floating assistant",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Keeps the Hyoo bubble available over other apps."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val FLOATING_CHANNEL_ID = "hyoo_floating"
    }
}

class HyooApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
