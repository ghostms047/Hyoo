package com.hyoo.assistant

import com.hyoo.assistant.nlp.MediaMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaMatcherTest {

    private val songs = listOf(
        MediaMatcher.Candidate(1, "As It Was", "Harry Styles", "Harry's House"),
        MediaMatcher.Candidate(2, "Cheshmat", "Sasy", "Jaddeh"),
        MediaMatcher.Candidate(3, "Hello", "Adele", "25"),
        MediaMatcher.Candidate(4, "Hello", "Lionel Richie", "Can't Slow Down"),
    )

    @Test
    fun `exact title wins over the rest`() {
        assertEquals(2, MediaMatcher.rank("Cheshmat", songs).first().id)
    }

    @Test
    fun `request words are removed from the query`() {
        assertEquals("چشمات", MediaMatcher.cleanQuery("آهنگ چشمات رو پخش کن"))
    }

    @Test
    fun `persian spelling finds a latin title`() {
        assertEquals(2, MediaMatcher.rank("آهنگ چشمات رو پخش کن", songs).first().id)
    }

    @Test
    fun `artist name finds their song`() {
        assertEquals(3, MediaMatcher.rank("آهنگ ادل پخش کن", songs).first().id)
    }

    @Test
    fun `a small typo still matches`() {
        assertEquals(3, MediaMatcher.rank("Helo", songs).first().id)
    }

    @Test
    fun `unknown track returns nothing`() {
        assertTrue(MediaMatcher.rank("zzzzqq", songs).isEmpty())
    }

    @Test
    fun `file names are ranked like songs`() {
        val files = listOf(
            MediaMatcher.Candidate(0, "report 2026"),
            MediaMatcher.Candidate(1, "Invoice-March"),
            MediaMatcher.Candidate(2, "guitar-tabs"),
        )
        assertEquals(1, MediaMatcher.rank("invoice", files).first().id)
        assertEquals(2, MediaMatcher.rank("گیتار تبز", files).first().id)
    }
}
