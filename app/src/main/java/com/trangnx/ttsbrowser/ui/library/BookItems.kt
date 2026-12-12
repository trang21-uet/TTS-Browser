package com.trangnx.ttsbrowser.ui.library

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerSize
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerStroke
import com.trangnx.ttsbrowser.ui.theme.ListCoverWidth
import com.trangnx.ttsbrowser.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** What a story card or row offers besides opening the story. */
class BookActions(
    val onChangeCover: () -> Unit,
    val onClearCover: () -> Unit,
    val onDelete: () -> Unit,
    val onDownload: () -> Unit,
    val onSetTotal: () -> Unit,
    /** Null: the story has no downloaded chapters. */
    val onDeleteDownloads: (() -> Unit)?,
)

/** One story as a row: small cover, title, chapter being read. A long press opens its menu. */
@Composable
fun BookRow(item: BookWithProgress, cover: File?, downloaded: Int, loading: Boolean, actions: BookActions, onClick: () -> Unit) {
    val menuOpen = remember { mutableStateOf(false) }
    ListItem(
        leadingContent = { CoverImage(cover, Modifier.width(ListCoverWidth).aspectRatio(COVER_RATIO).clip(MaterialTheme.shapes.extraSmall)) },
        headlineContent = { Text(item.book.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(readingText(item, downloaded), maxLines = readingLines(downloaded), overflow = TextOverflow.Ellipsis) },
        trailingContent = { LoadingOrMenu(item, loading, actions, menuOpen) },
        modifier = Modifier.bookClickable(loading, menuOpen, onClick),
    )
}

/** Tap opens the story, long press opens its menu ([menuOpen]); neither while it is opening. */
@Composable
internal fun Modifier.bookClickable(loading: Boolean, menuOpen: MutableState<Boolean>, onClick: () -> Unit): Modifier =
    combinedClickable(
        enabled = !loading,
        onLongClickLabel = stringResource(R.string.library_more),
        onLongClick = { menuOpen.value = true },
        onClick = onClick,
    )

@Composable
private fun readingText(item: BookWithProgress, downloaded: Int): String {
    val reading = item.progress?.let { stringResource(R.string.library_reading, it.chapterTitle) } ?: item.book.host
    return if (downloaded > 0) reading + "\n" + stringResource(R.string.library_downloaded, downloaded) else reading
}

/** Room for a two-line chapter title plus the downloaded line. */
private fun readingLines(downloaded: Int) = if (downloaded > 0) 3 else 2

/**
 * The story's menu button, or a spinner while it opens. [onCover]: drawn over the cover image, so it sits
 * on a paper disc; a dark icon straight on a dark cover could not be seen.
 */
@Composable
internal fun LoadingOrMenu(item: BookWithProgress, loading: Boolean, actions: BookActions, menuOpen: MutableState<Boolean>, onCover: Boolean = false) {
    if (loading) {
        PaperDisc(onCover, Modifier.padding(Spacing.xs)) {
            CircularProgressIndicator(Modifier.padding(Spacing.xs).size(InlineSpinnerSize), strokeWidth = InlineSpinnerStroke)
        }
    } else {
        BookMenu(hasCover = item.book.coverFile != null, canDownload = item.progress != null, onCover, menuOpen, actions)
    }
}

/** [content] on a round, slightly see-through paper backdrop when [enabled], as is otherwise. */
@Composable
private fun PaperDisc(enabled: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (!enabled) return content()
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = COVER_BADGE_ALPHA), modifier = modifier) {
        content()
    }
}

@Composable
private fun BookMenu(hasCover: Boolean, canDownload: Boolean, onCover: Boolean, menuOpen: MutableState<Boolean>, actions: BookActions) {
    var open by menuOpen
    Box {
        IconButton(onClick = { open = true }) {
            PaperDisc(onCover) {
                Icon(Icons.Outlined.MoreVert, stringResource(R.string.library_more), Modifier.padding(Spacing.xs))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (canDownload) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.download_menu)) },
                    leadingIcon = { Icon(Icons.Outlined.Download, null) },
                    onClick = { open = false; actions.onDownload() },
                )
            }
            actions.onDeleteDownloads?.let { onDeleteDownloads ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.download_delete)) },
                    leadingIcon = { Icon(Icons.Outlined.DeleteSweep, null) },
                    onClick = { open = false; onDeleteDownloads() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_total_set)) },
                leadingIcon = { Icon(Icons.Outlined.FormatListNumbered, null) },
                onClick = { open = false; actions.onSetTotal() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_cover_change)) },
                leadingIcon = { Icon(Icons.Outlined.Image, null) },
                onClick = { open = false; actions.onChangeCover() },
            )
            if (hasCover) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_cover_clear)) },
                    leadingIcon = { Icon(Icons.Outlined.HideImage, null) },
                    onClick = { open = false; actions.onClearCover() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete)) },
                leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                onClick = { open = false; actions.onDelete() },
            )
        }
    }
}

/** The cover image file, decoded off the main thread; a placeholder while loading or without a cover. */
@Composable
internal fun CoverImage(file: File?, modifier: Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, file) {
        value = file?.let { f ->
            withContext(Dispatchers.IO) { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }
        }
    }
    val image = bitmap
    if (image != null) {
        Image(image, null, modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(
                Icons.AutoMirrored.Outlined.MenuBook,
                null,
                Modifier.fillMaxSize(PLACEHOLDER_ICON_FRACTION),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Width : height of a book cover. */
internal const val COVER_RATIO = 3f / 4f
private const val PLACEHOLDER_ICON_FRACTION = 0.4f
