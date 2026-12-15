package com.trangnx.ttsbrowser.download

import com.trangnx.ttsbrowser.data.db.OfflineChapterCount
import com.trangnx.ttsbrowser.data.db.OfflineChapterDao
import com.trangnx.ttsbrowser.data.db.OfflineChapterEntity
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ChapterLoader
import com.trangnx.ttsbrowser.extraction.ContentSource
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewChapterScannerTest {
    private class EmptyDao : OfflineChapterDao {
        override suspend fun find(url: String): OfflineChapterEntity? = null
        override suspend fun upsert(chapter: OfflineChapterEntity) = Unit
        override fun observeCounts(): Flow<List<OfflineChapterCount>> = emptyFlow()
        override fun observeSummaries() = emptyFlow<List<com.trangnx.ttsbrowser.data.db.OfflineChapterSummary>>()
        override suspend fun deleteForBook(bookId: Long) = Unit
    }

    /** Chapters 1..[last]; chapter n links to n+1. [failAt] fails to load. */
    private class Site(private val last: Int, private val failAt: Int? = null) : ChapterLoader {
        override suspend fun load(url: String): ExtractionResult {
            val n = url.substringAfterLast('-').toInt()
            if (n == failAt) return ExtractionResult.Failure(ExtractionResult.Reason.LoadFailed)
            return ExtractionResult.Success(chapter(n), emptyList(), selectorMissed = false)
        }

        private fun chapter(n: Int) = Chapter(
            url = url(n), title = "Chương $n", paragraphs = listOf("x"), prevUrl = null,
            nextUrl = if (n < last) url(n + 1) else null, source = ContentSource.Readability,
        )
    }

    private fun scanner(site: ChapterLoader) =
        NewChapterScanner(CoroutineScope(Dispatchers.Unconfined), site, OfflineChapterRepository(EmptyDao()), pauseMs = 0)

    @Test
    fun countsChaptersAfterTheOneBeingRead() = runBlocking {
        val found = scanner(Site(last = 8)).scanOne(ScanTarget(1, url(5)))!!
        assertEquals(3, found.count)
        assertEquals(url(6), found.firstUrl)
        assertEquals("Chương 6", found.firstTitle)
        assertFalse(found.atLeast)
    }

    @Test
    fun readingTheNewestChapterFindsNothing() = runBlocking {
        assertEquals(0, scanner(Site(last = 5)).scanOne(ScanTarget(1, url(5)))!!.count)
    }

    @Test
    fun stopsAtTheScanLimit() = runBlocking {
        val found = scanner(Site(last = 100)).scanOne(ScanTarget(1, url(1)))!!
        assertEquals(NewChapterScanner.SCAN_LIMIT, found.count)
        assertTrue(found.atLeast)
    }

    @Test
    fun aFailingChapterEndsTheCountAsAtLeast() = runBlocking {
        val found = scanner(Site(last = 9, failAt = 7)).scanOne(ScanTarget(1, url(4)))!!
        assertEquals(2, found.count)
        assertTrue(found.atLeast)
    }

    @Test
    fun aStoryWhosePageFailsHasNoResult() = runBlocking {
        assertNull(scanner(Site(last = 9, failAt = 4)).scanOne(ScanTarget(1, url(4))))
    }

    @Test
    fun scanFillsResultsPerStory() {
        val scanner = scanner(Site(last = 6))
        scanner.scan(listOf(ScanTarget(1, url(4)), ScanTarget(2, url(6))))
        assertEquals(2, scanner.results.value[1]?.count)
        assertEquals(0, scanner.results.value[2]?.count)
        assertFalse(scanner.scanning.value)
    }

    private companion object {
        fun url(n: Int) = "https://site.vn/truyen-a/chuong-$n"
    }
}
