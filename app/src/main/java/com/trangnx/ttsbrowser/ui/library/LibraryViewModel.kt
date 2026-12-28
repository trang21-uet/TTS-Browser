package com.trangnx.ttsbrowser.ui.library

import android.database.SQLException
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trangnx.ttsbrowser.TtsBrowserApp
import com.trangnx.ttsbrowser.data.db.BookEntity
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.data.repo.LibraryRepository
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.data.repo.StoryEditionRepository
import com.trangnx.ttsbrowser.data.repo.StoryEditions
import com.trangnx.ttsbrowser.download.ChapterAudioMaker
import com.trangnx.ttsbrowser.download.ChapterDownloader
import com.trangnx.ttsbrowser.download.DownloadVoice
import com.trangnx.ttsbrowser.tts.vieneu.VieneuVoice
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.download.DownloadStartResult
import com.trangnx.ttsbrowser.download.DownloadState
import com.trangnx.ttsbrowser.download.NewChapterScanner
import com.trangnx.ttsbrowser.download.ScanTarget
import com.trangnx.ttsbrowser.download.UnseenChapters
import com.trangnx.ttsbrowser.data.settings.LibraryLayout
import com.trangnx.ttsbrowser.data.settings.SettingsRepository
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.extraction.ChapterLoader
import com.trangnx.ttsbrowser.playback.LoadedChapter
import com.trangnx.ttsbrowser.playback.PlaybackConnection
import com.trangnx.ttsbrowser.text.resumeIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

/** Why the chapter at [url] of a saved story did not open. */
data class OpenFailure(val reason: ExtractionResult.Reason, val url: String)

/** A saved story's chapter to show in the reader at [startIndex] (unless it is playing already). */
data class ResumeRequest(val chapter: LoadedChapter, val startIndex: Int)

/**
 * Saved stories. Opening one loads its chapter in a headless WebView (the browser tab stays as it is)
 * and asks for the reader at the saved sentence. Activity-scoped: the reader opens above whichever tab is showing.
 */
