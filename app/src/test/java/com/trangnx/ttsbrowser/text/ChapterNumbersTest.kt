package com.trangnx.ttsbrowser.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterNumbersTest {
    @Test
    fun numberFromTitle() {
        assertEquals(476, ChapterNumbers.of("Chương 476: ĐÁ VỠ!", "https://a.com/x"))
        assertEquals(12, ChapterNumbers.of("chuong 12", ""))
        assertEquals(7, ChapterNumbers.of("Chapter 7 - Start", ""))
        assertEquals(3, ChapterNumbers.of("Ch. 3", ""))
    }

    @Test
    fun numberFromUrlWhenTitleHasNone() {
        assertEquals(476, ChapterNumbers.of("ĐÁ VỠ!", "https://akaytruyen.com/truyen/abc/chuong-476/"))
        assertEquals(15, ChapterNumbers.of("", "https://site.vn/story/chapter_15.html"))
    }

    @Test
    fun noNumber() {
        assertNull(ChapterNumbers.of("Lời mở đầu", "https://site.vn/story/gioi-thieu"))
        assertNull(ChapterNumbers.of("Chương 0", ""))
    }

    @Test
    fun totalIsTheListedMaxWhenItCoversTheCurrentChapter() {
        assertEquals(1200, ChapterNumbers.total(1200, "Chương 476", ""))
        assertEquals(476, ChapterNumbers.total(476, "Chương 476", ""))
    }

    @Test
    fun totalIgnoresListsBelowTheCurrentChapterOrUnknownPositions() {
        assertNull(ChapterNumbers.total(10, "Chương 476", ""))
        assertNull(ChapterNumbers.total(0, "Chương 476", ""))
        assertNull(ChapterNumbers.total(1200, "Lời mở đầu", ""))
    }
}
