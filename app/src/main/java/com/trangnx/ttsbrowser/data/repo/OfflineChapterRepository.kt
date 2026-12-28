package com.trangnx.ttsbrowser.data.repo

import com.trangnx.ttsbrowser.data.db.OfflineChapterDao
import com.trangnx.ttsbrowser.data.db.OfflineChapterEntity
import com.trangnx.ttsbrowser.data.db.OfflineChapterSummary
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ContentSource
import com.trangnx.ttsbrowser.extraction.StoryKey
import com.trangnx.ttsbrowser.tts.stream.AudioDiskStore
import com.trangnx.ttsbrowser.tts.stream.ChapterAudioUsage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

/** One downloaded chapter and the audio made for it (null: none). */
data class DownloadedChapter(val chapter: OfflineChapterSummary, val audio: ChapterAudioUsage?)

/** A story's downloaded chapters, in download order. */
data class BookDownloads(val bookId: Long, val bookTitle: String, val chapters: List<DownloadedChapter>) {
    val audioBytes: Long get() = chapters.sumOf { it.audio?.bytes ?: 0L }
    val chaptersWithAudio: Int get() = chapters.count { !it.chapter.audioPending && (it.audio?.sentences ?: 0) > 0 }
}

/** Chapters of saved stories downloaded ahead for reading without loading the page, and their [audio]. */
class OfflineChapterRepository(
    private val dao: OfflineChapterDao,
    private val audio: AudioDiskStore? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Book id → number of downloaded chapters, without those whose audio is not done (books without any are absent). */
    val counts: Flow<Map<Long, Int>> = dao.observeCounts().map { rows -> rows.associate { it.bookId to it.count } }

    /** Every URL that finds a downloaded chapter, without those whose audio is not done. */
    val urls: Flow<Set<String>> = dao.observeUrls().map { rows -> rows.flatMapTo(HashSet()) { listOf(it.url, it.requestedUrl) } }

    /**
     * Downloaded chapters by story, with the audio made for each. The audio files are read again when the
     * chapters change and on every [refresh] emission (audio is made after a chapter is stored).
     */
    fun downloads(refresh: Flow<Any?>): Flow<List<BookDownloads>> = combine(dao.observeSummaries(), refresh.onStart { emit(Unit) }) { rows, _ ->
        rows
    }.map { rows ->
        rows.groupBy { it.bookId }.map { (bookId, chapters) ->
            val usage = audio?.let { withContext(Dispatchers.IO) { it.usage(bookId) } }.orEmpty()
            BookDownloads(bookId, chapters.first().bookTitle, chapters.map { DownloadedChapter(it, usage[it.url]) })
        }
    }

    /** The downloaded chapter reached by [url], or null. */
    suspend fun find(url: String): Chapter? = dao.find(url)?.let(::toChapter)

    /** The next link stored for the downloaded chapter [url], also when it is found later; null: none. */
    fun nextUrl(url: String): Flow<String?> = dao.observeNextUrl(url)

    /**
     * Stores [chapter] of story [bookId], reached by [requestedUrl]; replaces an earlier download. [withAudio]: it
     * counts as downloaded only after [markComplete], unless the same text was complete before.
     */
    suspend fun save(bookId: Long, requestedUrl: String, chapter: Chapter, withAudio: Boolean = false) {
        val entity = toEntity(bookId, requestedUrl, chapter)
        dao.upsert(entity.copy(audioPending = withAudio && !isComplete(entity)))
    }

    private suspend fun isComplete(entity: OfflineChapterEntity): Boolean =
        dao.find(entity.url)?.let { it.url == entity.url && it.text == entity.text && !it.audioPending } == true

    /** The downloaded chapter whose own URL is [url] has its audio, or is wanted without. */
    suspend fun markComplete(url: String) = dao.clearAudioPending(url)

    /**
     * Gives the downloaded chapter reached by [url] the next link its page, loaded again as [fresh], has by now;
     * no-op if none is stored. Its text stays: the audio is found by the exact text it was made from.
     */
    suspend fun updateNextLink(url: String, fresh: Chapter) {
        val old = dao.find(url) ?: return
        if (old.url == fresh.url && fresh.nextUrl != null) dao.upsert(old.copy(nextUrl = fresh.nextUrl))
    }

    /** Gives the downloaded chapter [fresh] was read again from its new text; null if it is not stored any more. [withAudio]: as in [save]. */
    suspend fun replaceText(fresh: Chapter, withAudio: Boolean = false): Chapter? {
        val old = dao.find(fresh.url)?.takeIf { it.url == fresh.url } ?: return null
        val chapter = fresh.copy(nextUrl = fresh.nextUrl ?: old.nextUrl, prevUrl = fresh.prevUrl ?: old.prevUrl)
        val entity = toEntity(old.bookId, old.requestedUrl, chapter)
        val pending = old.audioPending || (withAudio && !isComplete(entity))
        dao.upsert(entity.copy(savedAt = old.savedAt, audioPending = pending))
        return chapter
    }

    /** The downloaded chapters rules saved for [scopes] (stories or sites, see `ContentRuleEntity`) are for, by story. */
    suspend fun chaptersIn(scopes: Set<String>): List<BookDownloads> = dao.observeSummaries().first()
        .filter { StoryKey.of(it.url) in scopes || hostOf(it.url) in scopes }
        .groupBy { it.bookId }
        .map { (bookId, chapters) -> BookDownloads(bookId, chapters.first().bookTitle, chapters.map { DownloadedChapter(it, audio = null) }) }

    /** URLs of story [bookId]'s downloaded chapters that have audio. */
    suspend fun chaptersWithAudio(bookId: Long): Set<String> =
        audio?.let { store -> withContext(Dispatchers.IO) { store.usage(bookId).filterValues { it.sentences > 0 }.keys } }.orEmpty()

    /** Bytes of audio made for story [bookId]'s downloaded chapters; reads the files off the main thread. */
    suspend fun audioBytes(bookId: Long): Long =
        audio?.let { store -> withContext(Dispatchers.IO) { store.usage(bookId).values.sumOf { it.bytes } } } ?: 0L

    suspend fun deleteForBook(bookId: Long) {
        dao.deleteForBook(bookId)
        audio?.let { withContext(Dispatchers.IO) { it.deleteForBook(bookId) } }
    }

    internal fun toEntity(bookId: Long, requestedUrl: String, chapter: Chapter) = OfflineChapterEntity(
        url = chapter.url,
        requestedUrl = requestedUrl,
        bookId = bookId,
        title = chapter.title,
        text = chapter.paragraphs.joinToString(PARAGRAPH_SEPARATOR),
        startsWithTitle = chapter.startsWithTitle,
        prevUrl = chapter.prevUrl,
        nextUrl = chapter.nextUrl,
        pageTitle = chapter.pageTitle,
        source = chapter.source.name,
        savedAt = clock(),
    )

    internal fun toChapter(entity: OfflineChapterEntity) = Chapter(
        url = entity.url,
        title = entity.title,
        paragraphs = entity.text.split(PARAGRAPH_SEPARATOR).filter { it.isNotEmpty() },
        prevUrl = entity.prevUrl,
        nextUrl = entity.nextUrl,
        source = ContentSource.entries.firstOrNull { it.name == entity.source } ?: ContentSource.Readability,
        pageTitle = entity.pageTitle,
        startsWithTitle = entity.startsWithTitle,
    )

    private companion object {
        const val PARAGRAPH_SEPARATOR = "\n"
    }
}
