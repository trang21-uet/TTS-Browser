package com.trangnx.ttsbrowser.download

import android.database.SQLException
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ChapterLoader
import com.trangnx.ttsbrowser.extraction.ExtractionResult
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
 * The chapters published after [fromUrl] (the chapter being read when the story was scanned): [count] of
 * them, the first being [firstUrl] / [firstTitle]. [atLeast]: the scan stopped early, so there may be more.
 */
data class NewChapters(
    val fromUrl: String,
    val count: Int,
    val firstUrl: String?,
    val firstTitle: String?,
    val atLeast: Boolean = false,
)

/**
 * Looks for new chapters of saved stories: from the chapter being read, follows the `nextUrl` links to the
 * newest chapter published (chapters downloaded before are read from the store, others from the site, one
 * page at a time with a short pause). Nothing is stored. One scan at a time; a story whose page cannot be
 * loaded has no result.
 */
class NewChapterScanner(
    private val scope: CoroutineScope,
    private val online: ChapterLoader,
    private val store: OfflineChapterRepository,
    private val pauseMs: Long = ChapterDownloader.PAUSE_BETWEEN_PAGES_MS,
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
                    val found = scanOne(target) ?: continue
                    _results.update { it + (target.bookId to found) }
                }
            } finally {
                _scanning.value = false
            }
        }
    }

    internal suspend fun scanOne(target: ScanTarget): NewChapters? {
        val current = chapterAt(target.chapterUrl, pause = false) ?: return null
        val seen = hashSetOf(target.chapterUrl)
        var url = current.nextUrl
        var count = 0
        var firstLink: String? = null
        var firstTitle: String? = null
        var atLeast = false
        while (url != null && seen.add(url)) {
            if (count >= SCAN_LIMIT) {
                atLeast = true
                break
            }
            val chapter = chapterAt(url, pause = true)
            if (chapter == null) {
                atLeast = true // the page failed: more may follow
                break
            }
            if (firstLink == null) {
                firstLink = url
                firstTitle = chapter.title
            }
            count++
            url = chapter.nextUrl
        }
        return NewChapters(target.chapterUrl, count, firstLink, firstTitle, atLeast)
    }

    /** The chapter at [url]: the stored one when it links onwards, else loaded from the site. Null if it fails. */
    private suspend fun chapterAt(url: String, pause: Boolean): Chapter? {
        val stored = try {
            store.find(url)
        } catch (_: SQLException) {
            null
        }
        if (stored?.nextUrl != null) return stored
        if (pause) delay(pauseMs)
        val result = try {
            online.load(url)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return stored
        }
        val fresh = (result as? ExtractionResult.Success)?.chapter ?: return stored
        // A stored newest chapter may have gained a next link: keep the newer copy.
        if (stored != null && fresh.nextUrl != null) {
            try {
                store.refresh(url, fresh)
            } catch (_: SQLException) {
                // The stored copy stays.
            }
        }
        return fresh
    }

    companion object {
        /** Chapters followed per story; a story further ahead shows "N+". */
        const val SCAN_LIMIT = 30
    }
}
