package com.trangnx.ttsbrowser.download

import com.trangnx.ttsbrowser.data.db.OfflineChapterCount
import com.trangnx.ttsbrowser.data.db.OfflineChapterDao
import com.trangnx.ttsbrowser.data.db.OfflineChapterEntity
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ChapterLoader
import com.trangnx.ttsbrowser.extraction.ContentSource
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.extraction.OfflineFirstChapterLoader
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-memory DAO; Unconfined scope + no pause make each download run to its end inside `start`. */
class ChapterDownloaderTest {
    private class FakeDao : OfflineChapterDao {
        val rows = MutableStateFlow<Map<String, OfflineChapterEntity>>(emptyMap())
        override suspend fun find(url: String) = rows.value.values.firstOrNull { it.url == url || it.requestedUrl == url }
        override suspend fun upsert(chapter: OfflineChapterEntity) {
            rows.value = rows.value + (chapter.url to chapter)
        }
        override suspend fun clearAudioPending(url: String) {
            rows.value[url]?.let { rows.value = rows.value + (url to it.copy(audioPending = false)) }
        }
        override fun observeCounts(): Flow<List<OfflineChapterCount>> =
            rows.map { all -> all.values.filterNot { it.audioPending }.groupBy { it.bookId }.map { (id, list) -> OfflineChapterCount(id, list.size) } }
        override fun observeNextUrl(url: String): kotlinx.coroutines.flow.Flow<String?> = rows.map { it[url]?.nextUrl }
        override fun observeUrls() = kotlinx.coroutines.flow.emptyFlow<List<com.trangnx.ttsbrowser.data.db.OfflineChapterUrls>>()
        override fun observeSummaries() = kotlinx.coroutines.flow.flowOf(emptyList<com.trangnx.ttsbrowser.data.db.OfflineChapterSummary>())
        override suspend fun deleteForBook(bookId: Long) {
            rows.value = rows.value.filterValues { it.bookId != bookId }
        }
    }

    /** Site with chapters 1..[last]; chapter n links to n+1. [failAt]: that chapter fails to load. */
    private class FakeSite(private val last: Int, var failAt: Int? = null) : ChapterLoader {
        val loaded = mutableListOf<String>()
        override suspend fun load(url: String): ExtractionResult {
            loaded += url
            val n = url.substringAfterLast('-').toInt()
            if (n == failAt) return ExtractionResult.Failure(ExtractionResult.Reason.LoadFailed)
            return ExtractionResult.Success(chapter(n, if (n < last) url(n + 1) else null), emptyList(), selectorMissed = false)
        }
    }

    private val dao = FakeDao()
    private val store = OfflineChapterRepository(dao) { 42L }

    private fun downloader(site: ChapterLoader) =
        ChapterDownloader(CoroutineScope(Dispatchers.Unconfined), site, store, pauseMs = 0)

    @Test
    fun downloadsTheChosenNumberOfChaptersFollowingNextLinks() {
        val site = FakeSite(last = 10)
        val downloader = downloader(site)
        assertEquals(DownloadStartResult.Started, downloader.start(1, "Truyện", url(3), count = 4))
        assertEquals(listOf(url(3), url(4), url(5), url(6)), site.loaded)
        assertEquals(setOf(url(3), url(4), url(5), url(6)), dao.rows.value.keys)
        assertEquals(DownloadState.Finished(1, "Truyện", done = 4, reachedEnd = false), downloader.state.value)
    }

    @Test
    fun stopsAtTheLastChapter() {
        val downloader = downloader(FakeSite(last = 3))
        downloader.start(1, "T", url(2), count = 10)
        assertEquals(DownloadState.Finished(1, "T", done = 2, reachedEnd = true), downloader.state.value)
    }

    @Test
    fun reportsFailureWithChaptersDoneSoFar() {
        val downloader = downloader(FakeSite(last = 10, failAt = 3))
        downloader.start(1, "T", url(1), count = 5)
        assertEquals(
            DownloadState.Finished(1, "T", done = 2, reachedEnd = false, failure = ExtractionResult.Reason.LoadFailed),
            downloader.state.value,
        )
        assertEquals(2, dao.rows.value.size)
    }

    @Test
    fun retryContinuesFromTheFailedChapter() {
        val site = FakeSite(last = 10, failAt = 3)
        val downloader = downloader(site)
        downloader.start(1, "T", url(1), count = 5)
        assertEquals(ChapterStep.Failed, downloader.run.value!!.chapters.last().step)

        site.failAt = null

        assertEquals(DownloadStartResult.Started, downloader.retry())
        assertEquals(DownloadState.Finished(1, "T", done = 5, reachedEnd = false), downloader.state.value)
        assertEquals((1..5).map(::url), downloader.run.value!!.chapters.map { it.url })
        assertTrue(downloader.run.value!!.chapters.all { it.step == ChapterStep.Done })
        assertEquals(DownloadStartResult.Rejected, downloader.retry())
    }

