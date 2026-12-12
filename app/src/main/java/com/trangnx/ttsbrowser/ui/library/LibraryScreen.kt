package com.trangnx.ttsbrowser.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.data.settings.LibraryLayout
import com.trangnx.ttsbrowser.download.DownloadState
import com.trangnx.ttsbrowser.ui.browser.message
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.common.EmptyState
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import com.trangnx.ttsbrowser.ui.theme.Spacing

private const val GRID_COLUMNS = 3

/**
 * Saved stories, most recently read first, as a three-column grid of covers or as a list; a tap continues
 * reading (the reader opens via [LibraryViewModel.resume]).
 */
@Composable
fun LibraryScreen(viewModel: LibraryViewModel, onOpenDownloads: () -> Unit) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val layout by viewModel.layout.collectAsStateWithLifecycle()
    val opening by viewModel.opening.collectAsStateWithLifecycle()
    val downloadCounts by viewModel.downloadCounts.collectAsStateWithLifecycle()
    val download by viewModel.download.collectAsStateWithLifecycle()
    var downloadFor by remember { mutableStateOf<BookWithProgress?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var toDelete by remember { mutableStateOf<BookWithProgress?>(null) }
    var coverFor by remember { mutableStateOf<BookWithProgress?>(null) }
    var totalFor by remember { mutableStateOf<BookWithProgress?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val item = coverFor
        coverFor = null
        if (item != null && uri != null) viewModel.setCover(item, uri)
    }

    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.failures.collect { snackbar.showSnackbar(resources.getString(it.message)) }
    }
    LaunchedEffect(viewModel) {
        viewModel.coverFailed.collect { snackbar.showSnackbar(resources.getString(R.string.library_cover_failed)) }
    }

    LaunchedEffect(viewModel) {
        viewModel.download.filterIsInstance<DownloadState.Finished>().collect { finished ->
            viewModel.clearFinishedDownload()
            snackbar.showSnackbar(downloadResultText(resources, finished))
        }
    }

    val list = books ?: return
    val currentLayout = layout ?: return
    Box(Modifier.fillMaxSize()) {
        if (list.isEmpty()) {
            EmptyState(stringResource(R.string.library_empty), icon = Icons.AutoMirrored.Outlined.LibraryBooks)
        } else {
            Column(Modifier.fillMaxSize()) {
                (download as? DownloadState.Running)?.let { DownloadProgressBar(it, viewModel::cancelDownload, onOpenDownloads) }
                LayoutToggle(currentLayout, viewModel::setLayout, onOpenDownloads)
                val content = BookListContent(
                    list = list,
                    opening = opening,
                    coverOf = { viewModel.coverOf(it.book) },
                    downloadedOf = { downloadCounts[it.book.id] ?: 0 },
                    actionsOf = { item ->
                        BookActions(
                            onChangeCover = {
                                coverFor = item
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onClearCover = { viewModel.clearCover(item) },
                            onDelete = { toDelete = item },
                            onDownload = { downloadFor = item },
                            onSetTotal = { totalFor = item },
                            onDeleteDownloads = { viewModel.deleteDownloads(item) }
                                .takeIf { (downloadCounts[item.book.id] ?: 0) > 0 },
                        )
                    },
                    onOpen = viewModel::open,
                )
                if (currentLayout == LibraryLayout.Grid) GridContent(content) else ListContent(content)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    val speechSettings by viewModel.speechSettings.collectAsStateWithLifecycle()
    val vieneuVoices by viewModel.vieneuVoices.collectAsStateWithLifecycle()
    LaunchedEffect(downloadFor != null) { if (downloadFor != null) viewModel.loadVieneuVoices() }
    downloadFor?.let { item ->
        DownloadChaptersDialog(
            item = item,
            downloaded = downloadCounts[item.book.id] ?: 0,
            settings = speechSettings ?: return@let,
            vieneuVoices = vieneuVoices,
            onDismiss = { downloadFor = null },
            onDownload = { count, voice ->
                downloadFor = null
                if (!viewModel.startDownload(item, count, voice)) {
                    scope.launch { snackbar.showSnackbar(resources.getString(R.string.download_busy)) }
                }
            },
        )
    }

    totalFor?.let { item ->
        TotalChaptersDialog(
            item = item,
            onSave = { total ->
                viewModel.setTotalChapters(item, total)
                totalFor = null
            },
            onDismiss = { totalFor = null },
        )
    }

    toDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.library_delete_title)) },
            text = { Text(item.book.title + "\n\n" + stringResource(R.string.library_delete_message)) },
            confirmButton = {
                AppButton(
                    stringResource(R.string.library_delete_confirm),
                    onClick = {
                        viewModel.delete(item)
                        toDelete = null
                    },
                    variant = ButtonVariant.Destructive,
                )
            },
            dismissButton = {
                AppButton(stringResource(R.string.action_keep), onClick = { toDelete = null }, variant = ButtonVariant.Text)
            },
        )
    }
}

private class BookListContent(
    val list: List<BookWithProgress>,
    val opening: Long?,
    val coverOf: (BookWithProgress) -> java.io.File?,
    val downloadedOf: (BookWithProgress) -> Int,
    val actionsOf: (BookWithProgress) -> BookActions,
    val onOpen: (BookWithProgress) -> Unit,
)

@Composable
private fun LayoutToggle(layout: LibraryLayout, onChange: (LibraryLayout) -> Unit, onOpenDownloads: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.library_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = onOpenDownloads) { Icon(Icons.Outlined.Download, stringResource(R.string.downloads_open)) }
        val toGrid = layout == LibraryLayout.List
        IconButton(onClick = { onChange(if (toGrid) LibraryLayout.Grid else LibraryLayout.List) }) {
            if (toGrid) Icon(Icons.Outlined.GridView, stringResource(R.string.library_layout_grid))
            else Icon(Icons.AutoMirrored.Outlined.ViewList, stringResource(R.string.library_layout_list))
        }
    }
}

@Composable
private fun GridContent(content: BookListContent) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(GRID_COLUMNS),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        items(content.list, key = { it.book.id }) { item ->
            BookCard(item, content.coverOf(item), content.downloadedOf(item), content.opening == item.book.id, content.actionsOf(item)) { content.onOpen(item) }
        }
    }
}

@Composable
private fun ListContent(content: BookListContent) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(content.list, key = { it.book.id }) { item ->
            BookRow(item, content.coverOf(item), content.downloadedOf(item), content.opening == item.book.id, content.actionsOf(item)) { content.onOpen(item) }
            HorizontalDivider()
        }
    }
}

