package com.hyoo.assistant.nlp

import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.registry.CommandRegistry

/**
 * Offline intent matcher. Each spec's trigger groups are compiled once; every
 * group must be present in the utterance, which keeps "turn off wifi" from
 * matching "turn on wifi". Token matching tolerates Persian suffixes and a
 * single speech-recognition edit.
 */
class IntentMatcher(private val registry: CommandRegistry) {

    data class CommandMatch(
        val spec: CommandSpec,
        val score: Float,
        val matchedTokens: Set<String>,
    )

    private class Compiled(
        val spec: CommandSpec,
        val fa: List<List<List<List<String>>>>,
        val en: List<List<List<List<String>>>>,
        val forbiddenFa: List<List<List<List<String>>>>,
        val forbiddenEn: List<List<List<List<String>>>>,
    )

    private val compiled: List<Compiled> = registry.commands.map { spec ->
        Compiled(
            spec = spec,
            fa = compile(spec.triggers.fa),
            en = compile(spec.triggers.en),
            forbiddenFa = compile(spec.triggers.forbiddenFa),
            forbiddenEn = compile(spec.triggers.forbiddenEn),
        )
    }

    private fun compile(phrases: List<String>): List<List<List<List<String>>>> = phrases.map { phrase ->
        phrase.split(';').map { group ->
            group.split('|').map { alt -> PersianNormalizer.tokens(alt) }.filter { it.isNotEmpty() }
        }.filter { it.isNotEmpty() }
    }.filter { it.isNotEmpty() }

    fun match(utterance: String, lang: Lang): CommandMatch? {
        val tokens = PersianNormalizer.tokens(utterance)
        if (tokens.isEmpty()) return null
        var best: CommandMatch? = null
        for (item in compiled) {
            val primary = score(item, tokens, lang)
            val secondary = if (lang == Lang.FA) score(item, tokens, Lang.EN) else score(item, tokens, Lang.FA)
            val candidate = listOfNotNull(primary, secondary).maxByOrNull { it.score }
            if (candidate != null && (best == null || candidate.score > best.score)) best = candidate
        }
        return if (best != null && best.score >= MIN_SCORE) best else null
    }

    fun suggest(utterance: String, lang: Lang, limit: Int = 3): List<CommandSpec> {
        val tokens = PersianNormalizer.tokens(utterance)
        if (tokens.isEmpty()) return emptyList()
        data class Partial(val spec: CommandSpec, val score: Float)
        val partials = mutableListOf<Partial>()
        for (item in compiled) {
            val groupsList = if (lang == Lang.FA) item.fa else item.en
            var best = 0f
            for (groups in groupsList) {
                if (groups.isEmpty()) continue
                var matched = 0
                for (group in groups) {
                    if (group.any { contains(tokens, it) }) matched++
                }
                val ratio = matched.toFloat() / groups.size
                if (ratio > best) best = ratio
            }
            if (best >= 0.5f) partials += Partial(item.spec, best)
        }
        return partials.sortedByDescending { it.score }.distinctBy { it.spec.id }.take(limit).map { it.spec }
    }

    private fun score(item: Compiled, tokens: List<String>, lang: Lang): CommandMatch? {
        val forbidden = if (lang == Lang.FA) item.forbiddenFa else item.forbiddenEn
        for (phrase in forbidden) {
            if (phrase.all { group -> group.any { contains(tokens, it) } }) {
                if (phrase.isNotEmpty()) return null
            }
        }
        val groupsList = if (lang == Lang.FA) item.fa else item.en
        var best: CommandMatch? = null
        for (groups in groupsList) {
            if (groups.isEmpty()) continue
            val matchedTokens = mutableSetOf<String>()
            var matchedGroups = 0
            var specific = 0
            for (group in groups) {
                val alternative = group
                    .sortedByDescending { it.size }
                    .firstOrNull { contains(tokens, it) }
                if (alternative != null) {
                    matchedGroups++
                    matchedTokens += alternative
                    specific += alternative.size
                }
            }
            if (matchedGroups != groups.size) continue
            val coverage = matchedTokens.size.toFloat() / tokens.size.coerceAtLeast(1)
            val score = (0.62f + 0.26f * coverage.coerceIn(0f, 1f) +
                minOf(0.08f, groups.size * 0.015f + specific * 0.004f)).coerceAtMost(0.99f)
            if (best == null || score > best.score) {
                best = CommandMatch(item.spec, score, matchedTokens)
            }
        }
        return best
    }

    private fun contains(tokens: List<String>, needle: List<String>): Boolean =
        PersianNormalizer.containsSequence(tokens, needle)

    companion object {
        const val MIN_SCORE = 0.6f
        const val LOW_CONFIDENCE = 0.72f
    }
}