class LibraryViewModel(
    private val library: LibraryRepository,
    private val loader: ChapterLoader,
    private val playback: PlaybackConnection,
    private val settings: SettingsRepository,
    private val offline: OfflineChapterRepository,
    private val downloader: ChapterDownloader,
    private val scanner: NewChapterScanner,
    private val editions: StoryEditionRepository,
    private val audioMakerFor: suspend (DownloadVoice) -> ChapterAudioMaker?,
    private val listVieneuVoices: suspend () -> List<VieneuVoice>,
) : ViewModel() {

    /** Book id → number of chapters downloaded for offline reading. */
    val downloadCounts: StateFlow<Map<Long, Int>> = offline.counts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val download: StateFlow<DownloadState> = downloader.state

    /** Number of stories waiting for the running download. */
    val queuedDownloads: StateFlow<Int> = downloader.queue.map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    private val downloadResultEvents = Channel<DownloadState.Finished>(Channel.UNLIMITED)

    /** Each ended download, once. */
    val downloadResults: Flow<DownloadState.Finished> = downloadResultEvents.receiveAsFlow()

    /**
     * Story id → chapters found by the latest scan and not read or downloaded since. A story is absent when
     * it was not scanned, its reading moved outside what the scan covered, or it is marked as completed.
     */
    val unseenChapters: StateFlow<Map<Long, UnseenChapters>> =
        combine(library.books, scanner.results, offline.urls) { books, results, downloaded ->
            buildMap {
                for (item in books) {
                    if (item.book.completed) continue
                    val readingUrl = item.progress?.chapterUrl ?: continue
                    results[item.book.id]?.unseen(readingUrl, downloaded)?.let { put(item.book.id, it) }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    /** A scan of the saved stories is running. */
    val scanning: StateFlow<Boolean> = scanner.scanning

    init {
        // Once the library has stories, look for new chapters of each (once per app run; see rescan).
        viewModelScope.launch {
            scanner.scan(library.books.first { it.isNotEmpty() }.scanTargets(), onlyUnscanned = true)
        }
        // A scan that stopped early goes on from the chapters just downloaded.
        viewModelScope.launch {
            downloader.results.collect { finished ->
                downloadResultEvents.trySend(finished)
                val bookId = finished.bookId
                if (scanner.results.value[bookId]?.atLeast == true) {
                    scanner.scan(library.books.first().scanTargets().filter { it.bookId == bookId })
                }
            }
        }
    }

    /** Looks again for new chapters of every saved story not marked as completed. */
    fun rescan() {
        books.value?.let { scanner.scan(it.scanTargets()) }
    }

    private fun List<BookWithProgress>.scanTargets() = mapNotNull { item ->
        item.progress?.let { ScanTarget(item.book.id, it.chapterUrl) }
    }

    /** The voice settings, so the download dialog starts with the voice playback uses. Null until read. */
    val speechSettings: StateFlow<SpeechSettings?> = settings.speechSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _vieneuVoices = MutableStateFlow<List<VieneuVoice>>(emptyList())

    /** VieNeu voices the download can make audio with; empty when the server is not set up or unreachable. */
    val vieneuVoices: StateFlow<List<VieneuVoice>> = _vieneuVoices.asStateFlow()

    /** Asks the VieNeu server for its voices, for the download dialog. */
    fun loadVieneuVoices() {
        viewModelScope.launch {
            _vieneuVoices.value = try {
                listVieneuVoices()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    /**
     * Downloads [count] chapters from [start] in the edition at the path [edition], with audio made by [voice] (null: text only); it waits
     * in the queue while another download runs.
     */
    fun startDownload(start: DownloadStart, count: Int, voice: DownloadVoice?, edition: String?): DownloadStartResult =
        downloader.start(start.bookId, start.bookTitle, start.chapterUrl, count, edition) { voice?.let { audioMakerFor(it) } }

    /** The editions known of the story of [start] and the one it is read in. */
    fun editionsOf(start: DownloadStart): Flow<StoryEditions> = editions.observe(start.readingUrl)

    fun cancelDownload() = downloader.cancel()

    fun deleteDownloads(item: BookWithProgress) {
        // A running or waiting download of this story would store chapters again right after.
        downloader.forget(item.book.id)
        viewModelScope.launch {
            try {
                offline.deleteForBook(item.book.id)
            } catch (_: SQLException) {
                // Storage failure: the chapters stay downloaded.
            }
        }
    }

    /** Null until read. */
    val books: StateFlow<List<BookWithProgress>?> = library.books
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _opening = MutableStateFlow<Long?>(null)

    /** Id of the story being loaded. */
    val opening: StateFlow<Long?> = _opening.asStateFlow()

    private val resumeRequests = Channel<ResumeRequest>(Channel.BUFFERED)
    val resume: Flow<ResumeRequest> = resumeRequests.receiveAsFlow()

    private val failureReasons = Channel<OpenFailure>(Channel.BUFFERED)
    val failures: Flow<OpenFailure> = failureReasons.receiveAsFlow()

    private val coverFailures = Channel<Unit>(Channel.BUFFERED)
    val coverFailed: Flow<Unit> = coverFailures.receiveAsFlow()

    /** Null until read, so the screen does not flash the default layout. */
    val layout: StateFlow<LibraryLayout?> = settings.libraryLayout
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun open(item: BookWithProgress) {
        val progress = item.progress ?: return
        if (_opening.value != null) return
        // Listening to this chapter right now: show it as it is.
        playback.loaded.value?.takeIf { it.chapter.url == progress.chapterUrl }?.let {
            resumeRequests.trySend(ResumeRequest(it, startIndex = 0))
            return
        }
        _opening.value = item.book.id
        viewModelScope.launch {
            try {
                when (val result = loader.load(progress.chapterUrl)) {
                    is ExtractionResult.Success -> resumeRequests.trySend(
                        ResumeRequest(
                            LoadedChapter(result.chapter, result.sentences),
                            result.sentences.resumeIndex(progress.sentenceIndex, progress.charOffset),
                        ),
                    )
                    is ExtractionResult.Failure -> failureReasons.trySend(OpenFailure(result.reason, result.checkUrl ?: progress.chapterUrl))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failureReasons.trySend(OpenFailure(ExtractionResult.Reason.LoadFailed, progress.chapterUrl))
            } finally {
                _opening.value = null
            }
        }
    }

    /** The cover file of [book], if it has one. */
    fun coverOf(book: BookEntity): File? = library.coverFile(book)

    /** Uses the image the user picked as [item]'s cover; [coverFailed] fires if it is not a readable image. */
    fun setCover(item: BookWithProgress, uri: Uri) {
        viewModelScope.launch {
            try {
                if (!library.setCoverFromUri(item.book.id, uri)) coverFailures.trySend(Unit)
            } catch (_: SQLException) {
                coverFailures.trySend(Unit)
            }
        }
    }

    fun clearCover(item: BookWithProgress) {
        viewModelScope.launch {
            try {
                library.clearCover(item.book.id)
            } catch (_: SQLException) {
                // Storage failure: the cover stays.
            }
        }
    }

    /** Marks [item] as completed (no more checks for new chapters), or takes the mark off and checks it again. */
    fun setCompleted(item: BookWithProgress, completed: Boolean) {
        viewModelScope.launch {
            try {
                library.setCompleted(item.book.id, completed)
            } catch (_: SQLException) {
                // Storage failure: the mark stays as it was.
                return@launch
            }
            if (!completed) scanner.scanAfterCurrent(listOf(item).scanTargets())
        }
    }

    fun setLayout(layout: LibraryLayout) {
        viewModelScope.launch {
            try {
                settings.setLibraryLayout(layout)
            } catch (_: IOException) {
                // Storage failure: the old layout stays.
            }
        }
    }

    /** Size of the audio that deleting [item] removes, for the delete dialog. */
    suspend fun audioBytesOf(item: BookWithProgress): Long = offline.audioBytes(item.book.id)

    fun delete(item: BookWithProgress) {
        downloader.forget(item.book.id)
        viewModelScope.launch {
            try {
                // Removes the made audio too, which the database cascade does not reach.
                offline.deleteForBook(item.book.id)
                library.delete(item.book.id)
            } catch (_: SQLException) {
                // Storage failure: the story stays in the list.
            }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TtsBrowserApp).container
                LibraryViewModel(
                    container.libraryRepository,
                    container.chapterLoader,
                    container.playbackConnection,
                    container.settingsRepository,
                    container.offlineChapterRepository,
                    container.chapterDownloader,
                    container.newChapterScanner,
                    container.storyEditionRepository,
                    container::chapterAudioMaker,
                    container::vieneuVoices,
                )
            }
        }
    }
}
