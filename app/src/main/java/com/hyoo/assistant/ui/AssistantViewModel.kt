package com.hyoo.assistant.ui

import android.content.IntentSender
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.data.repo.Routine
import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.AiMode
import com.hyoo.assistant.domain.model.AssistantIntent
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Choice
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.HistoryItem
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.LanguageMode
import com.hyoo.assistant.domain.model.Loc
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.Verbosity
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.assistant.Interpretation
import com.hyoo.assistant.domain.model.SpeechMode
import com.hyoo.assistant.speech.SpeechAvailability
import com.hyoo.assistant.speech.SpeechEngine
import com.hyoo.assistant.speech.SpeechEvent
import com.hyoo.assistant.speech.TtsStatus
import com.hyoo.assistant.speech.tts.TtsEngineOption
import com.hyoo.assistant.speech.tts.TtsRanking
import com.hyoo.assistant.speech.tts.TtsVoiceOption
import com.hyoo.assistant.system.PermissionStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime

sealed interface AssistStage {
    data object Idle : AssistStage
    data class Listening(val partial: String = "") : AssistStage
    data class Working(val label: Loc? = null) : AssistStage
    data class Responding(
        val message: Loc,
        val detail: Loc? = null,
        val success: Boolean = true,
        val autoDismiss: Boolean = true,
    ) : AssistStage
    data class AskingConfirm(val prompt: Loc, val detail: Loc? = null) : AssistStage
    data class AskingParam(val prompt: Loc) : AssistStage
    data class AskingChoice(val prompt: Loc, val choices: List<Choice>) : AssistStage
    data class NeedsPermission(val capability: Capability, val message: Loc) : AssistStage
    data class Unknown(val suggestions: List<CommandSpec>) : AssistStage
}

data class AssistUiState(
    val stage: AssistStage = AssistStage.Idle,
    val transcript: String = "",
    val lang: Lang = Lang.EN,
    val settings: com.hyoo.assistant.domain.model.AssistantSettings =
        com.hyoo.assistant.domain.model.AssistantSettings(),
    val history: List<HistoryItem> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val suggestions: List<CommandSpec> = emptyList(),
    val micActive: Boolean = false,
    val micAvailable: Boolean = true,
    val micGranted: Boolean = true,
    val speaking: Boolean = false,
    val speechStatus: SpeechAvailability = SpeechAvailability(),
    val ttsStatus: TtsStatus = TtsStatus(),
    val ttsEngines: List<TtsEngineOption> = emptyList(),
    val persianVoices: List<TtsVoiceOption> = emptyList(),
    val englishVoices: List<TtsVoiceOption> = emptyList(),
    val voiceLoading: Boolean = false,
    val statuses: List<PermissionStatus> = emptyList(),
    val pendingDeleteToken: String? = null,
    val defaultAssistant: Boolean = false,
    val routineReport: com.hyoo.assistant.automation.RoutineReport? = null,
    val routineRunning: Boolean = false,
    val recording: Boolean = false,
    val recordedSteps: Int = 0,
)

class AssistantViewModel(private val container: AppContainer) : ViewModel() {

    private val speech = SpeechEngine(container.application)
    private val tts = container.tts

    private val _state = MutableStateFlow(AssistUiState())
    val state: StateFlow<AssistUiState> = _state.asStateFlow()

    private var pendingIntent: AssistantIntent? = null
    private var awaiting: Pair<AssistantIntent, ParamType>? = null
    private var awaitingPrompt: Loc? = null
    private var lastAutoDismiss = true
    private var speechJob: Job? = null

