package com.hyoo.assistant

import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.speech.SpeechTextCorrector
import com.hyoo.assistant.speech.tts.SpeechTextNormalizer
import com.hyoo.assistant.speech.tts.TtsRanking
import com.hyoo.assistant.speech.tts.TtsVoiceOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTest {

    private fun voice(
        name: String,
        locale: String = "fa-IR",
        quality: Int = 300,
        latency: Int = 300,
        network: Boolean = false,
        installed: Boolean = true,
    ) = TtsVoiceOption(
        engine = "engine",
        engineLabel = "Engine",
        name = name,
        localeTag = locale,
        quality = quality,
        latency = latency,
        networkRequired = network,
        installed = installed,
    )

    // ------------------------------------------------------------- TTS text

    @Test
    fun `persian brand names are spoken naturally`() {
        assertEquals(
            "وای فای رو خاموش کن",
            SpeechTextNormalizer.normalize("Wi-Fi رو خاموش کن", Lang.FA),
        )
        assertEquals(
            "وی پی ان رو باز کن",
            SpeechTextNormalizer.normalize("VPN رو باز کن", Lang.FA),
        )
        assertEquals(
            "بلوتوث رو روشن کن",
            SpeechTextNormalizer.normalize("Bluetooth رو روشن کن", Lang.FA),
        )
    }

    @Test
    fun `numbers percentages and times are readable`() {
        assertEquals(
            "باتری ۲۵ درصد",
            SpeechTextNormalizer.normalize("باتری ۲۵٪", Lang.FA),
        )
        assertEquals(
            "باتری ۳۵ درصد",
            SpeechTextNormalizer.normalize("باتری 35%", Lang.FA),
        )
        assertEquals(
            "ساعت ۱۲ و ۳۰",
            SpeechTextNormalizer.normalize("ساعت 12:30", Lang.FA),
        )
        assertEquals(
            "۱۲ ممیز ۵",
            SpeechTextNormalizer.normalize("12.5", Lang.FA),
        )
    }

    @Test
    fun `markdown and emoji are removed`() {
        assertEquals(
            "انجام شد",
            SpeechTextNormalizer.normalize("**انجام شد** 🎉", Lang.FA),
        )
    }

    @Test
    fun `english replies keep latin words`() {
        assertEquals(
            "Opening Telegram",
            SpeechTextNormalizer.normalize("Opening Telegram", Lang.EN),
        )
    }

    @Test
    fun `auto language picks english for latin-only replies`() {
        assertEquals(Lang.EN, SpeechTextNormalizer.speechLanguageFor("Done", Lang.FA, true))
        assertEquals(Lang.FA, SpeechTextNormalizer.speechLanguageFor("انجام شد", Lang.FA, true))
        assertEquals(Lang.FA, SpeechTextNormalizer.speechLanguageFor("Done", Lang.FA, false))
    }

    // ----------------------------------------------------------- correction

    @Test
    fun `common recognition slips are corrected`() {
        assertEquals("وایفای رو خاموش کن", SpeechTextCorrector.correct("وای فای رو خاموش کن"))
        assertEquals("تلگرام رو باز کن", SpeechTextCorrector.correct("تلگرم رو باز کن"))
        assertEquals("Minecraft رو باز کن", SpeechTextCorrector.correct("ماین کرافت رو باز کن"))
        assertEquals("خاموش کن", SpeechTextCorrector.correct("خاموشکن"))
    }

    @Test
    fun `unrelated text is untouched`() {
        val text = "به علی پیام بده"
        assertEquals(text, SpeechTextCorrector.correct(text))
    }

    // -------------------------------------------------------------- ranking

    @Test
    fun `offline high quality voice wins`() {
        val ranked = TtsRanking.rank(
            listOf(
                voice("network", quality = 500, network = true),
                voice("offline", quality = 400, network = false),
            ),
        )
        assertEquals("offline", ranked.first().name)
    }

    @Test
    fun `installed voice beats a missing download`() {
        val ranked = TtsRanking.rank(
            listOf(
                voice("missing", quality = 500, installed = false),
                voice("installed", quality = 200),
            ),
        )
        assertEquals("installed", ranked.first().name)
    }

    @Test
    fun `persian voices are filtered and ranked`() {
        val voices = listOf(
            voice("fa-low", quality = 200),
            voice("fa-high", quality = 500),
            voice("en-us", locale = "en-US", quality = 500),
        )
        val persian = TtsRanking.persian(voices)
        assertEquals(2, persian.size)
        assertEquals("fa-high", persian.first().name)
        assertTrue(persian.all { it.isPersian })
    }
}
