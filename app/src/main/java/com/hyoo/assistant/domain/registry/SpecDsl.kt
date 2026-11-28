package com.hyoo.assistant.domain.registry

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Feature
import com.hyoo.assistant.domain.model.GlobalAction
import com.hyoo.assistant.domain.model.InfoKey
import com.hyoo.assistant.domain.model.Loc
import com.hyoo.assistant.domain.model.MediaAction
import com.hyoo.assistant.domain.model.MediaCollection
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.RingerMode
import com.hyoo.assistant.domain.model.SafetyLevel
import com.hyoo.assistant.domain.model.SearchProvider
import com.hyoo.assistant.domain.model.SettingsPage
import com.hyoo.assistant.domain.model.State
import com.hyoo.assistant.domain.model.TriggerSet
import com.hyoo.assistant.domain.model.UiOperation
import com.hyoo.assistant.domain.model.VolumeStream

/**
 * Small builder so catalog files stay declarative.
 *
 * Trigger syntax: groups separated by `;`, synonyms separated by `|`.
 * Every group must appear in the utterance for the command to match, which
 * keeps "turn off wifi" from matching "turn on wifi".
 */
class SpecBuilder(
    private val id: String,
    private val category: CommandCategory,
    private val action: ActionKind,
    private val faTitle: String,
    private val enTitle: String,
) {
    var safety: SafetyLevel = SafetyLevel.SAFE
    var feature: Feature? = null
    var targetState: State? = null
    var page: SettingsPage? = null
    var stream: VolumeStream? = null
    var infoKey: InfoKey? = null
    var mediaAction: MediaAction? = null
    var globalAction: GlobalAction? = null
    var mediaCollection: MediaCollection? = null
    var searchProvider: SearchProvider? = null
    var ringerMode: RingerMode? = null
    var timeoutSeconds: Int? = null
    var step: Int? = null
    var appPackageCandidates: List<String> = emptyList()
    var intentAction: String? = null
    var intentUri: String? = null
    var intentPackage: String? = null
    var appLabel: Loc? = null
    var destructive: Boolean = false
    var routineKey: String? = null
    var uiOp: UiOperation? = null

    private val requiredParams = mutableListOf<ParamType>()
    private val capabilities = mutableSetOf<Capability>()
    private val faTriggers = mutableListOf<String>()
    private val enTriggers = mutableListOf<String>()
    private val faForbidden = mutableListOf<String>()
    private val enForbidden = mutableListOf<String>()
    private val examplesList = mutableListOf<Loc>()

    fun fa(vararg phrases: String) { faTriggers += phrases }
    fun en(vararg phrases: String) { enTriggers += phrases }
    fun forbidFa(vararg phrases: String) { faForbidden += phrases }
    fun forbidEn(vararg phrases: String) { enForbidden += phrases }
    fun example(vararg examples: Loc) { examplesList += examples }
    fun exampleFa(vararg examples: String) { examplesList += examples.map { Loc(it, "") } }
    fun exampleEn(vararg examples: String) { examplesList += examples.map { Loc("", it) } }
    fun requireParam(vararg params: ParamType) { requiredParams += params }
    fun needs(vararg caps: Capability) { capabilities += caps }

    fun build(): CommandSpec {
        require(faTriggers.isNotEmpty() || enTriggers.isNotEmpty()) { "Command $id has no triggers" }
        val faExamples = examplesList.filter { it.fa.isNotBlank() }.map { Loc(it.fa, it.en) }
        val enExamples = examplesList.filter { it.en.isNotBlank() }
        val examples = (faExamples + enExamples).ifEmpty { listOf(Loc(faTitle, enTitle)) }
        return CommandSpec(
            id = id,
            category = category,
            action = action,
            title = Loc(faTitle, enTitle),
            examples = examples,
            triggers = TriggerSet(
                fa = faTriggers.toList(),
                en = enTriggers.toList(),
                forbiddenFa = faForbidden.toList(),
                forbiddenEn = enForbidden.toList(),
            ),
            safety = safety,
            requiredParams = requiredParams.toList(),
            capabilities = capabilities.toSet(),
            feature = feature,
            targetState = targetState,
            page = page,
            stream = stream,
            infoKey = infoKey,
            mediaAction = mediaAction,
            globalAction = globalAction,
            mediaCollection = mediaCollection,
            searchProvider = searchProvider,
            ringerMode = ringerMode,
            timeoutSeconds = timeoutSeconds,
            step = step,
            appPackageCandidates = appPackageCandidates,
            intentAction = intentAction,
            intentUri = intentUri,
            intentPackage = intentPackage,
            appLabel = appLabel,
            destructive = destructive,
            routineKey = routineKey,
            uiOp = uiOp,
        )
    }
}

internal fun spec(
    id: String,
    category: CommandCategory,
    action: ActionKind,
    faTitle: String,
    enTitle: String,
    block: SpecBuilder.() -> Unit,
): CommandSpec = SpecBuilder(id, category, action, faTitle, enTitle).apply(block).build()

internal fun pluralize(lang: String, count: Int, singular: String, plural: String): String =
    if (count == 1) singular else plural