    init {
        viewModelScope.launch {
            container.settings.collect { settings ->
                _state.update {
                    it.copy(
                        settings = settings,
                        lang = resolveLang(settings),
                        micGranted = container.permissions.has(Capability.MICROPHONE),
                        micAvailable = speech.isAvailable(),
                        defaultAssistant = container.permissions.isDefaultAssistant(),
                        speechStatus = speech.refreshAvailability(
                            settings.offlineSpeechOnly,
                            settings.allowOnlineSpeech,
                        ),
                    )
                }
                container.tts.configure(
                    settings.ttsEngine,
                    settings.ttsPersianVoice,
                    settings.ttsEnglishVoice,
                    settings.ttsAutoLanguage,
                )
                refreshSuggestions()
            }
        }
        viewModelScope.launch {
            container.tts.speaking.collect { speaking ->
                _state.update { it.copy(speaking = speaking) }
            }
        }
        viewModelScope.launch {
            container.tts.status.collect { status ->
                _state.update { it.copy(ttsStatus = status) }
            }
        }
        viewModelScope.launch {
            speech.availability.collect { availability ->
                _state.update { it.copy(speechStatus = availability) }
            }
        }
        viewModelScope.launch {
            container.historyRepository.observe(30).collect { history ->
                _state.update { it.copy(history = history) }
            }
        }
        viewModelScope.launch {
            container.favoriteRepository.ids.collect { favorites ->
                _state.update { it.copy(favorites = favorites) }
                refreshSuggestions()
            }
        }
        viewModelScope.launch {
            com.hyoo.assistant.automation.RoutineRecorder.steps.collect { steps ->
                _state.update { current -> current.copy(recordedSteps = steps.size) }
            }
        }
        refreshPermissions()
        refreshSuggestions()
        refreshTtsCatalog()
    }

    private fun resolveLang(settings: com.hyoo.assistant.domain.model.AssistantSettings): Lang =
        when (settings.languageMode) {
            LanguageMode.FA -> Lang.FA
            LanguageMode.EN -> Lang.EN
            LanguageMode.AUTO -> {
                val language = container.application.resources.configuration.locales[0].language
                if (language == "fa") Lang.FA else Lang.EN
            }
        }

    fun refreshPermissions() {
        _state.update {
            it.copy(
                statuses = container.permissions.statuses(),
                micGranted = container.permissions.has(Capability.MICROPHONE),
                defaultAssistant = container.permissions.isDefaultAssistant(),
                micAvailable = speech.isAvailable(),
                speechStatus = speech.refreshAvailability(
                    _state.value.settings.offlineSpeechOnly,
                    _state.value.settings.allowOnlineSpeech,
                ),
            )
        }
    }

    /** Re-reads installed TTS engines and their Persian/English voices. */
    fun refreshTtsCatalog() {
        viewModelScope.launch {
            _state.update { it.copy(voiceLoading = true) }
            val engines = container.ttsCatalog.engines()
            val selected = engines.firstOrNull { it.name == _state.value.settings.ttsEngine }
                ?: engines.firstOrNull { it.isDefault }
                ?: engines.firstOrNull()
            val voices = if (selected != null) {
                container.ttsCatalog.voices(selected.name, selected.label)
            } else {
                emptyList()
            }
            _state.update {
                it.copy(
                    ttsEngines = engines,
                    persianVoices = TtsRanking.persian(voices),
                    englishVoices = TtsRanking.english(voices).take(8),
                    voiceLoading = false,
                )
            }
        }
    }

    fun refreshSuggestions() {
        val lang = _state.value.lang
        val hour = LocalTime.now().hour
        val ids = when (hour) {
            in 5..10 -> listOf(
                "calendar.today", "info.battery.percent", "alarm.set", "device.brightness.up",
            )
            in 11..16 -> listOf(
                "device.wifi.off", "timer.quick.10", "media.photos.recent", "maps.navigate",
            )
            in 17..21 -> listOf(
                "device.dnd.on", "device.brightness.down", "media.play", "calendar.tomorrow",
            )
            else -> listOf(
                "device.ringer.silent", "alarm.set", "device.flashlight.on", "media.pause",
            )
        }
        val favoriteSpecs = _state.value.favorites.mapNotNull { container.registry.get(it) }
        val suggestions = (favoriteSpecs + ids.mapNotNull { container.registry.get(it) })
            .distinctBy { it.id }
            .take(4)
        _state.update { it.copy(suggestions = suggestions) }
        if (suggestions.isNotEmpty() && lang == Lang.FA) Unit
    }

    // ---------------------------------------------------------------- voice

    fun toggleMic() {
        if (_state.value.stage is AssistStage.Listening || _state.value.micActive) {
            stopListening()
        } else {
            startListening()
        }
    }

