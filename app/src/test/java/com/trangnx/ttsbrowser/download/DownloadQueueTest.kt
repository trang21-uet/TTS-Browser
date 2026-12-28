package com.trangnx.ttsbrowser.download

import com.trangnx.ttsbrowser.data.db.OfflineChapterCount
import com.trangnx.ttsbrowser.data.db.OfflineChapterDao
import com.trangnx.ttsbrowser.data.db.OfflineChapterEntity
import com.trangnx.ttsbrowser.data.db.OfflineChapterSummary
import com.trangnx.ttsbrowser.data.db.OfflineChapterUrls
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ChapterLoader
import com.trangnx.ttsbrowser.extraction.ContentSource
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stories named by a letter; every page waits until [open] lets its story through. */
class DownloadQueueTest {
    private val saved = mutableMapOf<String, OfflineChapterEntity>()
    private val dao = object : OfflineChapterDao {
        override suspend fun find(url: String) = saved[url]
        override suspend fun upsert(chapter: OfflineChapterEntity) { saved[chapter.url] = chapter }
        override suspend fun clearAudioPending(url: String) = Unit
        override fun observeCounts() = emptyFlow<List<OfflineChapterCount>>()
        override fun observeNextUrl(url: String): kotlinx.coroutines.flow.Flow<String?> = kotlinx.coroutines.flow.emptyFlow<String?>()
        override fun observeUrls() = emptyFlow<List<OfflineChapterUrls>>()
        override fun observeSummaries() = emptyFlow<List<OfflineChapterSummary>>()
        override suspend fun deleteForBook(bookId: Long) = Unit
    }
    private val gates = mutableMapOf<Char, CompletableDeferred<Unit>>()
    private val broken = mutableSetOf<Char>()
    private val loaded = mutableListOf<String>()

    private val site = ChapterLoader { url ->
        loaded += url
        gate(url.first()).await()
        val number = url.drop(1).toInt()
        if (url.first() in broken) ExtractionResult.Failure(ExtractionResult.Reason.LoadFailed)
        else ExtractionResult.Success(chapter(url, "${url.first()}${number + 1}"), emptyList(), selectorMissed = false)
    }
    private val downloader =
        ChapterDownloader(CoroutineScope(Dispatchers.Unconfined), site, OfflineChapterRepository(dao) { 1L }, pauseMs = 0)

    private fun gate(story: Char) = gates.getOrPut(story) { CompletableDeferred() }
    private fun open(story: Char) = gate(story).complete(Unit)
    private fun start(story: Char, count: Int = 2) = downloader.start(id(story), "$story", "${story}1", count)
    private fun id(story: Char) = (story - 'a').toLong()
    private fun waiting() = downloader.queue.value.map { it.bookTitle }
    private fun nextResult() = runBlocking { downloader.results.first() }

    @Test
    fun storiesDownloadOneAfterAnotherInOrder() {
        assertEquals(DownloadStartResult.Started, start('a'))
        assertEquals(DownloadStartResult.Queued, start('b'))
        assertEquals(DownloadStartResult.Queued, start('c'))
        assertEquals(listOf("b", "c"), waiting())
        assertEquals(listOf("a1"), loaded)

        open('a')
        assertEquals(listOf("c"), waiting())
        assertEquals("b", downloader.run.value!!.bookTitle)
        open('b')
        open('c')

        assertEquals(listOf("a1", "a2", "b1", "b2", "c1", "c2"), loaded)
        assertTrue(waiting().isEmpty())
        assertEquals(listOf("a", "b", "c"), List(3) { nextResult() }.map { it.bookTitle })
    }

    @Test
    fun aFailedStoryDoesNotStopTheQueueAndCanBeRetried() {
        broken += 'a'
        start('a')
        start('b')
        open('a')
        assertEquals("b", downloader.run.value!!.bookTitle)
        assertEquals(listOf("a"), downloader.failed.value.map { it.bookTitle })

        broken.clear()
        assertEquals(DownloadStartResult.Queued, downloader.retry(downloader.failed.value.single()))
        assertTrue(downloader.failed.value.isEmpty())
        assertEquals(listOf("a"), waiting())
        open('b')

        assertEquals(DownloadState.Finished(id('a'), "a", done = 2, reachedEnd = false), downloader.state.value)
        assertTrue(downloader.failed.value.isEmpty())
    }

    @Test
    fun stoppingOneStoryStartsTheNextAndTheStoppedOneStaysStopped() {
        start('a')
        start('b')
        downloader.cancel()
        assertTrue(nextResult().cancelled)
        assertEquals(id('b'), (downloader.state.value as DownloadState.Running).bookId)
        assertTrue(downloader.failed.value.isEmpty())

        open('a')
        assertEquals(id('b'), (downloader.state.value as DownloadState.Running).bookId)

        // The job of the second download is the one to stop now.
        downloader.cancel()
        open('b')
        assertTrue((downloader.state.value as DownloadState.Finished).cancelled)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun queueingAStoryAgainReplacesItsWaitingDownload() {
        start('a')
        start('b', count = 2)
        start('c')
        start('b', count = 7)
        assertEquals(listOf("b" to 7, "c" to 2), downloader.queue.value.map { it.bookTitle to it.total })
    }

    @Test
    fun waitingStoriesCanBeTakenOut() {
        start('a')
        start('b')
        start('c')
        start('d')
        downloader.removeFromQueue(downloader.queue.value.first { it.bookId == id('b') })
        assertEquals(listOf("c", "d"), waiting())
        downloader.clearQueue()
        open('a')
        assertEquals(listOf("a1", "a2"), loaded)
    }

    @Test
    fun forgettingAStoryDropsItsDownloadsOnly() {
        start('a')
        start('b')
        start('c')
        downloader.forget(id('b'))
        assertEquals(listOf("c"), waiting())
        downloader.forget(id('a'))
        assertEquals("c", downloader.run.value!!.bookTitle)
        downloader.forget(id('c'))
        assertNull(downloader.run.value)
    }

    private fun chapter(url: String, next: String) = Chapter(
        url = url,
        title = url,
        paragraphs = listOf("Nội dung $url."),
        prevUrl = null,
        nextUrl = next,
        source = ContentSource.Readability,
        pageTitle = "Truyện",
        startsWithTitle = false,
    )
}
