package com.hyoo.assistant

import com.hyoo.assistant.automation.ConditionEvaluator
import com.hyoo.assistant.automation.DeviceFacts
import com.hyoo.assistant.automation.ElementQuery
import com.hyoo.assistant.automation.MatchMode
import com.hyoo.assistant.automation.RectI
import com.hyoo.assistant.automation.ScreenSnapshot
import com.hyoo.assistant.automation.UiElement
import com.hyoo.assistant.automation.UiMatcher
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.registry.CommandRegistry
import com.hyoo.assistant.nlp.EntityExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationTest {

    private val registry = CommandRegistry.build()

    private fun element(
        key: String,
        text: String = "",
        description: String = "",
        hint: String = "",
        editable: Boolean = false,
        clickable: Boolean = false,
        password: Boolean = false,
        bottom: Int = 0,
        className: String = "android.widget.TextView",
    ) = UiElement(
        key = key,
        text = text,
        description = description,
        hint = hint,
        editable = editable,
        clickable = clickable,
        password = password,
        className = className,
        bounds = RectI(0, 0, 100, bottom),
    )

    @Test
    fun `element matching understands persian and approximate names`() {
        val elements = listOf(
            element("1", text = "Germany"),
            element("2", text = "Netherlands"),
            element("3", text = "سرور آلمان"),
        )
        assertEquals("1", UiMatcher.best(elements, ElementQuery("Germany"))?.key)
        assertEquals("3", UiMatcher.best(elements, ElementQuery("آلمان"))?.key)
        // One transcription difference is tolerated.
        assertEquals("1", UiMatcher.best(elements, ElementQuery("Germani"))?.key)
        assertNull(UiMatcher.best(elements, ElementQuery("Japan")))
    }

    @Test
    fun `resource id and description are usable selectors`() {
        val elements = listOf(
            element("1", description = "Settings", clickable = true),
            element("2", text = "Search", clickable = true),
        )
        assertEquals("1", UiMatcher.best(elements, ElementQuery("settings", MatchMode.DESCRIPTION))?.key)
        assertEquals("2", UiMatcher.best(elements, ElementQuery("search", MatchMode.TEXT))?.key)
    }

    @Test
    fun `message field and send button are found by accessible metadata`() {
        val elements = listOf(
            element("search", hint = "Search", editable = true, className = "android.widget.EditText"),
            element("composer", hint = "Message", editable = true, bottom = 2100, className = "android.widget.EditText"),
            element("send", description = "Send", clickable = true, className = "android.widget.ImageButton"),
            element("password", editable = true, password = true),
        )
        val field = UiMatcher.findTextInput(elements)
        assertNotNull(field)
        assertEquals("composer", field?.key)
        assertEquals("send", UiMatcher.findSendAction(elements)?.key)
    }

    @Test
    fun `ambiguous editable fields are not typed into blindly`() {
        val elements = listOf(
            element("a", text = "علی", editable = true),
            element("b", text = "رضا", editable = true),
        )
        assertNull(UiMatcher.findTextInput(elements))
    }

    @Test
    fun `password fields are never selected as message input`() {
        val elements = listOf(element("p", editable = true, password = true, hint = "Password"))
        assertNull(UiMatcher.findTextInput(elements))
    }

    @Test
    fun `conditions understand battery wifi vpn and persian phrasing`() {
        val facts = DeviceFacts(batteryPercent = 15, charging = false, wifi = true, vpn = false)
        assertEquals(true, ConditionEvaluator.evaluate("battery < 20", facts) { ScreenSnapshot() })
        assertEquals(false, ConditionEvaluator.evaluate("battery > 50", facts) { ScreenSnapshot() })
        assertEquals(true, ConditionEvaluator.evaluate("wifi == on", facts) { ScreenSnapshot() })
        assertEquals(true, ConditionEvaluator.evaluate("vpn == off", facts) { ScreenSnapshot() })
        assertEquals(true, ConditionEvaluator.evaluate("اگر باتری زیر ۲۰ بود", facts) { ScreenSnapshot() })
    }

    @Test
    fun `element conditions read the live screen`() {
        val facts = DeviceFacts()
        val snapshot = ScreenSnapshot(elements = listOf(element("1", text = "Germany")))
        assertEquals(true, ConditionEvaluator.evaluate("exists \"Germany\"", facts) { snapshot })
        assertEquals(true, ConditionEvaluator.evaluate("notexists \"France\"", facts) { snapshot })
        assertNull(ConditionEvaluator.evaluate("something unreadable", facts) { snapshot })
    }

    @Test
    fun `messaging sentence splits contact app and message`() {
        val spec = registry.get("comm.message.viaapp")
        assertNotNull(spec)
        val extractor = EntityExtractor()
        val entities = extractor.extract(
            "به علی توی ایتا پیام بده: سلام، خوبی؟",
            spec!!,
            emptySet(),
            Lang.FA,
        )
        assertEquals("علی", entities.contact)
        assertEquals("ایتا", entities.appQuery)
        assertEquals("سلام، خوبی؟", entities.messageText)
    }

    @Test
    fun `app name is extracted for generic app commands`() {
        val spec = registry.get("app.open.any")
        assertNotNull(spec)
        val entities = EntityExtractor().extract("برنامه VPN رو باز کن", spec!!, setOf("باز"), Lang.FA)
        assertTrue(entities.appQuery?.contains("vpn") == true)
    }

    @Test
    fun `semantic search command matches many phrasings`() {
        val matcher = com.hyoo.assistant.nlp.IntentMatcher(registry)
        val phrasings = listOf(
            "درباره Minecraft سرچ کن",
            "دنبال قیمت گوشی بگرد",
            "در مورد هوش مصنوعی جستجو کن",
            "یه سرچ درباره بازی بزن",
            "تو اینترنت دنبال لپ‌تاپ بگرد",
        )
        phrasings.forEach { phrase ->
            val match = matcher.match(phrase, Lang.FA)
            assertNotNull("No match for: $phrase", match)
            assertEquals(
                "Wrong intent for: $phrase",
                com.hyoo.assistant.domain.model.ActionKind.WEB_SEARCH,
                match!!.spec.action,
            )
        }
    }

    @Test
    fun `ui tap command keeps the target label`() {
        val spec = registry.get("ui.element.click")
        assertNotNull(spec)
        val entities = EntityExtractor().extract(
            "اون گزینه‌ای که نوشته Settings رو بزن",
            spec!!,
            setOf("گزینه", "بزن"),
            Lang.FA,
        )
        assertTrue("target was ${entities.query}", entities.query?.contains("settings", true) == true)
    }

    @Test
    fun `vpn preferred command requires an app`() {
        val spec = registry.get("vpn.preferred.set")
        assertNotNull(spec)
        assertTrue(spec!!.requiredParams.contains(com.hyoo.assistant.domain.model.ParamType.APP))
        val entities = EntityExtractor().extract("VPN پیش‌فرضم رو روی Arman VPN بذار", spec, setOf("بذار"), Lang.FA)
        assertTrue("appQuery was ${entities.appQuery}", entities.appQuery?.contains("arman", true) == true)
    }

    @Test
    fun `click matcher rejects pure call phrasing`() {
        val matcher = com.hyoo.assistant.nlp.IntentMatcher(registry)
        val match = matcher.match("به علی زنگ بزن", Lang.FA)
        assertNotNull(match)
        assertFalse(match!!.spec.id == "ui.element.click")
    }
}