    fun startListening() {
        if (!container.permissions.has(Capability.MICROPHONE)) {
            _state.update {
                it.copy(
                    stage = AssistStage.NeedsPermission(
                        Capability.MICROPHONE,
                        loc(
                            "برای شنیدن به اجازه میکروفون نیاز دارم.",
                            "I need microphone permission to listen.",
                        ),
                    ),
                    micGranted = false,
                )
            }
            return
        }
        if (!speech.isAvailable()) {
            _state.update {
                it.copy(
                    stage = AssistStage.Responding(
                        loc("تشخیص گفتار روی این دستگاه در دسترس نیست.", "Speech recognition isn't available on this device."),
                        success = false,
                        autoDismiss = false,
                    ),
                )
            }
            return
        }
        tts.stop()
        pendingIntent = null
        awaiting = null
        _state.update {
            it.copy(
                stage = AssistStage.Listening(),
                transcript = "",
                micActive = true,
                pendingDeleteToken = null,
            )
        }
        val speechSettings = _state.value.settings
        speech.start(
            lang = _state.value.lang,
            offlineOnly = speechSettings.offlineSpeechOnly,
            onlineAllowed = speechSettings.allowOnlineSpeech,
        ) { event ->
            when (event) {
                SpeechEvent.Ready -> Unit
                is SpeechEvent.RmsChanged -> Unit
                is SpeechEvent.Partial -> {
                    _state.update { current ->
                        if (current.stage is AssistStage.Listening) {
                            current.copy(stage = AssistStage.Listening(event.text), transcript = event.text)
                        } else {
                            current
                        }
                    }
                }
                is SpeechEvent.Final -> {
                    _state.update { it.copy(micActive = false) }
                    submit(event.text)
                }
                is SpeechEvent.Failed -> {
                    val (fa, en) = SpeechEngine.messageFor(event.code, _state.value.lang)
                    _state.update { current ->
                        current.copy(
                            micActive = false,
                            stage = AssistStage.Responding(
                                loc(fa, en),
                                success = false,
                                autoDismiss = false,
                            ),
                        )
                    }
                }
                is SpeechEvent.Unavailable -> {
                    _state.update {
                        it.copy(
                            micActive = false,
                            micAvailable = false,
                            speechStatus = event.availability,
                            stage = AssistStage.Responding(
                                loc(
                                    "تشخیص گفتار آفلاین روی این دستگاه در دسترس نیست. می‌توانی تایپ کنی یا در تنظیمات صدا شناخت آنلاین را روشن کنی.",
                                    "Offline speech recognition isn't available on this device. Type instead, or enable online recognition in voice settings.",
                                ),
                                success = false,
                                autoDismiss = false,
                            ),
                        )
                    }
                }
                SpeechEvent.End -> _state.update { it.copy(micActive = false) }
            }
        }
    }

    fun stopListening() {
        speech.stop()
        _state.update {
            if (it.stage is AssistStage.Listening) it.copy(stage = AssistStage.Idle, micActive = false) else it.copy(micActive = false)
        }
    }

    // ------------------------------------------------------------- pipeline

    fun submit(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        tts.stop()
        _state.update { it.copy(transcript = trimmed, stage = AssistStage.Working(), pendingDeleteToken = null) }

        val currentAwait = awaiting
        if (currentAwait != null) {
            val (intent, param) = currentAwait
            val updated = container.engine.answerParam(intent, param, trimmed)
            if (updated == null) {
                _state.update {
                    it.copy(
                        stage = AssistStage.AskingParam(
                            awaitingPrompt ?: loc("مقدار درست را بگو.", "Please say a valid value."),
                        ),
                    )
                }
                return
            }
            awaiting = null
            awaitingPrompt = null
            executeIntent(updated)
            return
        }

        viewModelScope.launch {
            when (val interpretation = container.engine.interpret(trimmed, _state.value.lang)) {
                is Interpretation.Ready -> executeIntent(interpretation.intent)
                is Interpretation.Confirm -> {
                    pendingIntent = interpretation.intent
                    _state.update { it.copy(stage = AssistStage.AskingConfirm(interpretation.prompt, interpretation.detail)) }
                    speak(interpretation.prompt.get(_state.value.lang), important = false)
                }
                is Interpretation.AskParam -> {
                    awaiting = interpretation.intent to interpretation.param
                    awaitingPrompt = interpretation.prompt
                    _state.update { it.copy(stage = AssistStage.AskingParam(interpretation.prompt)) }
                    speak(interpretation.prompt.get(_state.value.lang), important = false)
                }
                is Interpretation.Unknown -> {
                    _state.update {
                        it.copy(stage = AssistStage.Unknown(interpretation.suggestions))
                    }
                    speak(
                        if (interpretation.suggestions.isEmpty()) {
                            loc("این دستور را نمی‌شناسم.", "I don't know that command yet.").get(_state.value.lang)
                        } else {
                            loc("منظورت یکی از این‌ها بود؟", "Did you mean one of these?").get(_state.value.lang)
                        },
                        important = false,
                    )
                    record(trimmed, "unsupported", null, false, _state.value.lang)
                }
            }
        }
    }

