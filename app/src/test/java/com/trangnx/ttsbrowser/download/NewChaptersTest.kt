package com.trangnx.ttsbrowser.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewChaptersTest {
    /** Reading was at 5 when scanned; 6, 7 and 8 are new. */
    private val scan = NewChapters("u5", listOf(6, 7, 8).map { NewChapter("link$it", "u$it", "Chương $it") })

    @Test
    fun allAreNewAtFirst() {
        val unseen = scan.unseen("u5", emptySet())!!
        assertEquals(3, unseen.count)
        assertEquals("link6", unseen.first?.link)
        assertFalse(unseen.upToDate)
    }

    @Test
    fun readingOnLowersTheCountUntilTheNewestChapter() {
        assertEquals(1, scan.unseen("u7", emptySet())!!.count)
        assertTrue(scan.unseen("u8", emptySet())!!.upToDate)
    }

    @Test
    fun downloadedChaptersAreNoLongerNew() {
        val unseen = scan.unseen("u5", setOf("u6"))!!
        assertEquals(2, unseen.count)
        assertEquals("link7", unseen.first?.link)
        assertTrue(scan.unseen("u5", setOf("u6", "link7", "u8"))!!.upToDate)
    }

    @Test
    fun spanIncludesDownloadedChaptersInBetween() {
        val unseen = scan.unseen("u5", setOf("u7"))!!
        assertEquals(2, unseen.count)
        assertEquals(3, unseen.span)
    }

    @Test
    fun aScanThatStoppedEarlyIsNeverUpToDate() {
        assertFalse(scan.copy(atLeast = true).unseen("u8", emptySet())!!.upToDate)
    }

    @Test
    fun aPositionOutsideTheScanIsUnknown() {
        assertNull(scan.unseen("u3", emptySet()))
    }
}