    @Test
    fun alreadyDownloadedChaptersAreNotLoadedAgainButFollowed() {
        val first = FakeSite(last = 10)
        downloader(first).start(1, "T", url(1), count = 3)
        val second = FakeSite(last = 10)
        downloader(second).start(1, "T", url(1), count = 5)
        assertEquals(listOf(url(4), url(5)), second.loaded)
        assertEquals(5, dao.rows.value.size)
    }

    @Test
    fun storedLastChapterIsCheckedAgainForNewerChapters() {
        downloader(FakeSite(last = 2)).start(1, "T", url(1), count = 5)
        val updated = FakeSite(last = 4)
        val downloader = downloader(updated)
        downloader.start(1, "T", url(1), count = 5)
        assertEquals(listOf(url(2), url(3), url(4)), updated.loaded)
        assertEquals(DownloadState.Finished(1, "T", done = 4, reachedEnd = true), downloader.state.value)
    }

    /** The same site after its pages changed: other text, chapter 2 gone, chapter 3 redirected to 4. */
    private fun changedSite(loaded: MutableList<String>, failAt: () -> Int? = { null }) = ChapterLoader { url ->
        loaded += url
        when (val n = url.substringAfterLast('-').toInt()) {
            failAt() -> ExtractionResult.Failure(ExtractionResult.Reason.LoadFailed)
            2 -> ExtractionResult.Failure(ExtractionResult.Reason.NoContent)
            3 -> ExtractionResult.Success(chapter(4, null), emptyList(), selectorMissed = false)
            else -> ExtractionResult.Success(chapter(n, null).copy(paragraphs = listOf("Mới $n.")), emptyList(), selectorMissed = false)
        }
    }

    @Test
    fun reloadReplacesTheTextOfChaptersThatAreStillThere() {
        downloader(FakeSite(last = 10)).start(1, "T", url(1), count = 4)
        val before = dao.rows.value
        val loaded = mutableListOf<String>()
        val downloader = downloader(changedSite(loaded))
        val urls = (1..4).map(::url)

        assertEquals(DownloadStartResult.Started, downloader.reload(1, "T", urls))

        assertEquals(urls, loaded)
        assertEquals(DownloadState.Finished(1, "T", done = 4, reachedEnd = false), downloader.state.value)
        assertEquals(before.getValue(url(2)), dao.rows.value.getValue(url(2)))
        assertEquals(before.getValue(url(3)), dao.rows.value.getValue(url(3)))
        val first = runBlocking { store.find(url(1)) }!!
        assertEquals(listOf("Mới 1."), first.paragraphs)
        assertEquals("the link the page no longer has is kept", url(2), first.nextUrl)
    }

    @Test
    fun aFailedReloadGoesOnFromTheFailedChapter() {
        downloader(FakeSite(last = 10)).start(1, "T", url(1), count = 4)
        val loaded = mutableListOf<String>()
        var failAt: Int? = 4
        val downloader = downloader(changedSite(loaded) { failAt })
        downloader.reload(1, "T", (1..4).map(::url))
        assertEquals(ExtractionResult.Reason.LoadFailed, (downloader.state.value as DownloadState.Finished).failure)

        failAt = null
        loaded.clear()
        assertEquals(DownloadStartResult.Started, downloader.retry())
        assertEquals(listOf(url(4)), loaded)
        assertEquals(DownloadState.Finished(1, "T", done = 4, reachedEnd = false), downloader.state.value)
    }

    @Test
    fun aChapterWithoutItsAudioDoesNotCountUntilItIsComplete() = runBlocking {
        val downloader = downloader(FakeSite(last = 10))
        val voice = DownloadVoice(com.trangnx.ttsbrowser.data.settings.SpeechEngine.Edge, "x")
        downloader.start(1, "T", url(1), count = 2, voice = voice) // no maker: the voice fails
        assertEquals(emptyMap<Long, Int>(), store.counts.first())
        assertEquals(chapter(1, url(2)), store.find(url(1)))

        downloader.retry(voice = null)
        assertEquals(mapOf(1L to 2), store.counts.first())

        // Complete chapters stay complete when another voice fails on them.
        downloader.start(1, "T", url(1), count = 2, voice = voice)
        assertEquals(mapOf(1L to 2), store.counts.first())
    }

    @Test
    fun rejectsInvalidCount() {
        assertEquals(DownloadStartResult.Rejected, downloader(FakeSite(last = 3)).start(1, "T", url(1), count = 0))
    }