    private fun executeIntent(intent: AssistantIntent) {
        _state.update { it.copy(stage = AssistStage.Working(intent.spec.title)) }
        viewModelScope.launch {
            val result = container.engine.execute(intent, _state.value.lang)
            handleResult(result, intent)
        }
    }

    private fun handleResult(result: ActionResult, intent: AssistantIntent) {
        val lang = _state.value.lang
        when (result) {
            is ActionResult.Success -> {
                lastAutoDismiss = result.autoDismiss
                _state.update {
                    it.copy(
                        stage = AssistStage.Responding(
                            result.message,
                            result.detail,
                            success = true,
                            autoDismiss = result.autoDismiss,
                        ),
                    )
                }
                speak(buildSpoken(result.message, result.detail))
                record(intent.utterance, result.message.get(lang), intent.spec.id, true, lang)
            }
            is ActionResult.NeedsPermission -> {
                _state.update { it.copy(stage = AssistStage.NeedsPermission(result.capability, result.message)) }
                speak(result.message.get(lang))
                record(intent.utterance, result.message.get(lang), intent.spec.id, false, lang)
            }
            is ActionResult.NeedsChoice -> {
                pendingIntent = intent
                _state.update { it.copy(stage = AssistStage.AskingChoice(result.prompt, result.choices)) }
                speak(result.prompt.get(lang), important = false)
            }
            is ActionResult.PendingSystemConfirm -> {
                _state.update {
                    it.copy(
                        stage = AssistStage.Responding(result.message, success = true, autoDismiss = false),
                        pendingDeleteToken = result.token,
                    )
                }
                speak(result.message.get(lang))
                record(intent.utterance, result.message.get(lang), intent.spec.id, true, lang)
            }
            is ActionResult.Unsupported -> {
                _state.update {
                    it.copy(
                        stage = AssistStage.Responding(result.message, success = false, autoDismiss = false),
                    )
                }
                speak(result.message.get(lang))
                record(intent.utterance, result.message.get(lang), intent.spec.id, false, lang)
            }
            is ActionResult.Failure -> {
                _state.update {
                    it.copy(
                        stage = AssistStage.Responding(result.message, success = false, autoDismiss = false),
                    )
                }
                speak(result.message.get(lang))
                record(intent.utterance, result.message.get(lang), intent.spec.id, false, lang)
            }
        }
    }

    fun confirmPending() {
        val intent = pendingIntent ?: return
        pendingIntent = null
        executeIntent(intent)
    }

    fun cancelPending() {
        pendingIntent = null
        awaiting = null
        awaitingPrompt = null
        tts.stop()
        _state.update { it.copy(stage = AssistStage.Idle, transcript = "") }
    }

    fun choose(choice: Choice) {
        val intent = pendingIntent ?: return
        pendingIntent = null
        when {
            choice.id.startsWith(APP_CHOICE_PREFIX) -> {
                val packageName = choice.id.removePrefix(APP_CHOICE_PREFIX)
                viewModelScope.launch {
                    val result = container.executor.openAppPackage(packageName)
                    handleResult(result, intent)
                }
            }
            choice.id.startsWith(VPN_CHOICE_PREFIX) -> {
                val packageName = choice.id.removePrefix(VPN_CHOICE_PREFIX)
                viewModelScope.launch {
                    val result = container.executor.choosePreferredVpn(packageName)
                    handleResult(result, intent)
                }
            }
            intent.spec.action == ActionKind.SEARCH_FILES || intent.spec.action == ActionKind.OPEN_FILE -> {
                viewModelScope.launch {
                    val result = container.executor.openFileUri(choice.id)
                    handleResult(result, intent)
                }
            }
            else -> executeIntent(intent.copy(entities = intent.entities.copy(contact = choice.id)))
        }
    }

