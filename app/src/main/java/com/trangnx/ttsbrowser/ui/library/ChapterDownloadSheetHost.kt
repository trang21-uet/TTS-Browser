package com.trangnx.ttsbrowser.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.download.ChapterDownloader
import com.trangnx.ttsbrowser.download.NewChapters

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
)

/**
 * From the first of the [new] chapters, offering all of them; without new chapters found, from the chapter
 * being read. Null when the story has no saved position yet.
 */
fun BookWithProgress.downloadStart(new: NewChapters? = null): DownloadStart? {
    val read = progress ?: return null
    val firstUrl = new?.firstUrl
    val firstTitle = new?.firstTitle
    return if (new != null && firstUrl != null && firstTitle != null) {
        DownloadStart(book.id, book.title, firstUrl, firstTitle, new.count.coerceAtMost(ChapterDownloader.MAX_CHAPTERS))
    } else {
        DownloadStart(book.id, book.title, read.chapterUrl, read.chapterTitle)
    }
}

/**
 * The "Tải chương đọc offline" sheet for [start] (nothing while null), from the Library's story menu or
 * the reader's menu. Asks the VieNeu server for its voices on open; [onBusy] when another download runs.
 */
@Composable
fun ChapterDownloadSheetHost(viewModel: LibraryViewModel, start: DownloadStart?, onDismiss: () -> Unit, onBusy: () -> Unit) {
    val speechSettings by viewModel.speechSettings.collectAsStateWithLifecycle()
    val vieneuVoices by viewModel.vieneuVoices.collectAsStateWithLifecycle()
    val downloadCounts by viewModel.downloadCounts.collectAsStateWithLifecycle()
    LaunchedEffect(start != null) { if (start != null) viewModel.loadVieneuVoices() }
    if (start == null) return
    DownloadChaptersSheet(
        start = start,
        downloaded = downloadCounts[start.bookId] ?: 0,
        settings = speechSettings ?: return,
        vieneuVoices = vieneuVoices,
        onDismiss = onDismiss,
        onDownload = { count, voice ->
            onDismiss()
            if (!viewModel.startDownload(start, count, voice)) onBusy()
        },
    )
}
