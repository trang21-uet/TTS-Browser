package com.trangnx.ttsbrowser.download

import android.database.SQLException
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ChapterLoader
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.extraction.StoryAddress
import com.trangnx.ttsbrowser.text.ChapterNumbers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A saved story and the chapter its reading stopped at. */
data class ScanTarget(val bookId: Long, val chapterUrl: String)

/**
 * Looks for new chapters of saved stories: from the chapter being read, follows the `nextUrl` links to the
 * newest chapter published (chapters downloaded before are read from the store, others from the site, one
 * page at a time with a short pause). The story's chapter count learned on the way goes to [onTotalFound].
 * One scan at a time; a story whose page cannot be loaded has no result, and one that [isCompleted] is skipped.
 */
class NewChapterScanner(
    private val scope: CoroutineScope,
    private val online: ChapterLoader,
    private val store: OfflineChapterRepository,
    private val pauseMs: Long = ChapterDownloader.PAUSE_BETWEEN_PAGES_MS,
    /** The edition a story is read in, given the chapter being read; null: as the site links. */
    private val editionOf: suspend (url: String) -> String? = { null },
    /** The story is finished: nothing to look for. Asked right before each story, so a mark set during a scan counts. */
    private val isCompleted: suspend (bookId: Long) -> Boolean = { false },
    private val onTotalFound: suspend (bookId: Long, total: Int) -> Unit = { _, _ -> },
) {
    private val _results = MutableStateFlow<Map<Long, NewChapters>>(emptyMap())

    /** Story id → what its latest scan found. */
    val results: StateFlow<Map<Long, NewChapters>> = _results.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private var job: Job? = null

    /** Scans [targets]; with [onlyUnscanned], only those without a result yet. No-op while a scan runs. */
    fun scan(targets: List<ScanTarget>, onlyUnscanned: Boolean = false) {
        if (job?.isActive == true) return
        val todo = if (onlyUnscanned) targets.filter { it.bookId !in _results.value } else targets
        if (todo.isEmpty()) return
        _scanning.value = true
        job = scope.launch {
            try {
                for (target in todo) {
                    if (skips(target.bookId)) continue
                    val found = scanOne(target) ?: continue
                    _results.update { it + (target.bookId to found) }
                }
            } finally {
                _scanning.value = false
            }
        }
    }

    /** Scans [targets] without a result yet, after the scan running now (if any) instead of being dropped. */
    suspend fun scanAfterCurrent(targets: List<ScanTarget>) {
        while (job?.isActive == true) job?.join()
        scan(targets, onlyUnscanned = true)
    }

    private suspend fun skips(bookId: Long): Boolean = try {
        isCompleted(bookId)
    } catch (_: SQLException) {
        false
    }

    internal suspend fun scanOne(target: ScanTarget): NewChapters? {
        val edition = editionOf(target.chapterUrl)
        val current = chapterAt(target.chapterUrl, edition = null, pause = false)?.chapter ?: return null
        val seen = hashSetOf(target.chapterUrl)
        val found = mutableListOf<NewChapter>()
        var last = current
        var total = current.totalChapters ?: 0
        var notStored = 0
        var atLeast = false
        var url = current.nextUrl
        while (url != null && seen.add(url)) {
            // At the limit, or the page failed: more may follow.
            val next = if (notStored < SCAN_LIMIT) chapterAt(url, edition, pause = true) else null
            if (next == null) {
                atLeast = true
                break
            }
            last = next.chapter
            found += NewChapter(link = url, url = last.url, title = last.title)
            if (!next.stored) notStored++
            total = maxOf(total, last.totalChapters ?: 0)
            url = last.nextUrl
        }
        // The newest chapter's own number counts too, for sites that do not list their chapters.
        if (!atLeast) total = maxOf(total, ChapterNumbers.of(last.title, last.url) ?: 0)
        if (total > 0) saveTotal(target.bookId, total)
        return NewChapters(target.chapterUrl, found, atLeast)
    }

    private suspend fun saveTotal(bookId: Long, total: Int) {
        try {
            onTotalFound(bookId, total)
        } catch (_: SQLException) {
            // Storage failure: the old count stays.
        }
    }

    /** A chapter on the way; [stored]: it is downloaded. */
    private class Step(val chapter: Chapter, val stored: Boolean)

    /** The chapter at [url]: the stored one (in [edition] first) when it links onwards, else loaded from the site. Null if it fails. */
    private suspend fun chapterAt(url: String, edition: String?, pause: Boolean): Step? {
        val stored = try {
            edition?.let { StoryAddress.inEdition(url, it) }?.let { store.find(it) } ?: store.find(url)
        } catch (_: SQLException) {
            null
        }
        val storedStep = stored?.let { Step(it, stored = true) }
        if (stored?.nextUrl != null) return storedStep
        val page = stored?.url ?: url
        if (pause) delay(pauseMs)
        val result = try {
            online.load(page)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return storedStep
        }
        val fresh = (result as? ExtractionResult.Success)?.chapter ?: return storedStep
        // A stored newest chapter may have gained a next link: keep the link.
        if (stored != null && fresh.nextUrl != null) {
            try {
                store.updateNextLink(page, fresh)
            } catch (_: SQLException) {
                // The stored copy stays.
            }
        }
        return Step(fresh, stored = stored != null)
    }

    companion object {
        /** Chapters not downloaded yet followed per story; a story further ahead shows "N+". */
        const val SCAN_LIMIT = 30
    }
}