    fun runSpec(spec: CommandSpec) {
        val sample = spec.examples.firstOrNull()?.get(_state.value.lang) ?: spec.title.get(_state.value.lang)
        submit(sample)
    }

    fun runRoutine(routine: Routine) {
        runRoutineInternal(routine, showReport = false)
    }

    /** "Test routine": runs it for real and shows every step's outcome. */
    fun testRoutine(routine: Routine) {
        runRoutineInternal(routine, showReport = true)
    }

    private fun runRoutineInternal(routine: Routine, showReport: Boolean) {
        _state.update {
            it.copy(
                stage = AssistStage.Working(loc("در حال اجرای ${routine.name}", "Running ${routine.name}")),
                routineReport = null,
                routineRunning = true,
            )
        }
        viewModelScope.launch {
            val lang = _state.value.lang
            val report = container.engine.runRoutine(routine, lang)
            val result = if (report.success) {
                ActionResult.Success(report.message(lang), autoDismiss = false)
            } else {
                ActionResult.Failure(report.message(lang))
            }
            _state.update {
                it.copy(
                    routineReport = if (showReport || !report.success) report else null,
                    routineRunning = false,
                )
            }
            handleResult(
                result,
                AssistantIntent(
                    spec = container.registry.get("assistant.routine.run") ?: routineSpecFallback(),
                    entities = com.hyoo.assistant.domain.model.Entities(routineName = routine.name),
                    utterance = routine.name,
                    lang = lang,
                    confidence = 1f,
                    source = com.hyoo.assistant.domain.model.IntentSource.ROUTINE,
                ),
            )
        }
    }

    fun clearRoutineReport() {
        _state.update { it.copy(routineReport = null) }
    }

    private fun routineSpecFallback(): CommandSpec =
        container.registry.commands.first()

    fun dismissResult() {
        tts.stop()
        pendingIntent = null
        awaiting = null
        _state.update { it.copy(stage = AssistStage.Idle, transcript = "", pendingDeleteToken = null) }
    }

    fun prepareDeleteSender(token: String): IntentSender? = container.engine.takePendingDelete(token)

    fun clearDeleteToken() {
        _state.update { it.copy(pendingDeleteToken = null) }
    }

    fun refreshForOverlay() = refreshPermissions()

    // --------------------------------------------------------------- history

