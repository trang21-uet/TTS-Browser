package com.trangnx.ttsbrowser.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.playback.LoadedChapter
import com.trangnx.ttsbrowser.playback.PlaybackUiState
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.MiniPlayButtonSize
import com.trangnx.ttsbrowser.ui.theme.MiniPlayerHeight
import com.trangnx.ttsbrowser.ui.theme.ProgressLineThin
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * Loaded chapter above the tab bar: a thin progress line on top, the chapter title, "Câu x/y · voice
 * source" (or the error) and a round play/pause button. Tapping the row opens the reader.
 */
@Composable
fun MiniPlayerBar(
    loaded: LoadedChapter,
    state: PlaybackUiState,
    engine: SpeechEngine?,
    onTogglePlay: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val total = loaded.sentences.size
    val progress = if (total == 0) 0f else ((state.sentenceIndex + 1f) / total).coerceIn(0f, 1f)
    val position = state.sentenceIndex + 1
    val subtitle = state.error ?: engine?.let { stringResource(R.string.mini_player_position, position, total, stringResource(it.shortLabel)) }
        ?: stringResource(R.string.playback_sentence_position, position, total)
    Column(
        modifier
            .fillMaxWidth()
            .height(MiniPlayerHeight)
            .background(colors.secondaryContainer)
            .clickable(onClick = onOpen),
    ) {
        // Hairline along the top edge, with the chapter progress drawn over its start.
        Box(Modifier.fillMaxWidth().height(ProgressLineThin)) {
            HorizontalDivider(thickness = Hairline, color = colors.outlineVariant)
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(colors.primary))
        }
        Row(
            Modifier.fillMaxWidth().weight(1f).padding(start = Spacing.lg, end = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    loaded.chapter.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.error != null) colors.error else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PlayPauseButton(state, onTogglePlay, filled = true, size = MiniPlayButtonSize)
        }
    }
}
