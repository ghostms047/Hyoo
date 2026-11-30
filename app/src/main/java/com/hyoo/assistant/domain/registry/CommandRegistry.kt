package com.hyoo.assistant.domain.registry

import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.registry.catalog.AppCatalog
import com.hyoo.assistant.domain.registry.catalog.AutomationCatalog
import com.hyoo.assistant.domain.registry.catalog.CommunicationCatalog
import com.hyoo.assistant.domain.registry.catalog.DeviceCatalog
import com.hyoo.assistant.domain.registry.catalog.MediaCatalog
import com.hyoo.assistant.domain.registry.catalog.ProductivityCatalog
import com.hyoo.assistant.domain.registry.catalog.SettingsCatalog
import com.hyoo.assistant.domain.registry.catalog.SystemControlCatalog
import com.hyoo.assistant.domain.registry.catalog.WebLocationCatalog

/**
 * Immutable registry of every command Hyoo knows. Catalogs are separate files
 * per domain so new commands never touch the engine.
 */
class CommandRegistry(val commands: List<CommandSpec>) {

    private val index: Map<String, CommandSpec> = commands.associateBy { it.id }

    init {
        require(index.size == commands.size) {
            val duplicates = commands.groupBy { it.id }.filterValues { it.size > 1 }.keys
            "Duplicate command ids: $duplicates"
        }
    }

    val size: Int get() = commands.size

    fun get(id: String): CommandSpec? = index[id]

    fun category(category: CommandCategory): List<CommandSpec> = commands.filter { it.category == category }

    fun categoriesInUse(): List<CommandCategory> =
        CommandCategory.entries.filter { cat -> commands.any { it.category == cat } }

    fun search(query: String, lang: Lang, favorites: Set<String> = emptySet()): List<CommandSpec> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return commands
        return commands.filter { spec ->
            spec.id in favorites ||
                spec.title.get(lang).lowercase().contains(q) ||
                spec.title.en.lowercase().contains(q) ||
                spec.title.fa.contains(q) ||
                spec.id.contains(q) ||
                spec.examples.any { it.fa.contains(q) || it.en.lowercase().contains(q) }
        }
    }

    fun mostUseful(limit: Int): List<CommandSpec> = commands.take(limit)

    companion object {
        val DEFAULT: CommandRegistry by lazy { build() }

        fun build(): CommandRegistry {
            val all = buildList {
                // App-specific commands come first: when a phrase fits both an
                // app command and a generic settings/device one ("notification
                // settings of Telegram"), the specific app must win.
                addAll(AppCatalog.commands())
                addAll(DeviceCatalog.commands())
                addAll(SettingsCatalog.commands())
                addAll(CommunicationCatalog.commands())
                addAll(MediaCatalog.commands())
                addAll(ProductivityCatalog.commands())
                addAll(WebLocationCatalog.commands())
                addAll(SystemControlCatalog.commands())
                addAll(AutomationCatalog.commands())
            }
            return CommandRegistry(all)
        }
    }
}
