package com.trangnx.ttsbrowser.ui.library

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.download.DownloadState
import com.trangnx.ttsbrowser.ui.browser.message
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.AppCard
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerSize
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerStroke
import com.trangnx.ttsbrowser.ui.theme.ProgressLineMedium
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * The running download under the library's title: spinner, "Đang tải và tạo audio <story>: 12/50" on one
 * line over a thin progress line, and "Dừng"; under it, how many
 * stories are [queued] behind it. A tap anywhere else opens the downloads screen.
 */
@Composable
internal fun DownloadProgressCard(
    state: DownloadState.Running,
    queued: Int,
    onStop: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    AppCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onOpen,
        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.sm, top = Spacing.sm, bottom = Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            CircularProgressIndicator(Modifier.size(InlineSpinnerSize), color = colors.primary, strokeWidth = InlineSpinnerStroke)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    stringResource(
                        if (state.withAudio) R.string.download_progress_audio else R.string.download_progress,
                        state.bookTitle,
                        state.done,
                        state.total,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val progress = if (state.total > 0) (state.done.toFloat() / state.total).coerceIn(0f, 1f) else 0f
                Box(Modifier.fillMaxWidth().height(ProgressLineMedium).clip(MaterialTheme.shapes.extraSmall).background(colors.outlineVariant)) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(colors.primary))
                }
                if (queued > 0) {
                    Text(
                        stringResource(R.string.download_progress_queued, queued),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            AppButton(stringResource(R.string.download_stop), onClick = onStop, variant = ButtonVariant.Secondary)
        }
    }
}

/** What a finished download did, for the snackbar. */
internal fun downloadResultText(resources: Resources, state: DownloadState.Finished): String = when {
    state.cancelled -> resources.getString(R.string.download_cancelled, state.done)
    state.audioFailed -> resources.getString(R.string.download_audio_failed, state.done)
    state.failure != null ->
        resources.getString(R.string.download_failed, state.done, resources.getString(state.failure.message))
    state.reachedEnd -> resources.getString(R.string.download_done_end, state.done, state.bookTitle)
    else -> resources.getString(R.string.download_done, state.done, state.bookTitle)
}
