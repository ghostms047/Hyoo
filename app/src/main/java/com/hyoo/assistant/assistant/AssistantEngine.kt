package com.hyoo.assistant.assistant

import android.content.IntentSender
import com.hyoo.assistant.automation.AutomationBridge
import com.hyoo.assistant.automation.DeviceFacts
import com.hyoo.assistant.automation.RoutineEngine
import com.hyoo.assistant.automation.RoutineReport
import com.hyoo.assistant.data.repo.CustomPhraseRepository
import com.hyoo.assistant.data.repo.Routine
import com.hyoo.assistant.data.repo.RoutineRepository
import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.AssistantIntent
import com.hyoo.assistant.domain.model.AssistantSettings
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Entities
import com.hyoo.assistant.domain.model.IntentSource
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.Loc
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.SafetyLevel
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.CommandRegistry
import com.hyoo.assistant.nlp.DateTimeParser
import com.hyoo.assistant.nlp.EntityExtractor
import com.hyoo.assistant.nlp.IntentMatcher
import com.hyoo.assistant.nlp.PersianNormalizer
import com.hyoo.assistant.nlp.ai.AiNlpBackend
import com.hyoo.assistant.system.ActionExecutor
import com.hyoo.assistant.system.AppController
import java.time.LocalDateTime
import java.time.ZoneId

sealed interface Interpretation {
    data class Ready(val intent: AssistantIntent) : Interpretation
    data class Confirm(val intent: AssistantIntent, val prompt: Loc, val detail: Loc? = null) : Interpretation
    data class AskParam(val intent: AssistantIntent, val param: ParamType, val prompt: Loc) : Interpretation
    data class Unknown(val suggestions: List<CommandSpec>) : Interpretation
}

/**
 * The pipeline: normalize → routines/custom phrases → context → local intent
 * matching → optional AI disambiguation → safety → executor.
 */
