package com.trangnx.ttsbrowser.download

import android.database.SQLException
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ChapterLoader
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.extraction.StoryAddress
import com.trangnx.ttsbrowser.extraction.loadInEdition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Downloads chapters of a saved story ahead: from a chapter, follows the `nextUrl` links one page at a
 * time and stores each chapter for offline reading. Chapters already downloaded are not loaded again,
 * but their links are followed. When the download has a voice, each chapter's audio is made
 * right after its text, and a chapter counts as downloaded once both are stored.
 * One download at a time: more stories wait in [queue] and start one after another, also after one that
 * failed or was stopped. Downloads and queue last as long as the app process does.
 */
class ChapterDownloader(
    private val scope: CoroutineScope,
    private val online: ChapterLoader,
    private val store: OfflineChapterRepository,
    private val pauseMs: Long = PAUSE_BETWEEN_PAGES_MS,
    /** Makes audio with a voice; null when the voice cannot be used now (no server address). */
    private val audioMakerFor: suspend (DownloadVoice) -> ChapterAudioMaker? = { null },
) {
    private val _state = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val state: StateFlow<DownloadState> = _state.asStateFlow()

    private val _run = MutableStateFlow<DownloadRun?>(null)

    /** The latest download chapter by chapter, for the downloads screen; null before the first one. */
    val run: StateFlow<DownloadRun?> = _run.asStateFlow()

    private var job: Job? = null

    private val _queue = MutableStateFlow<List<DownloadRun>>(emptyList())

    /** Downloads waiting for the running one, next first; at most one per story, and one reload. */
    val queue: StateFlow<List<DownloadRun>> = _queue.asStateFlow()

    private val _failed = MutableStateFlow<List<DownloadRun>>(emptyList())

    /** Downloads that failed before the latest one; they can be retried. */
    val failed: StateFlow<List<DownloadRun>> = _failed.asStateFlow()

    private val _results = Channel<DownloadState.Finished>(Channel.UNLIMITED)

    /** Every ended download once, also when the next one starts right away. For a single collector. */
    val results: Flow<DownloadState.Finished> = _results.receiveAsFlow()

    /**
     * Downloads [count] chapters starting with [fromUrl], with audio made by [voice] (null: text
     * only), in the edition at the path [edition] where the site has it (null: as linked). While another
     * download runs it waits in [queue], replacing a waiting one of the same story.
     */
    fun start(
        bookId: Long,
        bookTitle: String,
        fromUrl: String,
        count: Int,
        edition: String? = null,
        voice: DownloadVoice? = null,
    ): DownloadStartResult {
        if (count < 1) return DownloadStartResult.Rejected
        return enqueue(DownloadRun(bookId, bookTitle, count, voice, fromUrl = fromUrl, edition = edition))
    }

    /**
     * Reads the pages of the downloaded chapters [urls] again and stores what the rules in force take from them,
     * waiting its turn like [start]. A chapter whose page is gone keeps its copy. [voice] makes
     * the audio of new sentences, for the chapters that had audio; the other sentences keep theirs.
     */
    fun reload(bookId: Long, bookTitle: String, urls: List<String>, voice: DownloadVoice? = null): DownloadStartResult {
        if (urls.isEmpty()) return DownloadStartResult.Rejected
        return enqueue(DownloadRun(bookId, bookTitle, urls.size, voice, reload = urls))
    }

    /**
     * Continues [run] (the latest download, or one of [failed]) from its failed chapter, keeping the chapters
     * already done as they are and making the audio of the others with [voice]; waits its turn like [start].
     */
    fun retry(run: DownloadRun? = _run.value, voice: DownloadVoice? = run?.voice): DownloadStartResult {
        val stopped = run?.chapters?.lastOrNull()?.takeIf { !run.running && it.step == ChapterStep.Failed }
            ?: return DownloadStartResult.Rejected
        return enqueue(run.copy(chapters = run.chapters.dropLast(1), result = null, fromUrl = stopped.url, voice = voice))
    }

    private fun enqueue(run: DownloadRun): DownloadStartResult {
        _failed.value = _failed.value.filterNot(run::isSameTask)
        if (_state.value !is DownloadState.Running) {
            launchRun(run)
            return DownloadStartResult.Started
        }
        val waiting = _queue.value
        val same = waiting.indexOfFirst(run::isSameTask)
        _queue.value = if (same < 0) waiting + run else waiting.toMutableList().also { it[same] = run }
        return DownloadStartResult.Queued
    }

    /** Runs [run] onwards from its `fromUrl`: the chapters it lists are done and their links are not followed again. */
    private fun launchRun(run: DownloadRun) {
        val previous = _run.value?.takeIf { it.failed }
        _failed.value = (_failed.value + listOfNotNull(previous)).filterNot(run::isSameTask)
        val done = run.chapters.size
        _state.value = DownloadState.Running(run.bookId, run.bookTitle, done, run.total)
        _run.value = run
        // Lazy, so that [job] is set before the download can end and start the next one.
        val launched = scope.launch(start = CoroutineStart.LAZY) {
            val maker = try {
                run.voice?.let { audioMakerFor(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val result = if (run.reload != null) {
                reloadPages(run, run.reload, maker)
            } else {
                download(run, maker)
            }
            // A cancelled download has been finished already; the next one may be running by now.
            ensureActive()
            finish(result)
        }
        job = launched
        launched.start()
    }

    /** Stops the running download; the next one in [queue] starts. */
    fun cancel() {
        val running = _state.value as? DownloadState.Running ?: return
        job?.cancel()
        finish(with(running) { DownloadState.Finished(bookId, bookTitle, done, reachedEnd = false, cancelled = true) })
    }

    /** Takes [run] out of [queue]. */
    fun removeFromQueue(run: DownloadRun) {
        _queue.value = _queue.value.filterNot(run::isSameTask)
    }

    fun clearQueue() {
        _queue.value = emptyList()
    }

    /** Drops every download of [bookId], running, waiting or ended: its chapters are being deleted. */
    fun forget(bookId: Long) {
        _queue.value = _queue.value.without(bookId)
        _failed.value = _failed.value.without(bookId)
        if ((_state.value as? DownloadState.Running)?.bookId == bookId) cancel()
        if (_run.value?.bookId == bookId) _run.value = null
    }

    /** Ends the running download with [result] and starts the next one waiting. */
    private fun finish(result: DownloadState.Finished) {
        _state.value = result
        _run.value = _run.value?.let { run ->
            val unfinished = run.chapters.lastOrNull()?.takeIf { it.step != ChapterStep.Done }
            (if (unfinished != null) run.updateLast { it.copy(step = ChapterStep.Failed) } else run).copy(result = result)
        }
        _results.trySend(result)
        val next = _queue.value.firstOrNull() ?: return
        _queue.value = _queue.value.drop(1)
        launchRun(next)
    }

    private fun List<DownloadRun>.without(bookId: Long) = filter { it.bookId != bookId }

    private fun updateRun(change: (DownloadRun) -> DownloadRun) {
        _run.value = _run.value?.let(change)
    }

    /** [audio] null although [run] has a voice: the voice cannot be used, which fails the first chapter. */
    private suspend fun download(run: DownloadRun, audio: ChapterAudioMaker?): DownloadState.Finished {
        val bookId = run.bookId
        val title = run.bookTitle
        val count = run.total
        val edition = run.edition
        val withAudio = run.voice != null
        val visited = run.chapters.mapTo(HashSet()) { it.url } // a site linking back to an earlier chapter must not loop
        var url: String? = run.fromUrl
        var done = run.chapters.size
        _state.value = DownloadState.Running(bookId, title, done, total = count, withAudio = withAudio)
        while (url != null && done < count && visited.add(url)) {
            val pageUrl: String = url
            updateRun { it.copy(chapters = it.chapters + ChapterProgress(pageUrl)) }
            // A stored chapter without a next link may have been the newest one then: check the page again.
            val wantedUrl = edition?.let { StoryAddress.inEdition(pageUrl, it) } ?: pageUrl
            var stored = findStored(wantedUrl)?.takeIf { it.nextUrl != null && it.isIn(edition) }
            val chapter = stored ?: when (val result = loadOnline(pageUrl, edition) { stored = it }) {
                is ExtractionResult.Success -> result.chapter
                is ExtractionResult.Failure -> {
                    updateRun { run -> run.updateLast { it.copy(checkUrl = result.checkUrl) } }
                    return DownloadState.Finished(bookId, title, done, reachedEnd = false, failure = result.reason)
                }
            }
            if (stored == null || !chapter.isIn(edition)) {
                try {
                    // Found by the edition asked for too, also when another one stands in for it.
                    store.save(bookId, wantedUrl, chapter, withAudio)
                } catch (_: SQLException) {
                    return DownloadState.Finished(bookId, title, done, reachedEnd = false, failure = ExtractionResult.Reason.LoadFailed)
                }
            }
            val step = if (withAudio) ChapterStep.MakingAudio else ChapterStep.Done
            updateRun { run -> run.updateLast { it.copy(title = chapter.title, step = step, stored = stored != null) } }
            if (withAudio && !makeAudio(audio, bookId, chapter)) {
                return DownloadState.Finished(bookId, title, done, reachedEnd = false, audioFailed = true)
            }
            if (!markComplete(chapter.url)) {
                return DownloadState.Finished(bookId, title, done, reachedEnd = false, failure = ExtractionResult.Reason.LoadFailed)
            }
            done++
            updateRun { run -> run.updateLast { it.copy(step = ChapterStep.Done) } }
            _state.value = DownloadState.Running(bookId, title, done, count, withAudio = withAudio)
            url = chapter.nextUrl
            // Be gentle with the site: one page at a time, with a short pause.
            if (stored == null && url != null && done < count) delay(pauseMs)
        }
        return DownloadState.Finished(bookId, title, done, reachedEnd = done < count)
    }

    private suspend fun reloadPages(run: DownloadRun, urls: List<String>, audio: ChapterAudioMaker?): DownloadState.Finished {
        var done = run.chapters.size
        fun ended(failure: ExtractionResult.Reason? = null, audioFailed: Boolean = false) =
            DownloadState.Finished(run.bookId, run.bookTitle, done, reachedEnd = false, failure = failure, audioFailed = audioFailed)
        val withAudio = if (run.voice == null) emptySet() else store.chaptersWithAudio(run.bookId)
        _state.value = DownloadState.Running(run.bookId, run.bookTitle, done, urls.size, withAudio = withAudio.isNotEmpty())
        updateRun { it.copy(voice = run.voice.takeIf { withAudio.isNotEmpty() }) }
        for (url in urls.drop(done)) {
            updateRun { it.copy(chapters = it.chapters + ChapterProgress(url)) }
            val result = loadOnline(url, edition = null) {}
            // Only the same chapter replaces the copy: a page that is gone or shows another one leaves it as it is.
            val fresh = (result as? ExtractionResult.Success)?.chapter?.takeIf { it.url == url }
            if (result is ExtractionResult.Failure && result.reason != ExtractionResult.Reason.NoContent && result.reason != ExtractionResult.Reason.TooShort) {
                updateRun { run -> run.updateLast { it.copy(checkUrl = result.checkUrl) } }
                return ended(failure = result.reason)
            }
            val saved = try {
                fresh?.let { store.replaceText(it, withAudio = url in withAudio) }
            } catch (_: SQLException) {
                return ended(failure = ExtractionResult.Reason.LoadFailed)
            }
            val makesAudio = saved != null && url in withAudio
            val step = if (makesAudio) ChapterStep.MakingAudio else ChapterStep.Done
            updateRun { run -> run.updateLast { it.copy(title = saved?.title ?: it.title, step = step, stored = saved == null) } }
            if (makesAudio) {
                if (!makeAudio(audio, run.bookId, saved)) return ended(audioFailed = true)
                if (!markComplete(url)) return ended(failure = ExtractionResult.Reason.LoadFailed)
            }
            done++
            updateRun { run -> run.updateLast { it.copy(step = ChapterStep.Done) } }
            _state.value = DownloadState.Running(run.bookId, run.bookTitle, done, urls.size, withAudio = withAudio.isNotEmpty())
            if (done < urls.size) delay(pauseMs)
        }
        return ended()
    }

    private suspend fun makeAudio(audio: ChapterAudioMaker?, bookId: Long, chapter: Chapter): Boolean = try {
        audio?.make(bookId, chapter) { made, sentences ->
            updateRun { run -> run.updateLast { it.copy(audioDone = made, audioTotal = sentences) } }
        }
        audio != null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    private suspend fun markComplete(url: String): Boolean = try {
        store.markComplete(url)
        true
    } catch (_: SQLException) {
        false
    }

    private suspend fun findStored(url: String): Chapter? = try {
        store.find(url)
    } catch (_: SQLException) {
        null
    }

    /** Another edition of the chapter, stored for one the site did not have, is not what was asked for. */
    private fun Chapter.isIn(edition: String?): Boolean {
        val path = edition ?: return true
        val own = StoryAddress.of(url) ?: return true
        return own.storyPath == path || StoryAddress.inEdition(url, path) == null
    }

    /** [onStored] gets the stored chapter used because the site does not have [url] in [edition]. */
    private suspend fun loadOnline(url: String, edition: String?, onStored: (Chapter) -> Unit): ExtractionResult = try {
        val loader = ChapterLoader { page ->
            val copy = if (page == url && edition != null) findStored(page)?.takeIf { it.nextUrl != null } else null
            if (copy == null) online.load(page) else ExtractionResult.Success(copy, emptyList(), selectorMissed = false).also { onStored(copy) }
        }
        loader.loadInEdition(url, edition, hasCopy = { false }).result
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
