package com.hyoo.assistant

import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.registry.CommandRegistry
import com.hyoo.assistant.nlp.EntityExtractor
import com.hyoo.assistant.nlp.IntentMatcher
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * Walks every command through the real local pipeline: its own spoken example
 * must match the command and fill the parameters that command needs. This is
 * the regression net for "all commands still work" after catalog changes.
 */
class CommandCoverageTest {

    private val registry = CommandRegistry.build()
    private val matcher = IntentMatcher(registry)
    private val extractor = EntityExtractor()
    private val now = LocalDateTime.of(2026, 6, 15, 12, 0)

    /**
     * Intentional duplicates: both commands open the same screen or perform the
     * same action, so whichever wins is correct.
     */
    private val equivalentRoutes = mapOf(
        "settings.main" to setOf("app.open.settings"),
        "comm.dialer.open" to setOf("app.open.phone"),
        "comm.contacts.open" to setOf("app.open.contacts"),
        "comm.sms.inbox" to setOf("app.open.messages"),
        "comm.sms.thread" to setOf("app.open.messages"),
        "comm.call.number" to setOf("comm.call.contact"),
        "media.camera.open" to setOf("app.open.camera"),
        "media.camera.selfie" to setOf("app.open.camera"),
        "files.open" to setOf("app.open.files"),
        "files.open.file" to setOf("app.open.files"),
        "maps.open" to setOf("app.open.maps"),
        "screen.translate.open" to setOf("app.open.translate"),
        "screen.drive.home" to setOf("app.open.drive"),
        "screen.youtube.search" to setOf("media.youtube.search"),
        "screen.spotify.search" to setOf("media.search.spotify"),
        "screen.wikipedia.search" to setOf("web.search.wikipedia"),
        "media.search.spotify" to setOf("screen.spotify.search"),
        "media.youtube.search" to setOf("screen.youtube.search"),
        "web.search.wikipedia" to setOf("screen.wikipedia.search"),
        "routine.builtin.focus" to setOf("settings.zen"),
        // Same spoken request: both land on the messaging route for that contact.
        "comm.whatsapp.chat" to setOf("comm.message.viaapp"),
        // "quick settings" is one of the settings pages the generic opener covers.
        "system.quicksettings" to setOf("settings.main"),
    )

    /**
     * Accepts a route to another command when both do the same kind of action,
     * or when the two are known aliases of the same screen.
     */
    private fun routedElsewhere(specId: String, matchedId: String, sameAction: Boolean): Boolean =
        sameAction || matchedId in (equivalentRoutes[specId] ?: emptySet())

    @Test
    fun `every command understands its own Persian example`() {
        val failures = mutableListOf<String>()
        registry.commands.forEach { spec ->
            val example = spec.examples.firstOrNull { it.fa.isNotBlank() }?.fa ?: return@forEach
            val match = matcher.match(example, Lang.FA)
            if (match == null) {
                failures += "${spec.id}: no command matched \"$example\""
                return@forEach
            }
            if (match.spec.id != spec.id &&
                !routedElsewhere(spec.id, match.spec.id, match.spec.action == spec.action)
            ) {
                failures += "${spec.id}: \"$example\" matched ${match.spec.id}"
                return@forEach
            }
            val entities = extractor.extract(example, spec, match.matchedTokens, Lang.FA, now)
            val missing = spec.requiredParams.filter { !entities.has(it) }
            if (missing.isNotEmpty()) {
                failures += "${spec.id}: \"$example\" missing $missing"
            }
        }
        assertTrue(describe(failures), failures.isEmpty())
    }

    @Test
    fun `every command understands its own English example`() {
        val failures = mutableListOf<String>()
        registry.commands.forEach { spec ->
            val example = spec.examples.firstOrNull { it.en.isNotBlank() }?.en ?: return@forEach
            val match = matcher.match(example, Lang.EN)
            if (match == null) {
                failures += "${spec.id}: no command matched \"$example\""
                return@forEach
            }
            if (match.spec.id != spec.id &&
                !routedElsewhere(spec.id, match.spec.id, match.spec.action == spec.action)
            ) {
                failures += "${spec.id}: \"$example\" matched ${match.spec.id}"
                return@forEach
            }
            val entities = extractor.extract(example, spec, match.matchedTokens, Lang.EN, now)
            val missing = spec.requiredParams.filter { !entities.has(it) }
            if (missing.isNotEmpty()) {
                failures += "${spec.id}: \"$example\" missing $missing"
            }
        }
        assertTrue(describe(failures), failures.isEmpty())
    }

    @Test
    fun `parameterised commands declare the parameters their action reads`() {
        val expected = mapOf(
            com.hyoo.assistant.domain.model.ActionKind.PLAY_SONG to ParamType.QUERY,
            com.hyoo.assistant.domain.model.ActionKind.MEDIA_SEARCH to ParamType.QUERY,
            com.hyoo.assistant.domain.model.ActionKind.YOUTUBE_SEARCH to ParamType.QUERY,
            com.hyoo.assistant.domain.model.ActionKind.SEARCH_FILES to ParamType.QUERY,
            com.hyoo.assistant.domain.model.ActionKind.OPEN_FILE to ParamType.QUERY,
            com.hyoo.assistant.domain.model.ActionKind.DRAFT_SMS to ParamType.CONTACT,
            com.hyoo.assistant.domain.model.ActionKind.OPEN_SMS_THREAD to ParamType.CONTACT,
            com.hyoo.assistant.domain.model.ActionKind.CALL_CONTACT to ParamType.CONTACT,
            com.hyoo.assistant.domain.model.ActionKind.SET_ALARM to ParamType.TIME,
        )
        val failures = registry.commands.mapNotNull { spec ->
            val required = expected[spec.action] ?: return@mapNotNull null
            if (required in spec.requiredParams) null else "${spec.id} (${spec.action})"
        }.toMutableList()
        // A timer either embeds its duration (quick timers) or asks for one.
        registry.commands.filter { it.action == com.hyoo.assistant.domain.model.ActionKind.SET_TIMER }
            .forEach { spec ->
                if (spec.timeoutSeconds == null && ParamType.DURATION !in spec.requiredParams) {
                    failures += "${spec.id} (SET_TIMER without a duration)"
                }
            }
        assertTrue("Commands with missing parameters: $failures", failures.isEmpty())
    }

    private fun describe(failures: List<String>): String =
        "${failures.size} command example(s) broke:\n" + failures.take(60).joinToString("\n")
}
