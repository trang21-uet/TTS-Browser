package com.trangnx.ttsbrowser.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.download.DownloadRun
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.library.downloadResultText
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.MinRowHeight
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** "Đang chờ · N": the stories to download next, in order, each with a button to take it out. */
internal fun LazyListScope.queueSection(queue: List<DownloadRun>, onRemove: (DownloadRun) -> Unit, onClear: () -> Unit) {
    if (queue.isEmpty()) return
    item(key = "queue") {
        SectionHeading(stringResource(R.string.downloads_queue_heading, queue.size)) {
            if (queue.size > 1) AppButton(stringResource(R.string.downloads_queue_clear), onClear, variant = ButtonVariant.Text)
        }
    }
    itemsIndexed(queue, key = { _, it -> "queue-${it.bookId}-${it.reloads}" }) { position, item ->
        StoryRow(position, item.bookTitle, stringResource(if (item.reloads) R.string.downloads_queue_reload else R.string.downloads_queue_chapters, item.total - item.chapters.size)) {
            IconButton(onClick = { onRemove(item) }) {
                Icon(Icons.Outlined.Close, stringResource(R.string.downloads_queue_remove, item.bookTitle))
            }
        }
    }
}

/** "Chưa tải xong · N": earlier downloads that failed while others were waiting, each with "Thử lại", and "Đổi giọng" when it stopped at its audio. */
internal fun LazyListScope.failedSection(failed: List<DownloadRun>, onRetry: (DownloadRun) -> Unit, onChangeVoice: (DownloadRun) -> Unit) {
    if (failed.isEmpty()) return
    item(key = "failed") { SectionHeading(stringResource(R.string.downloads_failed_heading, failed.size)) }
    itemsIndexed(failed, key = { _, it -> "failed-${it.bookId}-${it.reloads}" }) { position, item ->
        val reason = item.result?.let { downloadResultText(LocalResources.current, it) }.orEmpty()
        StoryRow(position, item.bookTitle, reason, MaterialTheme.colorScheme.error) {
            Column(horizontalAlignment = Alignment.End) {
                AppButton(stringResource(R.string.state_retry), { onRetry(item) }, variant = ButtonVariant.Tonal, icon = Icons.Outlined.Refresh)
                if (item.canChangeVoice) {
                    AppButton(stringResource(R.string.download_change_voice), { onChangeVoice(item) }, variant = ButtonVariant.Text)
                }
            }
        }
    }
}

@Composable
internal fun SectionHeading(text: String, action: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        action()
    }
}

@Composable
private fun StoryRow(
    position: Int,
    title: String,
    detail: String,
    detailColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    action: @Composable () -> Unit,
) {
    if (position > 0) HorizontalDivider(thickness = Hairline, color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier.fillMaxWidth().heightIn(min = MinRowHeight)
            .padding(start = Spacing.lg, end = Spacing.sm, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = detailColor)
        }
        action()
    }
}
