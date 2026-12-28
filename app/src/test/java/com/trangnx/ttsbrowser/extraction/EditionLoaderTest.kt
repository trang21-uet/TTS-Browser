package com.trangnx.ttsbrowser.extraction

import com.trangnx.ttsbrowser.data.db.OfflineChapterCount
import com.trangnx.ttsbrowser.data.db.OfflineChapterDao
import com.trangnx.ttsbrowser.data.db.OfflineChapterEntity
import com.trangnx.ttsbrowser.data.db.StoryPreferenceDao
import com.trangnx.ttsbrowser.data.db.StoryPreferenceEntity
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.data.repo.StoryEditionRepository
import com.trangnx.ttsbrowser.download.ChapterDownloader
import com.trangnx.ttsbrowser.download.DownloadState
import com.trangnx.ttsbrowser.download.NewChapter
import com.trangnx.ttsbrowser.download.NewChapters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A site like truyendich.me: every "next" link of the hand translation goes to the AI one. */
class EditionLoaderTest {
    private class FakePreferences : StoryPreferenceDao {
        val rows = MutableStateFlow<Map<String, StoryPreferenceEntity>>(emptyMap())
        override suspend fun get(storyKey: String) = rows.value[storyKey]
        override fun observe(storyKey: String) = rows.map { it[storyKey] }
        override suspend fun upsert(preference: StoryPreferenceEntity) {
            rows.value = rows.value + (preference.storyKey to preference)
        }
    }

    private class FakeChapters : OfflineChapterDao {
        val rows = LinkedHashMap<String, OfflineChapterEntity>()
        override suspend fun find(url: String) = rows[url] ?: rows.values.firstOrNull { it.requestedUrl == url }
        override fun observeNextUrl(url: String): Flow<String?> = emptyFlow()
        override suspend fun upsert(chapter: OfflineChapterEntity) { rows[chapter.url] = chapter }
        override suspend fun clearAudioPending(url: String) = Unit
        override fun observeCounts(): Flow<List<OfflineChapterCount>> = emptyFlow()
        override fun observeUrls() = emptyFlow<List<com.trangnx.ttsbrowser.data.db.OfflineChapterUrls>>()
        override fun observeSummaries() = emptyFlow<List<com.trangnx.ttsbrowser.data.db.OfflineChapterSummary>>()
        override suspend fun deleteForBook(bookId: Long) = Unit
    }

    /** The hand translation has chapters up to [handLast], AI all of them. */
    private inner class Site(var handLast: Int, var failure: ExtractionResult.Reason? = null) : ChapterLoader {
        val loaded = mutableListOf<String>()
        override suspend fun load(url: String): ExtractionResult {
            loaded += url
            failure?.let { reason ->
                return ExtractionResult.Failure(reason, checkUrl = url.takeIf { reason == ExtractionResult.Reason.NeedsVerification })
            }
            val n = url.substringAfterLast('-').toInt()
            if (url == hand(n) && n > handLast) return ExtractionResult.Failure(ExtractionResult.Reason.NoContent)
            return ExtractionResult.Success(chapter(url, n), emptyList(), selectorMissed = false)
        }
    }

    private val preferences = FakePreferences()
    private val editions = StoryEditionRepository(preferences) { 1L }
    private var notices = 0

    private fun loader(site: ChapterLoader, copies: Set<String> = emptySet()) =
        EditionLoader(site, editions, hasCopy = { it in copies }) { notices++ }

    private fun ExtractionResult.url() = (this as ExtractionResult.Success).chapter.url

    @Test
    fun staysInTheEditionBeingRead() = runBlocking {
        val loader = loader(Site(handLast = 9))
        assertEquals(hand(2), loader.loadAdjacent(chapter(hand(1), 1), ai(2)).url())
        assertEquals(ai(2), loader.loadAdjacent(chapter(ai(1), 1), ai(2)).url())
        assertEquals(0, notices)
    }

    @Test
    fun aMissingEditionIsStoodInForAndTriedAgainNextTime() = runBlocking {
        val site = Site(handLast = 1)
        val loader = loader(site)
        val second = (loader.loadAdjacent(chapter(hand(1), 1), ai(2)) as ExtractionResult.Success).chapter
        assertEquals(ai(2), second.url)
        val third = (loader.loadAdjacent(second, ai(3)) as ExtractionResult.Success).chapter
        assertEquals(ai(3), third.url)
        assertEquals("told once", 1, notices)

        site.handLast = 9
        assertEquals(hand(4), loader.loadAdjacent(third, ai(4)).url())
    }

    @Test
    fun aNetworkFailureIsNotAMissingEdition() = runBlocking {
        val site = Site(handLast = 9, failure = ExtractionResult.Reason.LoadFailed)
        val result = loader(site).loadAdjacent(chapter(hand(1), 1), ai(2))
        assertEquals(ExtractionResult.Failure(ExtractionResult.Reason.LoadFailed), result)
        assertEquals(listOf(hand(2)), site.loaded)
    }

