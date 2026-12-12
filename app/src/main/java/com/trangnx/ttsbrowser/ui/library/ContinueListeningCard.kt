package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.theme.ContinueCoverHeight
import com.trangnx.ttsbrowser.ui.theme.ContinueCoverWidth
import com.trangnx.ttsbrowser.ui.theme.Spacing
import java.io.File

/**
 * The story read last, above all stories: cover on the left; "Nghe tiếp", the title in the serif, the
 * chapter, the sentence and chapter progress, and "Đọc tiếp" (the tab's one Primary button). A tap anywhere
 * on the card continues too; [loading] while the chapter loads.
 */
@Composable
internal fun ContinueListeningCard(
    info: ContinueListening,
    cover: File?,
    loading: Boolean,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onContinue,
        enabled = !loading,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(Modifier.padding(Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            CoverImage(cover, Modifier.size(ContinueCoverWidth, ContinueCoverHeight).clip(MaterialTheme.shapes.small))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                val secondary = MaterialTheme.colorScheme.onSurfaceVariant
                Text(
                    stringResource(R.string.library_continue_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(info.item.book.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(chapterLine(info), style = MaterialTheme.typography.bodySmall, color = secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(positionLine(info), style = MaterialTheme.typography.labelMedium, color = secondary, maxLines = 1)
                AppButton(
                    stringResource(R.string.library_continue_action),
                    onClick = onContinue,
                    modifier = Modifier.padding(top = Spacing.xs),
                    icon = Icons.Filled.PlayArrow,
                    variant = ButtonVariant.Primary,
                    loading = loading,
                )
            }
        }
    }
}

/** "Ch. 476 · Đêm mưa ở trấn Thanh Khê", "Ch. 476" when the title is only the number, the title without a number. */
@Composable
private fun chapterLine(info: ContinueListening): String {
    val number = info.chapterNumber ?: return info.chapterName
    return if (info.chapterName.isBlank()) {
        stringResource(R.string.library_progress_chapter, number)
    } else {
        stringResource(R.string.library_continue_chapter, number, info.chapterName)
    }
}

/** "Câu 12 · 476/1200 chương", or "Câu 12" without a chapter count. */
@Composable
private fun positionLine(info: ContinueListening): String {
    val number = info.chapterNumber
    val total = info.totalChapters
    return if (number != null && total != null) {
        stringResource(R.string.library_continue_sentence_of, info.sentenceNumber, number, total)
    } else {
        stringResource(R.string.library_continue_sentence, info.sentenceNumber)
    }
}