    @Test
    fun offlineFirstLoaderReadsDownloadedChapterWithoutTheSite() = runBlocking {
        downloader(FakeSite(last = 5)).start(1, "T", url(1), count = 2)
        val site = FakeSite(last = 5)
        val loader = OfflineFirstChapterLoader(store, site, CoroutineScope(Dispatchers.Unconfined))

        val offline = loader.load(url(2)) as ExtractionResult.Success
        assertEquals(chapter(2, url(3)), offline.chapter)
        assertTrue(offline.sentences.isNotEmpty())
        assertTrue(site.loaded.isEmpty())

        loader.load(url(3))
        assertEquals(listOf(url(3)), site.loaded)
    }

    /** The page of the newest chapter now has other text (an edit, a note) than when it was downloaded. */
    private class EditedSite(private val next: String?) : ChapterLoader {
        override suspend fun load(url: String): ExtractionResult {
            val n = url.substringAfterLast('-').toInt()
            val edited = chapter(n, next).copy(paragraphs = listOf("Chương $n", "Đoạn đã sửa."), totalChapters = 9)
            return ExtractionResult.Success(edited, emptyList(), selectorMissed = false)
        }
    }

    @Test
    fun newestDownloadedChapterKeepsTheTextItsAudioWasMadeFrom() = runBlocking {
        downloader(FakeSite(last = 2)).start(1, "T", url(1), count = 2)

        val opened = OfflineFirstChapterLoader(store, EditedSite(next = null), CoroutineScope(Dispatchers.Unconfined)).load(url(2)) as ExtractionResult.Success

        assertEquals(chapter(2, null).paragraphs, opened.chapter.paragraphs)
        assertEquals(chapter(2, null).paragraphs, opened.sentences.map { it.text })
    }

    @Test
    fun newestDownloadedChapterGainsOnlyTheNextLink() = runBlocking {
        downloader(FakeSite(last = 2)).start(1, "T", url(1), count = 2)

        OfflineFirstChapterLoader(store, EditedSite(next = url(3)), CoroutineScope(Dispatchers.Unconfined)).load(url(2))

        assertEquals(chapter(2, url(3)), store.find(url(2)))
        assertEquals(url(3), store.nextUrl(url(2)).first())
    }

    @Test
    fun newestDownloadedChapterOpensWithoutWaitingForItsPage() = runBlocking {
        downloader(FakeSite(last = 2)).start(1, "T", url(1), count = 2)
        val page = CompletableDeferred<ExtractionResult>()
        var checks = 0
        val slowSite = ChapterLoader {
            checks++
            page.await()
        }
        val loader = OfflineFirstChapterLoader(store, slowSite, CoroutineScope(Dispatchers.Unconfined))

        val opened = withTimeout(5_000) {
            loader.load(url(2))
            loader.load(url(2)) as ExtractionResult.Success
        }
        assertEquals(chapter(2, null), opened.chapter)
        assertEquals(1, checks)

        page.complete(EditedSite(next = url(3)).load(url(2)))
        assertEquals(url(3), store.nextUrl(url(2)).first())
    }

    @Test
    fun newestDownloadedChapterOpensWhenItsPageFails() = runBlocking {
        downloader(FakeSite(last = 2)).start(1, "T", url(1), count = 2)
        val loader = OfflineFirstChapterLoader(store, { error("no network") }, CoroutineScope(Dispatchers.Unconfined))

        assertEquals(chapter(2, null), (loader.load(url(2)) as ExtractionResult.Success).chapter)
    }

    @Test
    fun scanningKeepsTheTextOfDownloadedChapters() = runBlocking {
        downloader(FakeSite(last = 2)).start(1, "T", url(1), count = 2)
        val site = ChapterLoader { if (it == url(2)) EditedSite(next = url(3)).load(it) else FakeSite(last = 3).load(it) }

        NewChapterScanner(CoroutineScope(Dispatchers.Unconfined), site, store, pauseMs = 0).scanOne(ScanTarget(1, url(1)))

        assertEquals(chapter(2, url(3)), store.find(url(2)))
    }

    private companion object {
        fun url(n: Int) = "https://site.vn/truyen-a/chuong-$n"

        fun chapter(n: Int, next: String?) = Chapter(
            url = url(n),
            title = "Chương $n",
            paragraphs = listOf("Chương $n", "Đoạn một của chương $n.", "Đoạn hai."),
            prevUrl = if (n > 1) url(n - 1) else null,
            nextUrl = next,
            source = ContentSource.Readability,
            pageTitle = "Truyện A",
            startsWithTitle = true,
        )
    }
}
