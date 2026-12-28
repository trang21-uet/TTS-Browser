package com.trangnx.ttsbrowser.download

import com.trangnx.ttsbrowser.data.db.OfflineChapterDao
import com.trangnx.ttsbrowser.data.db.OfflineChapterEntity
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ChapterLoader
import com.trangnx.ttsbrowser.extraction.ContentSource
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.text.SentenceSegmenter
import com.trangnx.ttsbrowser.tts.stream.AudioDiskStore
import com.trangnx.ttsbrowser.tts.stream.NetworkVoice
import com.trangnx.ttsbrowser.tts.stream.StreamingAudioConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class ChapterAudioMakerTest {
    @get:Rule val folder = TemporaryFolder()

    private val synthesized = mutableListOf<String>()
    private var failOn: String? = null

    private fun voice(playerAppliesSpeed: Boolean = false) = NetworkVoice(
        "voice-a",
        StreamingAudioConfig(prefetchCount = 2, fileExtension = "mp3", cacheBytes = 1024, playerAppliesSpeed = playerAppliesSpeed),
    ) { text, rate, _ ->
        if (text == failOn) throw IOException("offline")
        synchronized(synthesized) { synthesized += text }
        "$text@$rate".toByteArray()
    }

    private val store by lazy { AudioDiskStore(folder.newFolder("audio")) }

    private fun maker(voice: NetworkVoice = voice(), rate: Float = 1.5f) =
        ChapterAudioMaker(DownloadVoice(SpeechEngine.Edge, "voice-a", rate, 1f), voice, store, io = Dispatchers.Unconfined)

    private val sentences get() = SentenceSegmenter().segment(CHAPTER.paragraphs).map { it.text }

    @Test
    fun storesEverySentenceAsTheReaderCutsIt() = runBlocking {
        maker().make(1, CHAPTER)
        assertEquals(sentences.toSet(), synthesized.toSet())
        val key = voice().key(sentences.first(), 1.5f, 1f)
        assertArrayEquals("${sentences.first()}@1.5".toByteArray(), store[key])
    }

    @Test
    fun storesTheCompressedAudio() = runBlocking {
        val maker = ChapterAudioMaker(DownloadVoice(SpeechEngine.Edge, "voice-a", 1.5f, 1f), voice(), store,
            io = Dispatchers.Unconfined, compress = { it + 0 })
        maker.make(1, CHAPTER)
        assertArrayEquals("${sentences.first()}@1.5".toByteArray() + 0, store[voice().key(sentences.first(), 1.5f, 1f)])
    }

    @Test
    fun keepsDownloadCountSentencesInFlight() = runBlocking {
        var running = 0
        var most = 0
        val slow = NetworkVoice(
            "voice-b",
            StreamingAudioConfig(prefetchCount = 2, fileExtension = "wav", cacheBytes = 1024, playerAppliesSpeed = true, downloadCount = 4),
        ) { text, _, _ ->
            synchronized(this@ChapterAudioMakerTest) { most = maxOf(most, ++running) }
            delay(if (text.endsWith("0.")) 200 else 20)
            synchronized(this@ChapterAudioMakerTest) { running-- }
            text.toByteArray()
        }
        val chapter = CHAPTER.copy(paragraphs = (1..20).map { "Câu số $it." } + "Câu mười." )
        var progress = 0
        ChapterAudioMaker(DownloadVoice(SpeechEngine.VieNeu, "voice-b"), slow, store, io = Dispatchers.IO)
            .make(1, chapter) { made, _ -> progress = made }
        assertEquals(4, most)
        assertEquals(21, progress)
    }

    @Test
    fun audioMadeByThePlayersSpeedIsKeyedAtNormalSpeed() = runBlocking {
        val voice = voice(playerAppliesSpeed = true)
        maker(voice, rate = 2f).make(1, CHAPTER)
        assertNotNull(store[voice.key(sentences.first(), 0.7f, 1.3f)])
    }

    @Test
    fun usageCountsTheAudioOfEachChapter() = runBlocking {
        maker().make(1, CHAPTER)
        val usage = store.usage(1).getValue(CHAPTER.url)
        assertEquals(sentences.distinct().size, usage.sentences)
        assertTrue(usage.bytes > 0)
        assertTrue(store.usage(2).isEmpty())
    }

    @Test
    fun storedSentencesAreNotSynthesizedAgain() = runBlocking {
        maker().make(1, CHAPTER)
        synthesized.clear()
        maker().make(2, CHAPTER)
        assertTrue(synthesized.isEmpty())
    }

    @Test
    fun deletingOneBookKeepsAudioAnotherBookUses() = runBlocking {
        maker().make(1, CHAPTER)
        maker().make(2, CHAPTER)
        val key = voice().key(sentences.first(), 1.5f, 1f)
        store.deleteForBook(1)
        assertNotNull(store[key])
        store.deleteForBook(2)
        assertNull(store[key])
    }

    @Test
    fun downloadStopsWhenAudioCannotBeMade() {
        failOn = sentences.last()
        val dao = object : OfflineChapterDao {
            val rows = mutableMapOf<String, OfflineChapterEntity>()
            override suspend fun find(url: String) = rows[url]
            override suspend fun upsert(chapter: OfflineChapterEntity) { rows[chapter.url] = chapter }
            override suspend fun clearAudioPending(url: String) { rows[url]?.let { rows[url] = it.copy(audioPending = false) } }
            override fun observeCounts() = flowOf(emptyList<com.trangnx.ttsbrowser.data.db.OfflineChapterCount>())
            override fun observeNextUrl(url: String): kotlinx.coroutines.flow.Flow<String?> = kotlinx.coroutines.flow.emptyFlow<String?>()
            override fun observeUrls() = kotlinx.coroutines.flow.emptyFlow<List<com.trangnx.ttsbrowser.data.db.OfflineChapterUrls>>()
            override fun observeSummaries() = flowOf(emptyList<com.trangnx.ttsbrowser.data.db.OfflineChapterSummary>())
            override suspend fun deleteForBook(bookId: Long) = Unit
        }
        val site = ChapterLoader { ExtractionResult.Success(CHAPTER.copy(url = it), emptyList(), selectorMissed = false) }
        val downloader = ChapterDownloader(
            CoroutineScope(Dispatchers.Unconfined),
            site,
            OfflineChapterRepository(dao),
            pauseMs = 0,
            audioMakerFor = { if (it.voice == "gone") null else maker() },
        )
        downloader.start(1, "T", "https://site.vn/c-1", count = 3, voice = DownloadVoice(SpeechEngine.Edge, "voice-a"))
        assertEquals(DownloadState.Finished(1, "T", done = 0, reachedEnd = false, audioFailed = true), downloader.state.value)
        assertEquals(1, dao.rows.size) // the text stays stored
        val chapter = downloader.run.value!!.chapters.single()
        assertEquals(ChapterStep.Failed, chapter.step)
        assertEquals("Chương 1", chapter.title)
        assertEquals(sentences.size - 1, chapter.audioDone)
        assertEquals(sentences.size, chapter.audioTotal)
        assertTrue(dao.rows.values.single().audioPending)
        assertTrue(downloader.run.value!!.canChangeVoice)

        // A voice that cannot be used at all fails too, instead of storing text only.
        downloader.retry(voice = DownloadVoice(SpeechEngine.VieNeu, "gone"))
        assertTrue((downloader.state.value as DownloadState.Finished).audioFailed)
        assertTrue(dao.rows.values.single().audioPending)

        failOn = null
        val other = DownloadVoice(SpeechEngine.Edge, "voice-b")
        assertEquals(DownloadStartResult.Started, downloader.retry(voice = other))
        assertEquals(DownloadState.Finished(1, "T", done = 2, reachedEnd = true), downloader.state.value)
        assertEquals(other, downloader.run.value!!.voice)
        assertFalse(downloader.run.value!!.canChangeVoice)
        assertTrue(dao.rows.values.none { it.audioPending })
    }

    @Test
    fun downloadVoiceMatchesOnlyTheSameVoiceAndBakedSpeed() {
        val edge = SpeechSettings(engine = SpeechEngine.Edge, edgeVoice = SpeechSettings.EDGE_VOICES[1], rate = 1.4f)
        val voice = DownloadVoice.from(edge)!!
        assertTrue(voice.matches(edge))
        assertFalse(voice.copy(rate = 1.2f).matches(edge))
        val vieneu = SpeechSettings(engine = SpeechEngine.VieNeu, vieneuVoice = "an", rate = 1.7f)
        assertEquals(DownloadVoice(SpeechEngine.VieNeu, "an"), DownloadVoice.from(vieneu))
        assertNull(DownloadVoice.from(SpeechSettings()))
    }

    private companion object {
        val CHAPTER = Chapter(
            url = "https://site.vn/c-1",
            title = "Chương 1",
            paragraphs = listOf("Chương 1", "Câu một. Câu hai, dài hơn một chút!", "Câu ba."),
            prevUrl = null,
            nextUrl = "https://site.vn/c-2",
            source = ContentSource.Readability,
            pageTitle = "Truyện",
            startsWithTitle = true,
        )
    }
}
