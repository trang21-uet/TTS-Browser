package com.trangnx.ttsbrowser.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.download.ChapterDownloader
import com.trangnx.ttsbrowser.download.DownloadStartResult
import com.trangnx.ttsbrowser.download.DownloadState
import com.trangnx.ttsbrowser.download.UnseenChapters

/**
 * Where a download begins: a saved story and the chapter to start with. [suggestedCount]: the number of
 * chapters to offer (the new ones); null: the sheet's default.
 */
data class DownloadStart(
    val bookId: Long,
    val bookTitle: String,
    val chapterUrl: String,
    val chapterTitle: String,
    val suggestedCount: Int? = null,
    /** The chapter being read: the download keeps to its edition unless another is chosen. */
    val readingUrl: String = chapterUrl,
)

/**
 * From the first of the [unseen] chapters, offering all of them; without new chapters found, from the chapter
 * being read. Null when the story has no saved position yet.
 */
fun BookWithProgress.downloadStart(unseen: UnseenChapters? = null): DownloadStart? {
    val read = progress ?: return null
    val first = unseen?.first
    return if (first != null) {
        DownloadStart(book.id, book.title, first.link, first.title, unseen.span.coerceAtMost(ChapterDownloader.MAX_CHAPTERS), read.chapterUrl)
    } else {
        DownloadStart(book.id, book.title, read.chapterUrl, read.chapterTitle)
    }
}

/**
 * The "Tải chương đọc offline" sheet for [start] (nothing while null), from the Library's story menu or
 * the reader's menu. Asks the VieNeu server for its voices on open; [onQueued] when the
 * download waits for a running one.
 */
@Composable
fun ChapterDownloadSheetHost(viewModel: LibraryViewModel, start: DownloadStart?, onDismiss: () -> Unit, onQueued: () -> Unit) {
    val speechSettings by viewModel.speechSettings.collectAsStateWithLifecycle()
    val vieneuVoices by viewModel.vieneuVoices.collectAsStateWithLifecycle()
    val downloadCounts by viewModel.downloadCounts.collectAsStateWithLifecycle()
    val download by viewModel.download.collectAsStateWithLifecycle()
    LaunchedEffect(start != null) { if (start != null) viewModel.loadVieneuVoices() }
    if (start == null) return
    val editions by remember(viewModel, start) { viewModel.editionsOf(start) }.collectAsStateWithLifecycle(initialValue = null)
    DownloadChaptersSheet(
        start = start,
        downloaded = downloadCounts[start.bookId] ?: 0,
        settings = speechSettings ?: return,
        vieneuVoices = vieneuVoices,
        editions = editions ?: return,
        queues = download is DownloadState.Running,
        onDismiss = onDismiss,
        onDownload = { count, voice, edition ->
            onDismiss()
            if (viewModel.startDownload(start, count, voice, edition) == DownloadStartResult.Queued) onQueued()
        },
    )
}
