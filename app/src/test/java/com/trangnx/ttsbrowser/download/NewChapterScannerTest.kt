package com.trangnx.ttsbrowser.download

import com.trangnx.ttsbrowser.data.db.OfflineChapterCount
import com.trangnx.ttsbrowser.data.db.OfflineChapterDao
import com.trangnx.ttsbrowser.data.db.OfflineChapterEntity
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ChapterLoader
import com.trangnx.ttsbrowser.extraction.ContentSource
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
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
        override suspend fun clearAudioPending(url: String) = Unit
        override fun observeCounts(): Flow<List<OfflineChapterCount>> = emptyFlow()
        override fun observeNextUrl(url: String): kotlinx.coroutines.flow.Flow<String?> = kotlinx.coroutines.flow.emptyFlow<String?>()
        override fun observeUrls() = kotlinx.coroutines.flow.emptyFlow<List<com.trangnx.ttsbrowser.data.db.OfflineChapterUrls>>()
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
        assertEquals(3, found.chapters.size)
        assertEquals(url(6), found.chapters.first().link)
        assertEquals("Chương 6", found.chapters.first().title)
        assertFalse(found.atLeast)
    }

    @Test
    fun readingTheNewestChapterFindsNothing() = runBlocking {
        assertEquals(0, scanner(Site(last = 5)).scanOne(ScanTarget(1, url(5)))!!.chapters.size)
    }

    @Test
    fun stopsAtTheScanLimit() = runBlocking {
        val found = scanner(Site(last = 100)).scanOne(ScanTarget(1, url(1)))!!
        assertEquals(NewChapterScanner.SCAN_LIMIT, found.chapters.size)
        assertTrue(found.atLeast)
    }

    @Test
    fun aFailingChapterEndsTheCountAsAtLeast() = runBlocking {
        val found = scanner(Site(last = 9, failAt = 7)).scanOne(ScanTarget(1, url(4)))!!
        assertEquals(2, found.chapters.size)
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
        assertEquals(2, scanner.results.value[1]?.chapters?.size)
        assertEquals(0, scanner.results.value[2]?.chapters?.size)
        assertFalse(scanner.scanning.value)
    }

    @Test
    fun aCompletedStoryIsNotScanned() {
        val loaded = mutableListOf<String>()
        val site = Site(last = 6)
        val scanner = NewChapterScanner(
            CoroutineScope(Dispatchers.Unconfined),
            { loaded += it; site.load(it) },
            OfflineChapterRepository(EmptyDao()),
            pauseMs = 0,
            isCompleted = { it == 1L },
        )
        scanner.scan(listOf(ScanTarget(1, url(1)), ScanTarget(2, url(5))))
        assertEquals(setOf(2L), scanner.results.value.keys)
        assertEquals(listOf(url(5), url(6)), loaded)
        assertFalse(scanner.scanning.value)
    }

    @Test
    fun aStoryMarkedCompletedDuringAScanIsSkipped() {
        val completed = mutableSetOf<Long>()
        val site = Site(last = 6)
        val scanner = NewChapterScanner(
            CoroutineScope(Dispatchers.Unconfined),
            { completed += 2L; site.load(it) },
            OfflineChapterRepository(EmptyDao()),
            pauseMs = 0,
            isCompleted = { it in completed },
        )
        scanner.scan(listOf(ScanTarget(1, url(4)), ScanTarget(2, url(5))))
        assertEquals(setOf(1L), scanner.results.value.keys)
    }

    @Test
    fun aScanAskedForDuringAnotherRunsAfterIt() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val site = Site(last = 6)
        val scanner = NewChapterScanner(
            CoroutineScope(Dispatchers.Unconfined),
            { gate.await(); site.load(it) },
            OfflineChapterRepository(EmptyDao()),
            pauseMs = 0,
        )
        scanner.scan(listOf(ScanTarget(1, url(4))))
        val waiting = launch(Dispatchers.Unconfined) { scanner.scanAfterCurrent(listOf(ScanTarget(2, url(5)))) }
        assertTrue(waiting.isActive)
        gate.complete(Unit)
        waiting.join()
        assertEquals(setOf(1L, 2L), scanner.results.value.keys)
    }

    @Test
    fun reachingTheEndReportsTheNewestChapterNumberAsTotal() = runBlocking {
        assertEquals(listOf(1L to 8), totalsOf(Site(last = 8)))
        assertEquals(emptyList<Pair<Long, Int>>(), totalsOf(Site(last = 100)))
    }

    private suspend fun totalsOf(site: Site): List<Pair<Long, Int>> {
        val totals = mutableListOf<Pair<Long, Int>>()
        NewChapterScanner(CoroutineScope(Dispatchers.Unconfined), site, OfflineChapterRepository(EmptyDao()), pauseMs = 0) { id, total ->
            totals += id to total
        }.scanOne(ScanTarget(1, url(5)))
        return totals
    }

    private companion object {
        fun url(n: Int) = "https://site.vn/truyen-a/chuong-$n"
    }
}
