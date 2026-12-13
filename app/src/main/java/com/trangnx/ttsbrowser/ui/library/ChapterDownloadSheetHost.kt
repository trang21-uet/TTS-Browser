package com.trangnx.ttsbrowser.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.data.db.BookWithProgress

/** Where a download begins: a saved story and the chapter to start with. */
data class DownloadStart(val bookId: Long, val bookTitle: String, val chapterUrl: String, val chapterTitle: String)

/** From the chapter being read; null when the story has no saved position yet. */
fun BookWithProgress.downloadStart(): DownloadStart? =
    progress?.let { DownloadStart(book.id, book.title, it.chapterUrl, it.chapterTitle) }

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
