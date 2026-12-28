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
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.CircularProgressIndicator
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
import com.trangnx.ttsbrowser.download.UnseenChapters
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
    /** Marks the story as completed, or takes the mark off. */
    val onToggleCompleted: () -> Unit,
    val onDelete: () -> Unit,
    val onDownload: () -> Unit,
    /** Null: the story has no downloaded chapters. */
    val onDeleteDownloads: (() -> Unit)?,
    /** Chapters published and not read or downloaded yet; null: not known (not scanned, or the scan failed). */
    val unseen: UnseenChapters? = null,
) {
    val hasNew: Boolean get() = unseen != null && unseen.count > 0
}

/** One story as a row: small cover, title, chapter being read. A long press opens its menu. */
@Composable
fun BookRow(item: BookWithProgress, cover: File?, downloaded: Int, loading: Boolean, actions: BookActions, onClick: () -> Unit) {
    val menuOpen = remember { mutableStateOf(false) }
    ListItem(
        leadingContent = { CoverImage(cover, Modifier.width(ListCoverWidth).aspectRatio(COVER_RATIO).clip(MaterialTheme.shapes.extraSmall)) },
        headlineContent = { Text(item.book.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            val new = actions.unseen.takeIf { actions.hasNew }
            Text(readingText(item, downloaded, new), maxLines = readingLines(item, downloaded, new), overflow = TextOverflow.Ellipsis)
        },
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
private fun readingText(item: BookWithProgress, downloaded: Int, new: UnseenChapters?): String {
    val reading = item.progress?.let { stringResource(R.string.library_reading, it.chapterTitle) } ?: item.book.host
    val newLine = new?.let { newChaptersText(it) }
    return listOfNotNull(
        reading,
        newLine,
        stringResource(R.string.library_completed).takeIf { item.book.completed },
        stringResource(R.string.library_downloaded, downloaded).takeIf { downloaded > 0 },
    ).joinToString("\n")
}

/** "3 chương mới", or "30+ chương mới" when the scan stopped early. */
@Composable
internal fun newChaptersText(new: UnseenChapters): String =
    stringResource(if (new.atLeast) R.string.library_new_chapters_more else R.string.library_new_chapters, new.count)

/** Room for a two-line chapter title plus the new, completed and downloaded lines. */
private fun readingLines(item: BookWithProgress, downloaded: Int, new: UnseenChapters?) =
    2 + listOf(downloaded > 0, new != null, item.book.completed).count { it }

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
        BookMenu(item, onCover, menuOpen, actions)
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

/** The "⋮" button; it and a long press on the story open [BookMenuSheet]. */
@Composable
private fun BookMenu(item: BookWithProgress, onCover: Boolean, menuOpen: MutableState<Boolean>, actions: BookActions) {
    var open by menuOpen
    IconButton(onClick = { open = true }) {
        PaperDisc(onCover) {
            Icon(Icons.Outlined.MoreVert, stringResource(R.string.library_more), Modifier.padding(Spacing.xs))
        }
    }
    if (open) BookMenuSheet(item, actions, onDismiss = { open = false })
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
