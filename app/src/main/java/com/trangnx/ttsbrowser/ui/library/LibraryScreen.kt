package com.trangnx.ttsbrowser.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.download.DownloadState
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.ui.browser.message
import com.trangnx.ttsbrowser.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * Saved stories: the title row, the running download, "Nghe tiếp" for the story read last, then every
 * story (most recently read first) as a grid of covers or a list. A tap continues reading (the reader
 * opens via [LibraryViewModel.resume]; [onOpenPage] shows a page that asks for a human check). Without stories, the steps to save one and [onOpenBrowser].
 */
@Composable
fun LibraryScreen(viewModel: LibraryViewModel, onOpenDownloads: () -> Unit, onOpenBrowser: () -> Unit, onOpenPage: (String) -> Unit) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val layout by viewModel.layout.collectAsStateWithLifecycle()
    val opening by viewModel.opening.collectAsStateWithLifecycle()
    val downloadCounts by viewModel.downloadCounts.collectAsStateWithLifecycle()
    val download by viewModel.download.collectAsStateWithLifecycle()
    val queuedDownloads by viewModel.queuedDownloads.collectAsStateWithLifecycle()
    val unseenChapters by viewModel.unseenChapters.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    var downloadFor by remember { mutableStateOf<DownloadStart?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var toDelete by remember { mutableStateOf<BookWithProgress?>(null) }
    var coverFor by remember { mutableStateOf<BookWithProgress?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val item = coverFor
        coverFor = null
        if (item != null && uri != null) viewModel.setCover(item, uri)
    }

    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.failures.collect { failure ->
            val open = resources.getString(R.string.verification_open).takeIf { failure.reason == ExtractionResult.Reason.NeedsVerification }
            val shown = snackbar.showSnackbar(resources.getString(failure.reason.message), actionLabel = open, duration = SnackbarDuration.Long)
            if (shown == SnackbarResult.ActionPerformed) onOpenPage(failure.url)
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.coverFailed.collect { snackbar.showSnackbar(resources.getString(R.string.library_cover_failed)) }
    }
    LaunchedEffect(viewModel) {
        viewModel.downloadResults.collect { snackbar.showSnackbar(downloadResultText(resources, it)) }
    }

    val list = books ?: return
    val currentLayout = layout ?: return
    val downloadedOf = { item: BookWithProgress -> downloadCounts[item.book.id] ?: 0 }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            LibraryHeader(
                currentLayout.takeIf { list.isNotEmpty() },
                scanning,
                viewModel::rescan.takeIf { list.isNotEmpty() },
                viewModel::setLayout,
                onOpenDownloads,
            )
            (download as? DownloadState.Running)?.let {
                DownloadProgressCard(it, queuedDownloads, viewModel::cancelDownload, onOpenDownloads, Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm))
            }
            if (list.isEmpty()) {
                LibraryEmptyState(onOpenBrowser, Modifier.weight(1f))
            } else {
                val continueInfo = remember(list) { continueListeningOf(list) }
                val content = BookListContent(
                    list = list,
                    opening = opening,
                    coverOf = { viewModel.coverOf(it.book) },
                    downloadedOf = downloadedOf,
                    actionsOf = { item ->
                        BookActions(
                            onChangeCover = {
                                coverFor = item
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onClearCover = { viewModel.clearCover(item) },
                            onToggleCompleted = { viewModel.setCompleted(item, !item.book.completed) },
                            onDelete = { toDelete = item },
                            onDownload = { downloadFor = item.downloadStart(unseenChapters[item.book.id]) },
                            onDeleteDownloads = { viewModel.deleteDownloads(item) }.takeIf { downloadedOf(item) > 0 },
                            unseen = unseenChapters[item.book.id],
                        )
                    },
                    onOpen = viewModel::open,
                )
                LibraryBookList(
                    currentLayout,
                    content,
                    continueCard = continueInfo?.let { info ->
                        {
                            ContinueListeningCard(
                                info,
                                cover = viewModel.coverOf(info.item.book),
                                loading = opening == info.item.book.id,
                                onContinue = { viewModel.open(info.item) },
                            )
                        }
                    },
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    ChapterDownloadSheetHost(viewModel, downloadFor, onDismiss = { downloadFor = null }) {
        scope.launch { snackbar.showSnackbar(resources.getString(R.string.download_queued)) }
    }

    toDelete?.let { item ->
        val downloaded = downloadedOf(item)
        val audioBytes by produceState<Long?>(null, item.book.id) {
            value = if (downloaded > 0) viewModel.audioBytesOf(item) else 0L
        }
        DeleteBookDialog(
            item = item,
            downloaded = downloaded,
            audioBytes = audioBytes,
            onDelete = {
                viewModel.delete(item)
                toDelete = null
            },
            onDismiss = { toDelete = null },
        )
    }
}
