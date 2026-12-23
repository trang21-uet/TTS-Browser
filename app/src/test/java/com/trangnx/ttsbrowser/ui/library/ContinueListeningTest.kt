package com.trangnx.ttsbrowser.ui.library

import com.trangnx.ttsbrowser.data.db.BookEntity
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.data.db.ProgressEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContinueListeningTest {

    private fun book(id: Long, progress: ProgressEntity?, detected: Int? = null, user: Int? = null) = BookWithProgress(
        BookEntity(id = id, title = "Truyện $id", host = "example.com", createdAt = 0, updatedAt = 0, detectedTotalChapters = detected, userTotalChapters = user),
        progress,
    )

    private fun progress(id: Long, title: String, url: String = "https://example.com/truyen/x", sentence: Int = 11) =
        ProgressEntity(bookId = id, chapterUrl = url, chapterTitle = title, sentenceIndex = sentence, charOffset = 0, updatedAt = 0)

    @Test
    fun picksFirstStoryWithSavedPosition() {
        val books = listOf(book(1, null), book(2, progress(2, "Chương 3")), book(3, progress(3, "Chương 9")))
        assertEquals(2L, continueListeningOf(books)?.item?.book?.id)
    }

    @Test
    fun noneWithoutSavedPosition() {
        assertNull(continueListeningOf(listOf(book(1, null))))
        assertNull(continueListeningOf(emptyList()))
    }

    @Test
    fun splitsChapterNumberFromName() {
        val info = continueListeningOf(listOf(book(1, progress(1, "Chương 476: Đêm mưa ở trấn Thanh Khê"), detected = 1200)))!!
        assertEquals(476, info.chapterNumber)
        assertEquals("Đêm mưa ở trấn Thanh Khê", info.chapterName)
        assertEquals(12, info.sentenceNumber)
        assertEquals(1200, info.totalChapters)
    }

    @Test
    fun typedTotalIsIgnoredAndTotalBelowNumberIsDropped() {
        assertEquals(1200, continueListeningOf(listOf(book(1, progress(1, "Chương 476"), detected = 1200, user = 1500)))!!.totalChapters)
        assertNull(continueListeningOf(listOf(book(1, progress(1, "Chương 476"), detected = 100)))!!.totalChapters)
    }

    @Test
    fun titleWithoutNumberIsKeptWhole() {
        val info = continueListeningOf(listOf(book(1, progress(1, "  Lời mở đầu ", url = "https://example.com/gioi-thieu"), detected = 50)))!!
        assertNull(info.chapterNumber)
        assertEquals("Lời mở đầu", info.chapterName)
        assertNull(info.totalChapters)
    }

    @Test
    fun numberFromUrlKeepsTitle() {
        val info = continueListeningOf(listOf(book(1, progress(1, "Gặp lại cố nhân", url = "https://example.com/x/chuong-38/"))))!!
        assertEquals(38, info.chapterNumber)
        assertEquals("Gặp lại cố nhân", info.chapterName)
    }

    @Test
    fun stripsPrefixVariants() {
        assertEquals("", withoutChapterPrefix("Chương 12"))
        assertEquals("Gặp gỡ", withoutChapterPrefix("chuong 12 - Gặp gỡ"))
        assertEquals("The end", withoutChapterPrefix("Chapter 7. The end"))
        assertEquals("Ngoại truyện", withoutChapterPrefix("Ngoại truyện"))
    }

    @Test
    fun negativeSentenceIndexCountsAsFirst() {
        assertEquals(1, continueListeningOf(listOf(book(1, progress(1, "Chương 1", sentence = -1))))!!.sentenceNumber)
    }
}
