package com.hyoo.assistant.assistant

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.AssistantIntent
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Entities
import com.hyoo.assistant.domain.model.IntentSource
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.Loc
import com.hyoo.assistant.domain.model.TriggerSet
import com.hyoo.assistant.domain.registry.CommandRegistry
import com.hyoo.assistant.nlp.PersianNormalizer

/**
 * Short-lived conversational memory: what app was just opened, the last action,
 * and a few pronoun rules ("search Minecraft" after YouTube, "cancel it" after a
 * timer). Nothing here is persisted.
 */
class ContextManager {

    private data class Snapshot(
        val intent: AssistantIntent,
        val at: Long,
        val appPackage: String? = null,
        val appLabel: String? = null,
    )

    private var last: Snapshot? = null

    fun record(
        intent: AssistantIntent,
        appPackage: String? = null,
        appLabel: String? = null,
    ) {
        last = Snapshot(intent, System.currentTimeMillis(), appPackage, appLabel)
    }

    fun lastIntent(maxAgeMs: Long = 180_000): AssistantIntent? {
        val snapshot = last ?: return null
        return if (System.currentTimeMillis() - snapshot.at <= maxAgeMs) snapshot.intent else null
    }

    fun lastApp(maxAgeMs: Long = 300_000): Triple<String, String?, Long>? {
        val snapshot = last ?: return null
        if (System.currentTimeMillis() - snapshot.at > maxAgeMs) return null
        val pkg = snapshot.appPackage ?: return null
        return Triple(pkg, snapshot.appLabel, snapshot.at)
    }

    fun clear() {
        last = null
    }

    /** Turns a pronoun-only follow-up into a concrete intent when confident. */
    fun derive(text: String, lang: Lang, registry: CommandRegistry): AssistantIntent? {
        val normalized = PersianNormalizer.normalize(text)
        if (normalized.isBlank()) return null
        val tokens = normalized.split(' ')
        val snapshot = last ?: return null
        if (System.currentTimeMillis() - snapshot.at > 180_000) return null

        val isCancel = tokens.any {
            it in setOf("لغو", "کنسل", "متوقف", "بسه", "cancel", "stop", "nevermind")
        } || normalized.contains("لغو کن") || normalized.contains("never mind")
        val hasPronoun = tokens.any { it in setOf("اون", "همون", "همونو", "اش", "it", "that", "this") }
        if (isCancel && hasPronoun && snapshot.intent.spec.action == ActionKind.SET_TIMER) {
            registry.get("timer.cancel")?.let {
                return AssistantIntent(it, Entities(), text, lang, 0.95f, IntentSource.LOCAL)
            }
        }
        if (isCancel && snapshot.intent.spec.action == ActionKind.SET_TIMER) {
            registry.get("timer.cancel")?.let {
                return AssistantIntent(it, Entities(), text, lang, 0.9f, IntentSource.LOCAL)
            }
        }

        val isSearch = tokens.any { it in setOf("جستجو", "سرچ", "search", "find", "پیدا") }
        val youtube = snapshot.appPackage?.contains("youtube") == true ||
            snapshot.appLabel?.contains("YouTube", ignoreCase = true) == true
        if (isSearch && youtube) {
            val query = PersianNormalizer.residualTokens(tokens, setOf("search", "جستجو", "سرچ", "find", "پیدا"))
                .joinToString(" ")
            registry.get("media.youtube.search")?.let { spec ->
                return AssistantIntent(
                    spec = spec,
                    entities = Entities(query = query.ifBlank { null }),
                    utterance = text,
                    lang = lang,
                    confidence = 0.9f,
                    source = IntentSource.LOCAL,
                )
            }
        }

        val reopens = normalized in setOf("بازش کن", "باز کن", "open it", "open that", "بازش")
        if (reopens && snapshot.appPackage != null) {
            val spec = dynamicOpenApp(snapshot.appPackage, snapshot.appLabel ?: snapshot.appPackage)
            return AssistantIntent(spec, Entities(), text, lang, 0.9f, IntentSource.LOCAL)
        }
        return null
    }

    fun dynamicOpenApp(packageName: String, label: String): CommandSpec = CommandSpec(
        id = "dynamic.open.$packageName",
        category = CommandCategory.APPS,
        action = ActionKind.OPEN_APP,
        title = Loc(label, label),
        examples = emptyList(),
        triggers = TriggerSet(),
        appPackageCandidates = listOf(packageName),
        appLabel = Loc(label, label),
    )
}