class AssistantEngine(
    private val registry: CommandRegistry,
    private val matcher: IntentMatcher,
    private val extractor: EntityExtractor,
    private val executor: ActionExecutor,
    private val contextManager: ContextManager,
    private val aiBackend: AiNlpBackend,
    private val apps: AppController,
    private val routines: RoutineRepository,
    private val customPhrases: CustomPhraseRepository,
    private val settingsProvider: () -> AssistantSettings,
    private val automation: () -> AutomationBridge,
    private val facts: () -> DeviceFacts,
) {

    private val routineEngine = RoutineEngine(
        apps = apps,
        bridgeProvider = automation,
        factsProvider = facts,
        runCommand = { step, lang ->
            val spec = registry.get(step.commandId)
            if (spec == null) {
                ActionResult.Failure(
                    loc(
                        "دستور «${step.commandId}» پیدا نشد.",
                        "Command \"${step.commandId}\" wasn't found.",
                    ),
                )
            } else {
                executor.execute(buildIntent(spec, step.utterance, lang, 1f, IntentSource.ROUTINE), lang)
            }
        },
    )

    suspend fun interpret(text: String, lang: Lang): Interpretation {
        val settings = settingsProvider()
        val normalized = PersianNormalizer.normalize(text)
        if (normalized.isBlank()) return Interpretation.Unknown(emptyList())

        // 1. User routines: name or trigger phrase.
        val userRoutines = runCatching { routines.all() }.getOrDefault(emptyList())
        val routine = userRoutines.firstOrNull { it.enabled && matchesRoutine(it, normalized) }
        if (routine != null) {
            val spec = registry.get("assistant.routine.run")
                ?: return Interpretation.Unknown(emptyList())
            return Interpretation.Ready(
                AssistantIntent(
                    spec = spec,
                    entities = Entities(routineName = routine.name),
                    utterance = text,
                    lang = lang,
                    confidence = 0.98f,
                    source = IntentSource.ROUTINE,
                ),
            )
        }

        // 2. Custom phrases the user taught Hyoo.
        val phrases = runCatching { customPhrases.all() }.getOrDefault(emptyList())
        val custom = phrases.firstOrNull { (phrase, _) ->
            val normalizedPhrase = PersianNormalizer.normalize(phrase)
            normalizedPhrase.isNotBlank() &&
                (normalized == normalizedPhrase || normalized.contains(normalizedPhrase))
        }
        if (custom != null) {
            registry.get(custom.second)?.let { spec ->
                return finalize(buildIntent(spec, text, lang, 0.97f, IntentSource.CUSTOM_PHRASE), settings)
            }
        }

        // 3. Short-lived context (pronouns, last app).
        contextManager.derive(text, lang, registry)?.let { derived ->
            return finalize(derived, settings)
        }

        // 4. Local intent matching.
        var intent: AssistantIntent? = matcher.match(text, lang)?.let { match ->
            buildIntent(match.spec, text, lang, match.score, IntentSource.LOCAL, match.matchedTokens)
        }

        // 4b. Plain app name, e.g. just "تلگرام" or "open Telegram".
        if (intent == null) {
            val app = apps.findByName(text)
            if (app != null) {
                val spec = contextManager.dynamicOpenApp(app.packageName, app.label)
                intent = AssistantIntent(spec, Entities(), text, lang, 0.9f, IntentSource.LOCAL)
            }
        }

        // 5. AI disambiguation only when the local engine is unsure.
        if ((intent == null || intent.confidence < IntentMatcher.LOW_CONFIDENCE) && settings.aiConfigured) {
            val candidates = matcher.suggest(text, lang, 16)
            val ai = aiBackend.interpret(text, lang, candidates)
            if (ai != null) {
                val spec = registry.get(ai.commandId)
                if (spec != null) {
                    val base = buildIntent(spec, text, lang, ai.confidence, IntentSource.AI)
                    intent = base.copy(
                        entities = base.entities.copy(
                            query = ai.query ?: base.entities.query,
                            messageText = ai.message ?: base.entities.messageText,
                        ),
                    )
                }
            }
        }

        if (intent == null) {
            return Interpretation.Unknown(matcher.suggest(text, lang, 3))
        }
        return finalize(intent, settings)
    }

    private fun matchesRoutine(routine: Routine, normalized: String): Boolean {
        val name = PersianNormalizer.normalize(routine.name)
        val phrase = PersianNormalizer.normalize(routine.phrase)
        return (name.isNotBlank() && normalized.contains(name)) ||
            (phrase.isNotBlank() && (normalized.contains(phrase) || phrase.contains(normalized)))
    }

    private fun buildIntent(
        spec: CommandSpec,
        text: String,
        lang: Lang,
        confidence: Float,
        source: IntentSource,
        matchedTokens: Set<String> = emptySet(),
    ): AssistantIntent {
        val entities = extractor.extract(text, spec, matchedTokens, lang, LocalDateTime.now())
        return AssistantIntent(spec, entities, text, lang, confidence, source)
    }

    private fun finalize(intent: AssistantIntent, settings: AssistantSettings): Interpretation {
        val missing = intent.spec.requiredParams.filter { !intent.entities.has(it) }
        if (missing.isNotEmpty()) {
            val param = missing.first()
            return Interpretation.AskParam(intent, param, promptFor(param, intent.lang))
        }
        val lowConfidence = intent.confidence < IntentMatcher.LOW_CONFIDENCE
        if (lowConfidence) {
            return Interpretation.Confirm(
                intent = intent,
                prompt = loc(
                    "منظورت «${intent.spec.title.fa}» بود؟",
                    "Did you mean \"${intent.spec.title.en}\"?",
                ),
                detail = loc(intent.utterance, intent.utterance),
            )
        }
        val needsConfirm = intent.spec.safety == SafetyLevel.CONFIRM && settings.confirmSensitive
        if (needsConfirm) {
            return Interpretation.Confirm(intent, confirmPrompt(intent, intent.lang), confirmDetail(intent, intent.lang))
        }
        return Interpretation.Ready(intent)
    }

    fun answerParam(intent: AssistantIntent, param: ParamType, text: String): AssistantIntent? {
        if (param == ParamType.APP) {
            return intent.copy(entities = intent.entities.copy(appQuery = text.trim(), query = text.trim()))
        }
        val entities = intent.entities
        val now = LocalDateTime.now()
        val updated = when (param) {
            ParamType.CONTACT -> entities.copy(contact = text.trim())
            ParamType.QUERY, ParamType.ROUTINE_NAME -> entities.copy(query = text.trim())
            ParamType.MESSAGE_TEXT -> entities.copy(messageText = text.trim())
            ParamType.URL -> entities.copy(url = text.trim())
            ParamType.PERCENT -> {
                val percent = PersianNormalizer.parsePercent(text)
                    ?: PersianNormalizer.parseNumber(text)
                    ?: return null
                entities.copy(percent = percent.coerceIn(0, 100))
            }
            ParamType.NUMBER -> {
                val number = PersianNormalizer.parseNumber(text) ?: return null
                entities.copy(number = number.toDouble())
            }
            ParamType.DURATION -> {
                val duration = PersianNormalizer.parseDurationMs(text) ?: return null
                entities.copy(durationMs = duration)
            }
            ParamType.TIME -> {
                val parsed = DateTimeParser.parse(text, now) ?: return null
                entities.copy(
                    timeMillis = parsed.toDateTime(now).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                )
            }
            ParamType.STATE, ParamType.APP -> entities
        }
        return intent.copy(entities = updated)
    }

    suspend fun execute(intent: AssistantIntent, lang: Lang): ActionResult = when (intent.spec.action) {
        ActionKind.RUN_ROUTINE -> {
            val key = intent.spec.routineKey
            if (key != null) {
                runBuiltin(key, lang)
            } else {
                val name = intent.entities.routineName.orEmpty()
                executeRoutineByName(name, lang)
            }
        }
        ActionKind.REPEAT_LAST -> {
            val previous = contextManager.lastIntent()
            if (previous == null) {
                ActionResult.Success(loc("دستور قبلی‌ای نیست.", "There's no previous command."))
            } else {
                execute(previous, lang)
            }
        }
        ActionKind.CANCEL_ACTION -> ActionResult.Success(loc("باشه، لغو شد.", "Okay, cancelled."))
        else -> {
            val result = executor.execute(intent, lang)
            val appPackage = intent.spec.appPackageCandidates.firstOrNull()
            val appLabel = intent.spec.appLabel?.get(lang)
            if (intent.spec.action == ActionKind.OPEN_APP && appPackage != null) {
                contextManager.record(intent, appPackage, appLabel ?: intent.spec.title.get(lang))
            } else {
                contextManager.record(intent, contextManager.lastApp()?.first, contextManager.lastApp()?.second)
            }
            result
        }
    }

    suspend fun executeRoutineByName(name: String, lang: Lang): ActionResult {
        val routine = routines.all().firstOrNull {
            it.name.equals(name, ignoreCase = true) || it.phrase.equals(name, ignoreCase = true)
        } ?: return ActionResult.Failure(loc("روتین «$name» پیدا نشد.", "Routine \"$name\" wasn't found."))
        val report = runRoutine(routine, lang)
        return if (report.success) {
            ActionResult.Success(report.message(lang), detail = null, autoDismiss = false)
        } else {
            ActionResult.Failure(report.message(lang))
        }
    }

    /** Runs a routine and returns the per-step report; used by "Test routine". */
    suspend fun runRoutine(routine: Routine, lang: Lang): RoutineReport {
        val enabled = routine.steps.filter { it.enabled }
        if (enabled.isEmpty()) {
            return RoutineReport(
                routine.name,
                listOf(
                    com.hyoo.assistant.automation.StepOutcome(
                        0,
                        routine.name,
                        com.hyoo.assistant.automation.StepStatus.FAIL,
                        loc("این روتین مرحله فعالی ندارد.", "This routine has no enabled steps.").get(lang),
                    ),
                ),
            )
        }
        return routineEngine.run(routine.name, enabled.map { it.toAutomation() }, lang)
    }

    private suspend fun runBuiltin(key: String, lang: Lang): ActionResult {
        data class Step(val specId: String, val entities: Entities = Entities())
        val steps = when (key) {
            "sleep" -> listOf(
                Step("device.dnd.on"),
                Step("device.brightness.set", Entities(percent = 10)),
                Step("media.pause"),
                Step("device.ringer.silent"),
            )
            "morning" -> listOf(
                Step("device.dnd.off"),
                Step("device.brightness.set", Entities(percent = 70)),
                Step("device.ringer.normal"),
                Step("calendar.today"),
            )
            "leaving" -> listOf(
                Step("device.dnd.on"),
                Step("media.pause"),
                Step("device.brightness.max"),
                Step("maps.open"),
            )
            "movie" -> listOf(
                Step("device.dnd.on"),
                Step("device.ringer.silent"),
                Step("device.brightness.set", Entities(percent = 25)),
            )
            "focus" -> listOf(
                Step("device.dnd.on"),
                Step("device.ringer.vibrate"),
                Step("device.brightness.set", Entities(percent = 55)),
            )
            else -> listOf(
                Step("device.brightness.set", Entities(percent = 15)),
                Step("device.dnd.on"),
                Step("media.pause"),
            )
        }
        var done = 0
        for (step in steps) {
            val spec = registry.get(step.specId) ?: continue
            val intent = AssistantIntent(spec, step.entities, spec.title.get(lang), lang, 1f, IntentSource.ROUTINE)
            if (executor.execute(intent, lang) is ActionResult.Success) done++
        }
        val label = when (key) {
            "sleep" -> "حالت خواب" to "Sleep mode"
            "morning" -> "حالت صبح" to "Morning mode"
            "leaving" -> "خروج از خانه" to "Leaving home"
            "movie" -> "حالت فیلم" to "Movie mode"
            "focus" -> "حالت تمرکز" to "Focus mode"
            else -> "حالت شب" to "Night mode"
        }
        return ActionResult.Success(
            loc("${label.first} فعال شد؛ $done کار انجام شد.", "${label.second} is on; $done actions done."),
        )
    }

    fun takePendingDelete(token: String): IntentSender? = executor.takePendingDelete(token)

    private fun promptFor(param: ParamType, lang: Lang): Loc = when (param) {
        ParamType.CONTACT -> loc("با چه کسی؟ اسم مخاطب یا شماره را بگو.", "Who is it? Say a contact name or number.")
        ParamType.QUERY -> loc("دقیقاً چه چیزی؟", "What exactly?")
        ParamType.MESSAGE_TEXT -> loc("متن پیام چه باشد؟", "What should the message say?")
        ParamType.DURATION -> loc("برای چند دقیقه؟", "For how long?")
        ParamType.TIME -> loc("برای چه ساعتی؟", "For what time?")
        ParamType.PERCENT -> loc("چند درصد؟", "What percentage?")
        ParamType.NUMBER -> loc("چه عددی؟", "Which number?")
        ParamType.URL -> loc("چه آدرسی؟", "Which address?")
        ParamType.ROUTINE_NAME -> loc("کدام روتین؟", "Which routine?")
        ParamType.STATE -> loc("روشن یا خاموش؟", "On or off?")
        ParamType.APP -> loc("کدام برنامه؟", "Which app?")
    }

    private fun confirmPrompt(intent: AssistantIntent, lang: Lang): Loc {
        val entities = intent.entities
        val contact = entities.contact
        return when {
            intent.spec.action == ActionKind.SEND_SMS -> loc(
                "پیام «${entities.messageText}» برای ${contact ?: "این مخاطب"} ارسال شود؟",
                "Send \"${entities.messageText}\" to ${contact ?: "this contact"}?",
            )
            intent.spec.action == ActionKind.CALL_CONTACT -> loc(
                "با ${contact ?: "این مخاطب"} تماس گرفته شود؟",
                "Call ${contact ?: "this contact"}?",
            )
            intent.spec.action == ActionKind.UNINSTALL_APP -> loc(
                "${intent.spec.title.fa}؟ این کار برنامه را حذف می‌کند.",
                "${intent.spec.title.en}? This removes the app.",
            )
            intent.spec.action == ActionKind.DELETE_DOWNLOADS -> loc(
                "همه فایل‌های دانلود شده حذف شوند؟ اندروید تأیید نهایی را خودش می‌گیرد.",
                "Delete all downloaded files? Android will ask for final confirmation.",
            )
            intent.spec.action == ActionKind.CALENDAR_DELETE -> loc(
                "این رویداد از تقویم حذف شود؟",
                "Delete this calendar event?",
            )
            intent.spec.action == ActionKind.NOTIFICATIONS_CLEAR -> loc(
                "همه اعلان‌ها پاک شوند؟",
                "Clear all notifications?",
            )
            intent.spec.id.contains(".stop.") -> loc(
                "برنامه متوقف شود؟",
                "Stop the app?",
            )
            else -> loc(
                "«${intent.spec.title.fa}» انجام شود؟",
                "Go ahead with \"${intent.spec.title.en}\"?",
            )
        }
    }

    private fun confirmDetail(intent: AssistantIntent, lang: Lang): Loc? {
        val entities = intent.entities
        return when (intent.spec.action) {
            ActionKind.CALENDAR_CREATE -> entities.query?.let {
                loc("عنوان: $it", "Title: $it")
            }
            ActionKind.SEND_SMS -> loc(
                "به: ${entities.contact}",
                "To: ${entities.contact}",
            )
            ActionKind.CALENDAR_DELETE -> entities.query?.let { loc("رویداد: $it", "Event: $it") }
            else -> null
        }
    }
}