    fun clearHistory() {
        viewModelScope.launch { container.historyRepository.clear() }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            container.historyRepository.clear()
            container.customPhraseRepository.clear()
            container.favoriteRepository.clear()
            container.routineRepository.all().forEach { container.routineRepository.delete(it.id) }
            _state.update { it.copy(favorites = emptySet(), history = emptyList()) }
        }
    }

    fun toggleFavorite(spec: CommandSpec) {
        viewModelScope.launch { container.favoriteRepository.toggle(spec.id) }
    }

    fun addCustomPhrase(phrase: String, spec: CommandSpec) {
        if (phrase.isBlank()) return
        viewModelScope.launch { container.customPhraseRepository.add(phrase, spec.id) }
    }

    // -------------------------------------------------------------- routines

    fun createRoutine(name: String, phrase: String) {
        if (name.isBlank()) return
        viewModelScope.launch { container.routineRepository.create(name, phrase.ifBlank { name }) }
    }

    fun addRoutineStep(routineId: Long, spec: CommandSpec) {
        val sample = spec.examples.firstOrNull()?.get(_state.value.lang) ?: spec.title.get(_state.value.lang)
        viewModelScope.launch { container.routineRepository.addStep(routineId, spec.id, sample) }
    }

    fun addAutomationStep(
        routineId: Long,
        kind: com.hyoo.assistant.automation.StepKind,
        target: String,
        matchMode: com.hyoo.assistant.automation.MatchMode,
        input: String,
        timeoutMs: Int,
        retries: Int,
        onFailure: com.hyoo.assistant.automation.StepFailurePolicy,
        condition: String,
    ) {
        viewModelScope.launch {
            container.routineRepository.addAutomationStep(
                routineId = routineId,
                kind = kind,
                target = target,
                matchMode = matchMode,
                input = input,
                timeoutMs = timeoutMs,
                retries = retries,
                onFailure = onFailure,
                condition = condition,
            )
        }
    }

    fun updateRoutineStep(step: com.hyoo.assistant.data.repo.RoutineStep) {
        viewModelScope.launch { container.routineRepository.updateStep(step) }
    }

    fun duplicateRoutine(routineId: Long) {
        viewModelScope.launch { container.routineRepository.duplicate(routineId) }
    }

    // -------------------------------------------------------------- recording

    fun startRecording() {
        if (!container.permissions.has(Capability.ACCESSIBILITY)) {
            _state.update {
                it.copy(
                    stage = AssistStage.NeedsPermission(
                        Capability.ACCESSIBILITY,
                        loc(
                            "برای ضبط روتین باید سرویس دسترس‌پذیری هیو روشن باشد.",
                            "Routine recording needs Hyoo's accessibility service.",
                        ),
                    ),
                )
            }
            return
        }
        com.hyoo.assistant.automation.RoutineRecorder.start()
        _state.update { it.copy(recording = true, recordedSteps = 0) }
    }

    fun stopRecording(name: String) {
        val steps = com.hyoo.assistant.automation.RoutineRecorder.stop()
        _state.update { it.copy(recording = false, recordedSteps = 0) }
        if (steps.isEmpty()) return
        viewModelScope.launch {
            val routineName = name.ifBlank { loc("روتین ضبط‌شده", "Recorded routine").get(_state.value.lang) }
            val id = container.routineRepository.create(routineName, routineName)
            container.routineRepository.addRecordedSteps(
                id,
                steps.mapIndexed { index, recorded ->
                    com.hyoo.assistant.automation.AutomationStep(
                        id = index.toLong(),
                        kind = recorded.kind,
                        target = recorded.target,
                        matchMode = recorded.matchedBy,
                        timeoutMs = 8_000,
                    )
                },
            )
        }
    }

    fun cancelRecording() {
        com.hyoo.assistant.automation.RoutineRecorder.cancel()
        _state.update { it.copy(recording = false, recordedSteps = 0) }
    }

    fun setPreferredVpn(packageName: String) {
        viewModelScope.launch { container.settingsStore.setPreferredVpn(packageName) }
    }

    fun removeRoutineStep(stepId: Long) {
        viewModelScope.launch { container.routineRepository.removeStep(stepId) }
    }

    fun moveRoutineStep(stepId: Long, up: Boolean) {
        viewModelScope.launch { container.routineRepository.moveStep(stepId, up) }
    }

    fun toggleRoutineStep(stepId: Long, enabled: Boolean) {
        viewModelScope.launch { container.routineRepository.toggleStep(stepId, enabled) }
    }

    fun setRoutineEnabled(routineId: Long, enabled: Boolean) {
        viewModelScope.launch { container.routineRepository.setEnabled(routineId, enabled) }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch { container.routineRepository.delete(routineId) }
    }

    // --------------------------------------------------------------- settings

    fun setLanguageMode(mode: LanguageMode) {
        viewModelScope.launch { container.settingsStore.setLanguageMode(mode) }
    }

    fun setSpeechMode(value: SpeechMode) = viewModelScope.launch { container.settingsStore.setSpeechMode(value) }
    fun setTtsRate(value: Float) = viewModelScope.launch { container.settingsStore.setTtsRate(value) }
    fun setTtsPitch(value: Float) = viewModelScope.launch { container.settingsStore.setTtsPitch(value) }
    fun setTtsVolume(value: Float) = viewModelScope.launch { container.settingsStore.setTtsVolume(value) }
    fun setTtsAutoLanguage(value: Boolean) = viewModelScope.launch { container.settingsStore.setTtsAutoLanguage(value) }

    fun setTtsEngine(value: String?) {
        viewModelScope.launch {
            container.settingsStore.setTtsEngine(value)
            container.settingsStore.setTtsPersianVoice(null)
            container.settingsStore.setTtsEnglishVoice(null)
            refreshTtsCatalog()
        }
    }

    fun setTtsPersianVoice(value: String?) =
        viewModelScope.launch { container.settingsStore.setTtsPersianVoice(value) }

    fun setTtsEnglishVoice(value: String?) =
        viewModelScope.launch { container.settingsStore.setTtsEnglishVoice(value) }

    /** Speaks a short sample with the current engine/voice so the user can judge it. */
    fun testVoice() {
        val settings = _state.value.settings
        container.tts.configure(
            settings.ttsEngine,
            settings.ttsPersianVoice,
            settings.ttsEnglishVoice,
            settings.ttsAutoLanguage,
        )
        container.tts.speak(
            text = loc("سلام، من هیو هستم. آماده‌ام.", "Hi, I'm Hyoo. Ready when you are.").get(_state.value.lang),
            lang = _state.value.lang,
            rate = settings.ttsRate,
            pitch = settings.ttsPitch,
            volume = settings.ttsVolume,
            autoLanguage = settings.ttsAutoLanguage,
        )
    }
    fun setVerbosity(value: Verbosity) = viewModelScope.launch { container.settingsStore.setVerbosity(value) }
    fun setAutoDismiss(value: Boolean) = viewModelScope.launch { container.settingsStore.setAutoDismiss(value) }
    fun setConfirmSensitive(value: Boolean) = viewModelScope.launch { container.settingsStore.setConfirmSensitive(value) }
    fun setHighContrast(value: Boolean) = viewModelScope.launch { container.settingsStore.setHighContrast(value) }
    fun setReduceMotion(value: Boolean) = viewModelScope.launch { container.settingsStore.setReduceMotion(value) }
    fun setHaptics(value: Boolean) = viewModelScope.launch { container.settingsStore.setHaptics(value) }
    fun setOfflineSpeechOnly(value: Boolean) = viewModelScope.launch {
        container.settingsStore.setOfflineSpeechOnly(value)
        refreshPermissions()
    }

    fun setAllowOnlineSpeech(value: Boolean) = viewModelScope.launch {
        container.settingsStore.setAllowOnlineSpeech(value)
        refreshPermissions()
    }
    fun setHistoryEnabled(value: Boolean) = viewModelScope.launch { container.settingsStore.setHistoryEnabled(value) }
    fun setAiMode(value: AiMode) = viewModelScope.launch { container.settingsStore.setAiMode(value) }
    fun setAiEndpoint(value: String) = viewModelScope.launch { container.settingsStore.setAiEndpoint(value) }
    fun setAiModel(value: String) = viewModelScope.launch { container.settingsStore.setAiModel(value) }
    fun setAiKey(value: String) {
        container.settingsStore.setAiKey(value)
        viewModelScope.launch { refreshSuggestions() }
    }

    fun setFloatingBubble(value: Boolean) {
        viewModelScope.launch { container.settingsStore.setFloatingBubble(value) }
    }

    // ---------------------------------------------------------------- helpers

    private fun speak(text: String, important: Boolean = true) {
        val settings = _state.value.settings
        if (text.isBlank()) return
        val allowed = when (settings.speechMode) {
            SpeechMode.ALWAYS -> true
            SpeechMode.IMPORTANT -> important
            SpeechMode.SILENT -> false
        }
        if (!allowed) return
        tts.speak(
            text = text,
            lang = _state.value.lang,
            rate = settings.ttsRate,
            pitch = settings.ttsPitch,
            volume = settings.ttsVolume,
            autoLanguage = settings.ttsAutoLanguage,
        )
    }

    private fun buildSpoken(message: Loc, detail: Loc?): String {
        val lang = _state.value.lang
        val verbosity = _state.value.settings.verbosity
        return when {
            verbosity == Verbosity.DETAILED && detail != null ->
                message.get(lang) + " " + detail.get(lang)
            verbosity == Verbosity.SHORT -> message.get(lang).substringBefore('.')
            else -> message.get(lang)
        }
    }

    private fun record(
        utterance: String,
        response: String,
        commandId: String?,
        success: Boolean,
        lang: Lang,
    ) {
        viewModelScope.launch {
            container.historyRepository.record(
                utterance = utterance,
                response = response,
                commandId = commandId,
                success = success,
                lang = lang,
                source = com.hyoo.assistant.domain.model.IntentSource.LOCAL,
                enabled = _state.value.settings.historyEnabled,
            )
        }
    }

    override fun onCleared() {
        speech.destroy()
        tts.stop()
        super.onCleared()
    }

    companion object {
        const val APP_CHOICE_PREFIX = "app:"
        const val VPN_CHOICE_PREFIX = "vpn:"

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AssistantViewModel(container) as T
            }
    }
}
