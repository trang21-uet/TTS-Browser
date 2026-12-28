package com.trangnx.ttsbrowser.ui.downloads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.repo.BookDownloads
import com.trangnx.ttsbrowser.data.repo.DownloadedChapter
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.common.EmptyState
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.MinRowHeight
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** Stories with downloaded chapters; a tap shows each chapter and its audio, the bin deletes the story's downloads. */
@Composable
fun DownloadedTab(books: List<BookDownloads>, onDelete: (Long) -> Unit) {
    if (books.isEmpty()) {
        EmptyState(stringResource(R.string.downloads_done_empty), icon = Icons.Outlined.DownloadDone)
        return
    }
    var expanded by rememberSaveable { mutableStateOf<Long?>(null) }
    var toDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    LazyColumn(Modifier.fillMaxSize()) {
        books.forEach { book ->
            item(key = "book-${book.bookId}") {
                BookRow(book, expanded == book.bookId, { expanded = book.bookId.takeIf { it != expanded } }) { toDelete = book.bookId }
                HorizontalDivider(thickness = Hairline, color = MaterialTheme.colorScheme.outlineVariant)
            }
            if (expanded == book.bookId) {
                items(book.chapters, key = { "chapter-${it.chapter.url}" }) { ChapterRow(it) }
            }
        }
    }
    books.firstOrNull { it.bookId == toDelete }?.let { book ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.download_delete)) },
            text = { Text(stringResource(R.string.downloads_delete_message, book.chapters.size, book.bookTitle)) },
            confirmButton = {
                AppButton(
                    stringResource(R.string.download_delete),
                    onClick = { onDelete(book.bookId); toDelete = null },
                    variant = ButtonVariant.Destructive,
                )
            },
            dismissButton = {
                AppButton(stringResource(R.string.action_keep), onClick = { toDelete = null }, variant = ButtonVariant.Text)
            },
        )
    }
}

@Composable
private fun BookRow(book: BookDownloads, expanded: Boolean, onToggle: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = MinRowHeight).clickable(onClick = onToggle)
            .padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(book.bookTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(
                    R.string.downloads_book_summary,
                    book.chapters.size,
                    book.chaptersWithAudio,
                    sizeLabel(context, book.audioBytes),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.download_delete)) }
        Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
    }
}

@Composable
private fun ChapterRow(item: DownloadedChapter) {
    val pending = item.chapter.audioPending
    val audio = item.audio?.takeIf { it.sentences > 0 && !pending }
    Row(
        Modifier.fillMaxWidth().padding(start = Spacing.xxl, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.chapter.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                audio?.let { stringResource(R.string.downloads_chapter_audio, it.sentences, sizeLabel(LocalContext.current, it.bytes)) }
                    ?: stringResource(if (pending) R.string.downloads_chapter_audio_pending else R.string.downloads_chapter_no_audio),
                style = MaterialTheme.typography.bodySmall,
                color = if (pending) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (audio != null) Icon(Icons.Outlined.GraphicEq, null, tint = MaterialTheme.colorScheme.tertiary)
    }
}
