package com.trangnx.ttsbrowser.ui.reader

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.db.BookEntity
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.playback.SleepTimerState
import com.trangnx.ttsbrowser.text.ChapterNumbers
import com.trangnx.ttsbrowser.ui.player.rememberMinutesLeft
import com.trangnx.ttsbrowser.ui.theme.Spacing
import com.trangnx.ttsbrowser.ui.theme.TimerPillHeight
import com.trangnx.ttsbrowser.ui.theme.TopBarHeight

/**
 * Reader's top bar, on the reader's paper: back, the chapter name over "<story> · 476/1200" (the site
 * for a story not saved), the sleep timer (a pill with the time left while it runs), display and the
 * menu button ([onMenu] opens the "Tùy chọn" sheet).
 */
@Composable
internal fun ReaderTopBar(
    chapter: Chapter,
    book: BookEntity?,
    sleepTimer: SleepTimerState,
    onBack: () -> Unit,
    onSleepTimer: () -> Unit,
    onDisplay: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = TopBarHeight).padding(horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.reader_back))
        }
        Column(Modifier.weight(1f).padding(horizontal = Spacing.xs, vertical = Spacing.xs)) {
            Text(
                chapter.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                readerSubtitle(chapter, book),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SleepTimerButton(sleepTimer, onSleepTimer)
        IconButton(onClick = onDisplay) {
            Icon(Icons.Outlined.FormatSize, stringResource(R.string.reader_display))
        }
        IconButton(onClick = onMenu) {
            Icon(Icons.Outlined.MoreVert, stringResource(R.string.browser_menu))
        }
    }
}

/** "Tên truyện · 476/1200", "Tên truyện · Ch. 476" or just the name; the site for a story not saved. */
@Composable
internal fun readerSubtitle(chapter: Chapter, book: BookEntity?): String {
    if (book == null) {
        return remember(chapter.url) { Uri.parse(chapter.url).host.orEmpty().removePrefix("www.") }
    }
    val number = ChapterNumbers.of(chapter.title, chapter.url) ?: return book.title
    val total = book.totalChapters?.takeIf { it >= number }
    val progress = if (total != null) {
        stringResource(R.string.library_progress_of, number, total)
    } else {
        stringResource(R.string.library_progress_chapter, number)
    }
    return stringResource(R.string.reader_top_subtitle, book.title, progress)
}

/** Moon icon while off; while running a `primaryContainer` pill reading "23 phút" or "Hết chương". */
@Composable
private fun SleepTimerButton(state: SleepTimerState, onClick: () -> Unit) {
    val label = when (state) {
        SleepTimerState.Off -> null
        is SleepTimerState.Countdown -> stringResource(R.string.sleep_timer_minutes, rememberMinutesLeft(state))
        SleepTimerState.EndOfChapter -> stringResource(R.string.sleep_timer_end_of_chapter)
    }
    if (label == null) {
        IconButton(onClick = onClick) {
            Icon(Icons.Outlined.Bedtime, stringResource(R.string.sleep_timer))
        }
        return
    }
    val description = stringResource(R.string.sleep_timer_pill_description, label)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.padding(horizontal = Spacing.xs).semantics { contentDescription = description },
    ) {
        Row(
            Modifier.heightIn(min = TimerPillHeight).padding(horizontal = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
