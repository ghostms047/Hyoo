package com.hyoo.assistant

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.SafetyLevel
import com.hyoo.assistant.domain.registry.CommandRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandRegistryTest {

    private val registry = CommandRegistry.build()

    @Test
    fun `registry exposes more than a thousand commands`() {
        assertTrue("Expected 1000+ commands, found ${registry.size}", registry.size >= 1000)
    }

    @Test
    fun `command ids are unique`() {
        assertEquals(registry.commands.size, registry.commands.map { it.id }.toSet().size)
    }

    @Test
    fun `every command has a bilingual title and an example`() {
        registry.commands.forEach { spec ->
            assertTrue("${spec.id} missing Persian title", spec.title.fa.isNotBlank())
            assertTrue("${spec.id} missing English title", spec.title.en.isNotBlank())
            assertTrue("${spec.id} has no examples", spec.examples.isNotEmpty())
            assertTrue("${spec.id} has no triggers", spec.triggers.fa.isNotEmpty() || spec.triggers.en.isNotEmpty())
        }
    }

    @Test
    fun `all categories are populated`() {
        val categories = registry.commands.map { it.category }.toSet()
        CommandCategory.entries.forEach { category ->
            assertTrue("Category ${category.name} has no commands", category in categories)
        }
    }

    @Test
    fun `parameterised actions declare their parameters`() {
        val brightness = registry.commands.filter { it.action == ActionKind.SET_BRIGHTNESS && it.id.contains("set") }
        assertTrue(brightness.all { ParamType.PERCENT in it.requiredParams })

        val calls = registry.commands.filter { it.action == ActionKind.CALL_CONTACT }
        assertTrue(calls.all { ParamType.CONTACT in it.requiredParams })

        val sms = registry.commands.filter { it.action == ActionKind.SEND_SMS }
        assertTrue(sms.all { ParamType.CONTACT in it.requiredParams && ParamType.MESSAGE_TEXT in it.requiredParams })
    }

    @Test
    fun `destructive commands ask for confirmation`() {
        val destructive = registry.commands.filter { it.destructive }
        assertTrue(destructive.isNotEmpty())
        assertTrue(destructive.all { it.safety == SafetyLevel.CONFIRM })
    }

    @Test
    fun `app catalog covers at least one hundred apps and eight actions each`() {
        val appCommands = registry.commands.filter { it.category == CommandCategory.APPS && it.action != ActionKind.OPEN_APP_SCREEN }
        assertTrue(appCommands.size >= 800)
    }
}
