package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.download.NewChapters
import com.trangnx.ttsbrowser.text.ChapterNumbers
import com.trangnx.ttsbrowser.ui.common.MaxFontScale
import com.trangnx.ttsbrowser.ui.theme.CoverTickSize
import com.trangnx.ttsbrowser.ui.theme.FixedSpaceMaxFontScale
import com.trangnx.ttsbrowser.ui.theme.Spacing
import java.io.File

/** Labels and the menu on the cover sit on paper, slightly see-through so the cover still shows around them. */
internal const val COVER_BADGE_ALPHA = 0.9f

/**
 * One story as a cell of the three-column grid: the cover carries the reading progress ("476/1200")
 * at the bottom, a green tick when chapters are downloaded and the menu at the top; the title below.
 * A long press opens the same menu.
 */
@Composable
fun BookCard(item: BookWithProgress, cover: File?, downloaded: Int, loading: Boolean, actions: BookActions, onClick: () -> Unit) {
    val menuOpen = remember { mutableStateOf(false) }
    Column(Modifier.bookClickable(loading, menuOpen, onClick).padding(bottom = Spacing.sm)) {
        Box {
            CoverImage(cover, Modifier.fillMaxWidth().aspectRatio(COVER_RATIO).clip(MaterialTheme.shapes.small))
            if (downloaded > 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.align(Alignment.TopStart).padding(Spacing.xs),
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = stringResource(R.string.library_has_downloads),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(CoverTickSize),
                    )
                }
            }
            Box(Modifier.align(Alignment.TopEnd)) { LoadingOrMenu(item, loading, actions, menuOpen, onCover = true) }
            actions.newChapters?.let { new ->
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.xs),
                ) {
                    MaxFontScale(FixedSpaceMaxFontScale) {
                        Text(
                            newChaptersBadge(new),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = Spacing.xs),
                        )
                    }
                }
            }
            progressLabel(item)?.let { label ->
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = COVER_BADGE_ALPHA),
                    modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.xs),
                ) {
                    // The cover's width is fixed: past this scale "Ch. 478" would lose its digits.
                    MaxFontScale(FixedSpaceMaxFontScale) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = Spacing.xs),
                        )
                    }
                }
            }
        }
        Text(
            item.book.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.sm),
        )
    }
}

/** "+3" or "+30+": short enough for the cover's corner, next to the progress label. */
@Composable
private fun newChaptersBadge(new: NewChapters): String = stringResource(R.string.library_new_badge, new.count) + if (new.atLeast) "+" else ""

/** "476/1200" with a known chapter count, "Ch. 476" without; null when the chapter has no number. */
@Composable
private fun progressLabel(item: BookWithProgress): String? {
    val progress = item.progress ?: return null
    val number = ChapterNumbers.of(progress.chapterTitle, progress.chapterUrl) ?: return null
    val total = item.book.totalChapters?.takeIf { it >= number }
    return if (total != null) {
        stringResource(R.string.library_progress_of, number, total)
    } else {
        stringResource(R.string.library_progress_chapter, number)
    }
}
