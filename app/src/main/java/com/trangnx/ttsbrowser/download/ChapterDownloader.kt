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
import kotlinx.coroutines.launch

sealed interface DownloadState {
    data object Idle : DownloadState

    /** [done] of [total] chapters are downloaded (or were already); [withAudio]: with their audio. */
    data class Running(
        val bookId: Long,
        val bookTitle: String,
        val done: Int,
        val total: Int,
        val withAudio: Boolean = false,
    ) : DownloadState

    /**
     * Ended with [done] chapters. [failure] null: all asked for, or the story had no more chapters
     * ([reachedEnd]); [cancelled]: stopped by the user; [audioFailed]: a chapter's audio could not be made
     * (its text is stored).
     */
    data class Finished(
        val bookId: Long,
        val bookTitle: String,
        val done: Int,
        val reachedEnd: Boolean,
        val cancelled: Boolean = false,
        val failure: ExtractionResult.Reason? = null,
        val audioFailed: Boolean = false,
    ) : DownloadState
}

/**
 * Downloads chapters of a saved story ahead: from a chapter, follows the `nextUrl` links one page at a
 * time and stores each chapter for offline reading. Chapters already downloaded are not loaded again,
 * but their links are followed. When the download is given an audio maker, each chapter's audio is made
 * right after its text, and a chapter counts as done once both are stored.
 * One download at a time; it runs as long as the app process does.
 */
class ChapterDownloader(
    private val scope: CoroutineScope,
    private val online: ChapterLoader,
    private val store: OfflineChapterRepository,
    private val pauseMs: Long = PAUSE_BETWEEN_PAGES_MS,
) {
    private val _state = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val state: StateFlow<DownloadState> = _state.asStateFlow()

    private val _run = MutableStateFlow<DownloadRun?>(null)

    /** The latest download chapter by chapter, for the downloads screen; null before the first one. */
    val run: StateFlow<DownloadRun?> = _run.asStateFlow()

    private var job: Job? = null

    /** The audio of the latest download, so a retry makes it with the same voice. */
    private var lastAudio: suspend () -> ChapterAudioMaker? = { null }

    /**
     * Downloads [count] chapters starting with [fromUrl], with the audio of the maker [audio] gives (none: text
     * only); `false` if a download is already running.
     */
    fun start(
        bookId: Long,
        bookTitle: String,
        fromUrl: String,
        count: Int,
        audio: suspend () -> ChapterAudioMaker? = { null },
    ): Boolean {
        if (job?.isActive == true || count < 1) return false
        lastAudio = audio
        launchRun(DownloadRun(bookId, bookTitle, count, voice = null), fromUrl)
        return true
    }

    /**
     * Continues the latest download from its failed chapter, keeping the chapters already done and the
     * same voice; `false` if a download is running or the latest one has no failed chapter.
     */
    fun retry(): Boolean {
        val run = _run.value ?: return false
        val failed = run.chapters.lastOrNull()?.takeIf { it.step == ChapterStep.Failed } ?: return false
        if (job?.isActive == true) return false
        launchRun(run.copy(chapters = run.chapters.dropLast(1), result = null), failed.url)
        return true
    }

    /** Runs [run] onwards from [fromUrl]: the chapters it lists are done and their links are not followed again. */
    private fun launchRun(run: DownloadRun, fromUrl: String) {
        val done = run.chapters.size
        _state.value = DownloadState.Running(run.bookId, run.bookTitle, done, run.total)
        _run.value = run
        val audio = lastAudio
        job = scope.launch {
            val maker = try {
                audio()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val visited = run.chapters.mapTo(HashSet()) { it.url }
            finish(download(run.bookId, run.bookTitle, fromUrl, done, run.total, visited, maker))
        }
    }

    fun cancel() {
        val running = _state.value as? DownloadState.Running ?: return
        job?.cancel()
        finish(with(running) { DownloadState.Finished(bookId, bookTitle, done, reachedEnd = false, cancelled = true) })
    }

    private fun finish(result: DownloadState.Finished) {
        _state.value = result
        _run.value = _run.value?.let { run ->
            val unfinished = run.chapters.lastOrNull()?.takeIf { it.step != ChapterStep.Done }
            (if (unfinished != null) run.updateLast { it.copy(step = ChapterStep.Failed) } else run).copy(result = result)
        }
    }

    private fun updateRun(change: (DownloadRun) -> DownloadRun) {
        _run.value = _run.value?.let(change)
    }

    /** Forgets a finished download's result once it has been shown. */
    fun clearFinished() {
        if (_state.value is DownloadState.Finished) _state.value = DownloadState.Idle
    }

    private suspend fun download(
        bookId: Long,
        title: String,
        fromUrl: String,
        doneBefore: Int,
        count: Int,
        visited: HashSet<String>, // a site linking back to an earlier chapter must not loop
        audio: ChapterAudioMaker?,
    ): DownloadState.Finished {
        _state.value = DownloadState.Running(bookId, title, doneBefore, total = count, withAudio = audio != null)
        updateRun { it.copy(voice = audio?.choice) }
        var url: String? = fromUrl
        var done = doneBefore
        while (url != null && done < count && visited.add(url)) {
            val pageUrl: String = url
            updateRun { it.copy(chapters = it.chapters + ChapterProgress(pageUrl)) }
            // A stored chapter without a next link may have been the newest one then: check the page again.
            val stored = findStored(url)?.takeIf { it.nextUrl != null }
            val chapter = stored ?: when (val result = loadOnline(url)) {
                is ExtractionResult.Success -> result.chapter
                is ExtractionResult.Failure -> return DownloadState.Finished(bookId, title, done, reachedEnd = false, failure = result.reason)
            }
            if (stored == null) {
                try {
                    store.save(bookId, url, chapter)
                } catch (_: SQLException) {
                    return DownloadState.Finished(bookId, title, done, reachedEnd = false, failure = ExtractionResult.Reason.LoadFailed)
                }
            }
            val step = if (audio != null) ChapterStep.MakingAudio else ChapterStep.Done
            updateRun { run -> run.updateLast { it.copy(title = chapter.title, step = step, stored = stored != null) } }
            if (audio != null && !makeAudio(audio, bookId, chapter)) {
                return DownloadState.Finished(bookId, title, done, reachedEnd = false, audioFailed = true)
            }
            done++
            updateRun { run -> run.updateLast { it.copy(step = ChapterStep.Done) } }
            _state.value = DownloadState.Running(bookId, title, done, count, withAudio = audio != null)
            url = chapter.nextUrl
            // Be gentle with the site: one page at a time, with a short pause.
            if (stored == null && url != null && done < count) delay(pauseMs)
        }
        return DownloadState.Finished(bookId, title, done, reachedEnd = done < count)
    }

    private suspend fun makeAudio(audio: ChapterAudioMaker, bookId: Long, chapter: Chapter): Boolean = try {
        audio.make(bookId, chapter) { made, sentences ->
            updateRun { run -> run.updateLast { it.copy(audioDone = made, audioTotal = sentences) } }
        }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    private suspend fun findStored(url: String): Chapter? = try {
        store.find(url)
    } catch (_: SQLException) {
        null
    }

    private suspend fun loadOnline(url: String): ExtractionResult = try {
        online.load(url)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        ExtractionResult.Failure(ExtractionResult.Reason.LoadFailed)
    }

    companion object {
        const val PAUSE_BETWEEN_PAGES_MS = 800L
        const val MAX_CHAPTERS = 500
    }
}
