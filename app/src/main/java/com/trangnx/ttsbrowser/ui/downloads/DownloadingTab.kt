package com.trangnx.ttsbrowser.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.download.ChapterProgress
import com.trangnx.ttsbrowser.download.ChapterStep
import com.trangnx.ttsbrowser.download.DownloadRun
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.AppCard
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.common.EmptyState
import com.trangnx.ttsbrowser.ui.common.InfoRow
import com.trangnx.ttsbrowser.ui.common.InfoTable
import com.trangnx.ttsbrowser.ui.library.downloadResultText
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerSize
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerStroke
import com.trangnx.ttsbrowser.ui.theme.MinRowHeight
import com.trangnx.ttsbrowser.ui.theme.SmallSpinnerSize
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * The latest download: a summary card, the stories waiting in [queue] and those that [failed] before, then
 * its chapters with the newest (the one in progress) first. A failed chapter of a finished download has a
 * retry button that continues the download from it; one that stopped at its audio can go on with another voice
 * ([onChangeVoice]).
 */
@Composable
fun DownloadingTab(
    run: DownloadRun?,
    queue: List<DownloadRun>,
    failed: List<DownloadRun>,
    onCancel: () -> Unit,
    onRetry: (DownloadRun) -> Unit,
    onChangeVoice: (DownloadRun) -> Unit,
    onOpenPage: (String) -> Unit,
    onRemove: (DownloadRun) -> Unit,
    onClearQueue: () -> Unit,
) {
    if (run == null && queue.isEmpty() && failed.isEmpty()) {
        EmptyState(stringResource(R.string.downloads_running_empty), icon = Icons.Outlined.Download)
        return
    }
    val chapters = run?.chapters.orEmpty().withIndex().reversed()
    LazyColumn(Modifier.fillMaxSize()) {
        if (run != null) item(key = "summary") { RunSummary(run, onCancel, onChangeVoice, onOpenPage) }
        queueSection(queue, onRemove, onClearQueue)
        failedSection(failed, onRetry, onChangeVoice)
        if (chapters.isNotEmpty() && (queue.isNotEmpty() || failed.isNotEmpty())) {
            item(key = "chapters") { SectionHeading(stringResource(R.string.downloads_chapters_heading)) }
        }
        itemsIndexed(chapters, key = { _, it -> it.index }) { position, (index, chapter) ->
            if (position > 0) HorizontalDivider(thickness = Hairline, color = MaterialTheme.colorScheme.outlineVariant)
            val retry = run?.takeIf { !it.running && chapter.step == ChapterStep.Failed }?.let { { onRetry(it) } }
            ChapterRow(index + 1, chapter, retry)
        }
    }
}

@Composable
private fun RunSummary(run: DownloadRun, onCancel: () -> Unit, onChangeVoice: (DownloadRun) -> Unit, onOpenPage: (String) -> Unit) {
    val done = run.chapters.count { it.step == ChapterStep.Done }
    val status = run.result?.let { downloadResultText(LocalResources.current, it) } ?: stringResource(R.string.downloads_status_running)
    AppCard(Modifier.fillMaxWidth().padding(Spacing.lg)) {
        Text(run.bookTitle, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        InfoTable(
            listOf(
                InfoRow(stringResource(R.string.downloads_status), status),
                InfoRow(stringResource(R.string.downloads_chapters), stringResource(R.string.downloads_chapters_value, done, run.total)),
                InfoRow(stringResource(R.string.downloads_audio_voice), voiceLabel(run.voice)),
            ),
        )
        if (run.running) {
            LinearProgressIndicator(progress = { done.toFloat() / run.total }, modifier = Modifier.fillMaxWidth())
            AppButton(
                stringResource(R.string.download_stop),
                onCancel,
                Modifier.fillMaxWidth().padding(top = Spacing.md),
                variant = ButtonVariant.Secondary,
            )
        }
        if (run.canChangeVoice) {
            AppButton(
                stringResource(R.string.download_change_voice),
                { onChangeVoice(run) },
                Modifier.fillMaxWidth().padding(top = Spacing.md),
                variant = ButtonVariant.Secondary,
            )
        }
        // Only the user can pass the site's check; "Thử lại" then goes on from the chapter that failed.
        val checkUrl = run.chapters.lastOrNull()?.checkUrl
        if (checkUrl != null) {
            AppButton(
                stringResource(R.string.verification_open),
                { onOpenPage(checkUrl) },
                Modifier.fillMaxWidth().padding(top = Spacing.md),
                variant = ButtonVariant.Secondary,
            )
        }
    }
}

@Composable
private fun ChapterRow(number: Int, chapter: ChapterProgress, onRetry: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = MinRowHeight).padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(InlineSpinnerSize), contentAlignment = Alignment.Center) { StepIcon(chapter.step) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                chapter.title ?: stringResource(R.string.downloads_chapter_number, number),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stepText(chapter),
                style = MaterialTheme.typography.bodySmall,
                color = if (chapter.step == ChapterStep.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (chapter.step == ChapterStep.MakingAudio && chapter.audioTotal > 0) {
                LinearProgressIndicator(
                    progress = { chapter.audioDone.toFloat() / chapter.audioTotal },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (onRetry != null) {
            AppButton(stringResource(R.string.state_retry), onRetry, variant = ButtonVariant.Tonal, icon = Icons.Outlined.Refresh)
        }
    }
}

@Composable
private fun StepIcon(step: ChapterStep) = when (step) {
    ChapterStep.Done -> Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.tertiary)
    ChapterStep.Failed -> Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
    else -> CircularProgressIndicator(Modifier.size(SmallSpinnerSize), strokeWidth = InlineSpinnerStroke)
}

@Composable
private fun stepText(chapter: ChapterProgress): String {
    val text = when (chapter.step) {
        ChapterStep.LoadingPage -> stringResource(R.string.downloads_step_loading)
        ChapterStep.MakingAudio -> stringResource(R.string.downloads_step_audio, chapter.audioDone, chapter.audioTotal)
        ChapterStep.Failed -> stringResource(R.string.downloads_step_failed)
        ChapterStep.Done -> if (chapter.audioTotal > 0) stringResource(R.string.downloads_step_done_audio, chapter.audioTotal)
        else stringResource(R.string.downloads_step_done)
    }
    return if (chapter.stored) stringResource(R.string.downloads_step_stored, text) else text
}
