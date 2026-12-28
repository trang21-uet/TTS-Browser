package com.trangnx.ttsbrowser.ui.downloads

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trangnx.ttsbrowser.TtsBrowserApp
import com.trangnx.ttsbrowser.data.repo.BookDownloads
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.download.ChapterDownloader
import com.trangnx.ttsbrowser.download.DownloadRun
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The downloads screen: the latest download chapter by chapter, and what is stored per story. */
class DownloadsViewModel(
    private val downloader: ChapterDownloader,
    private val offline: OfflineChapterRepository,
) : ViewModel() {
    val run: StateFlow<DownloadRun?> = downloader.run
    val queue: StateFlow<List<DownloadRun>> = downloader.queue
    val failed: StateFlow<List<DownloadRun>> = downloader.failed

    /** Null until read. Audio files are read again whenever a chapter of the download is done. */
    val downloaded: StateFlow<List<BookDownloads>?> = offline
        .downloads(downloader.run.map { run -> run?.let { Triple(it.bookId, it.chapters.size, it.result) } }.distinctUntilChanged())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun cancel() = downloader.cancel()

    /** Continues [run] from its failed chapter, now or after the running download. */
    fun retry(run: DownloadRun) {
        downloader.retry(run)
    }

    fun removeFromQueue(run: DownloadRun) = downloader.removeFromQueue(run)

    fun clearQueue() = downloader.clearQueue()

    fun deleteBook(bookId: Long) {
        downloader.forget(bookId)
        viewModelScope.launch {
            try {
                offline.deleteForBook(bookId)
            } catch (_: SQLException) {
                // Storage failure: the chapters stay downloaded.
            }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TtsBrowserApp).container
                DownloadsViewModel(container.chapterDownloader, container.offlineChapterRepository)
            }
        }
    }
}