    @Test
    fun aHumanCheckStopsAtOnce() = runBlocking {
        val site = Site(handLast = 9, failure = ExtractionResult.Reason.NeedsVerification)
        loader(site).loadAdjacent(chapter(hand(1), 1), ai(2))
        assertEquals(1, site.loaded.size)
    }

    @Test
    fun switchingIsRememberedOnlyWhenTheEditionExists() = runBlocking {
        val loader = loader(Site(handLast = 1))
        assertEquals(hand(1), loader.switch(chapter(ai(1), 1), HAND).url())
        assertEquals(HAND, editions.currentFor(ai(5)))

        editions.choose(ai(1), AI)
        assertEquals(ExtractionResult.Failure(ExtractionResult.Reason.EditionMissing), loader.switch(chapter(ai(2), 2), HAND))
        assertEquals(AI, editions.currentFor(hand(5)))
    }

    @Test
    fun openingAnotherEditionFromItsPageChoosesIt() = runBlocking {
        editions.choose(hand(1), HAND)
        editions.openedFromPage(chapter(ai(1), 1).copy(editions = listOf(Edition(HAND, "Bản Dịch"), Edition(AI, "Dịch AI"))))
        assertEquals(AI, editions.currentFor(hand(1)))
        assertEquals(listOf("Bản Dịch", "Dịch AI"), editions.observe(hand(1)).first().known.map { it.label })

        editions.choose(hand(1), HAND)
        editions.openedFromPage(chapter(ai(2), 2).copy(editions = listOf(Edition(AI, "Dịch AI"), Edition(CONVERT, "Convert"))))
        assertEquals("it only stands in for the missing one", HAND, editions.currentFor(hand(1)))
    }

    private val dao = FakeChapters()

    @Test
    fun aHumanCheckIsOpenedInTheEditionDownloaded() {
        val site = Site(handLast = 9, failure = ExtractionResult.Reason.NeedsVerification)
        val downloader = ChapterDownloader(CoroutineScope(Dispatchers.Unconfined), site, OfflineChapterRepository(dao) { 1L }, pauseMs = 0)
        downloader.start(1, "T", ai(1), 3, HAND)
        assertEquals(hand(1), downloader.run.value!!.chapters.last().checkUrl)

        site.failure = null
        downloader.retry()
        assertEquals((1..3).map(::hand), dao.rows.keys.toList())
    }

    private fun download(site: ChapterLoader, from: String, count: Int, edition: String?): DownloadState {
        val downloader = ChapterDownloader(CoroutineScope(Dispatchers.Unconfined), site, OfflineChapterRepository(dao) { 1L }, pauseMs = 0)
        downloader.start(1, "T", from, count, edition)
        return downloader.state.value
    }

    @Test
    fun downloadsTheEditionAskedForBesideTheOther() = runBlocking {
        download(Site(handLast = 9), ai(1), 3, AI)
        download(Site(handLast = 9), ai(1), 3, HAND)
        assertEquals((1..3).map(::ai) + (1..3).map(::hand), dao.rows.keys.toList())
    }

    @Test
    fun aStandInIsDownloadedAndReplacedOnceTheEditionIsPublished() = runBlocking {
        download(Site(handLast = 2), hand(1), 3, HAND)
        assertEquals(listOf(hand(1), hand(2), ai(3)), dao.rows.keys.toList())
        assertEquals("found by the edition asked for, without the site", ai(3), dao.find(hand(3))?.url)

        val site = Site(handLast = 9)
        download(site, hand(1), 3, HAND)
        assertEquals(listOf(hand(3)), site.loaded)
        assertEquals(hand(3), dao.find(hand(3))?.url)
    }

    @Test
    fun readingInOneEditionCountsForChaptersFoundInAnother() {
        val scan = NewChapters(hand(1), (2..4).map { NewChapter(ai(it), ai(it), "Chương $it") })
        assertEquals(2, scan.unseen(hand(2), emptySet())!!.count)
        assertEquals(1, scan.unseen(hand(2), setOf(hand(3)))!!.count)
        assertTrue(scan.unseen(hand(4), emptySet())!!.upToDate)
        assertNull(scan.unseen(hand(9), emptySet()))
    }

    private companion object {
        const val HAND = "/doc-truyen/ten-truyen/"
        const val AI = "/doc-truyen/ai/ten-truyen/"
        const val CONVERT = "/doc-truyen/cv/ten-truyen/"
        fun hand(n: Int) = "https://site.vn${HAND}chuong-$n"
        fun ai(n: Int) = "https://site.vn${AI}chuong-$n"

        fun chapter(url: String, n: Int) = Chapter(
            url = url, title = "Chương $n", paragraphs = listOf("Đoạn $n."), prevUrl = null, nextUrl = ai(n + 1),
            source = ContentSource.Readability,
        )
    }
}
