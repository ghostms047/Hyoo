package com.hyoo.assistant

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.registry.CommandRegistry
import com.hyoo.assistant.nlp.DateTimeParser
import com.hyoo.assistant.nlp.EntityExtractor
import com.hyoo.assistant.nlp.IntentMatcher
import com.hyoo.assistant.nlp.PersianNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class PersianNlpTest {

    private val registry = CommandRegistry.build()
    private val matcher = IntentMatcher(registry)
    private val extractor = EntityExtractor()

    private fun matchId(text: String, lang: Lang = Lang.FA): String? =
        matcher.match(text, lang)?.spec?.id

    @Test
    fun `persian normalization folds arabic letters and digits`() {
        assertEquals("وای فای 30", PersianNormalizer.normalize("وای‌فای ۳۰"))
        assertEquals("وایفی", PersianNormalizer.normalize("وایفي"))
    }

    @Test
    fun `wifi off is understood through several phrasings`() {
        assertEquals("device.wifi.off", matchId("وای‌فای رو خاموش کن"))
        assertEquals("device.wifi.off", matchId("وای فای رو قطع کن"))
        assertEquals("device.wifi.off", matchId("اینترنت وای فای رو ببند"))
        assertEquals("device.wifi.off", matchId("Wi-Fi رو خاموشش کن"))
    }

    @Test
    fun `wifi on does not match wifi off`() {
        assertEquals("device.wifi.on", matchId("وای‌فای رو روشن کن"))
        val off = matchId("وای‌فای رو روشن کن")
        assertTrue(off != "device.wifi.off")
    }

    @Test
    fun `bluetooth commands are separated by state`() {
        assertEquals("device.bluetooth.on", matchId("بلوتوث رو روشن کن"))
        assertEquals("device.bluetooth.off", matchId("بلوتوث رو خاموش کن"))
    }

    @Test
    fun `flashlight and brightness are understood`() {
        assertEquals("device.flashlight.on", matchId("چراغ قوه رو روشن کن"))
        assertEquals("device.brightness.down", matchId("روشنایی صفحه رو کم کن"))
    }

    @Test
    fun `volume percentage is extracted`() {
        val match = matcher.match("صدای گوشی رو نصف کن", Lang.FA)
        assertNotNull(match)
        assertEquals(ActionKind.SET_VOLUME, match!!.spec.action)
        val entities = extractor.extract("صدای گوشی رو نصف کن", match.spec, match.matchedTokens, Lang.FA)
        assertEquals(50, entities.percent)
    }

    @Test
    fun `persian numbers and durations`() {
        assertEquals(10, PersianNormalizer.parseNumber("ده"))
        assertEquals(23, PersianNormalizer.parseNumber("بیست و سه"))
        assertEquals(1_800_000L, PersianNormalizer.parseDurationMs("نیم ساعت"))
        assertEquals(600_000L, PersianNormalizer.parseDurationMs("ده دقیقه"))
    }

    @Test
    fun `timer command extracts ten minutes`() {
        val text = "یه تایمر ده دقیقه‌ای بذار"
        val match = matcher.match(text, Lang.FA)
        assertNotNull(match)
        assertEquals(ActionKind.SET_TIMER, match!!.spec.action)
        val entities = extractor.extract(text, match.spec, match.matchedTokens, Lang.FA)
        assertEquals(600_000L, entities.durationMs)
    }

    @Test
    fun `calendar reminder extracts 7am tomorrow`() {
        val now = LocalDateTime.of(2026, 1, 1, 12, 0)
        val parsed = DateTimeParser.parse("برای ساعت هفت فردا یه یادآوری بزار", now)
        assertNotNull(parsed)
        assertEquals(7, parsed!!.hour)
        assertEquals(0, parsed.minute)
        assertEquals(1, parsed.dayOffset)
    }

    @Test
    fun `latest photos command handles possessive suffix`() {
        assertEquals("media.photos.recent", matchId("آخرین عکس‌هامو باز کن"))
    }

    @Test
    fun `english commands are understood`() {
        assertEquals("device.wifi.off", matchId("Turn off Wi-Fi", Lang.EN))
        assertEquals("device.bluetooth.on", matchId("turn on bluetooth", Lang.EN))
        assertEquals("app.open.telegram", matchId("open telegram", Lang.EN))
    }

    @Test
    fun `make a call resolves a contact name`() {
        val text = "به علی زنگ بزن"
        val match = matcher.match(text, Lang.FA)
        assertNotNull(match)
        assertEquals(ActionKind.CALL_CONTACT, match!!.spec.action)
        val entities = extractor.extract(text, match.spec, match.matchedTokens, Lang.FA)
        assertTrue(entities.contact?.contains("علی") == true)
    }

    @Test
    fun `unrelated text does not match a command`() {
        assertNull(matchId("لطفا یک شعر درباره باران بگو"))
    }
}
