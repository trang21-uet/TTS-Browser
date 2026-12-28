package com.trangnx.ttsbrowser.ui.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.playback.PlaybackUiState
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.player.PlayPauseButton
import com.trangnx.ttsbrowser.ui.player.shortLabel
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.ProgressLineMedium
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** Chapter navigation of the floating bar; a null URL disables that direction. */
class ChapterNav(
    val prevUrl: String?,
    val nextUrl: String?,
    val opening: Boolean,
    /** Why the last chapter failed to open, already in words. */
    val error: String?,
    /** Opens the page asking for a human check, when that is why it failed. */
    val onOpenCheck: (() -> Unit)?,
    val onOpen: (String) -> Unit,
)

/**
 * Floating TTS bar of the reader, on the reader's own paper: voice source, sentence position and speed
 * (tap to change it in the display sheet) above previous sentence, previous chapter, play/pause, next
 * chapter and next sentence. A 3 dp chapter progress line runs along its top; errors show under it.
 */
@Composable
fun ReaderTtsBar(
    state: PlaybackUiState,
    sentenceCount: Int,
    engine: SpeechEngine?,
    rate: Float,
    chapters: ChapterNav,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onRate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(Hairline, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            ChapterProgressLine(state.sentenceIndex, sentenceCount, opening = chapters.opening)
            BarBody(state, sentenceCount, engine, rate, chapters, onPrevious, onTogglePlay, onNext, onRate)
        }
    }
}

/** Chapter progress (sentence x of y) along the bar's top edge; runs back and forth while a chapter opens. */
@Composable
private fun ChapterProgressLine(sentenceIndex: Int, sentenceCount: Int, opening: Boolean) {
    val colors = MaterialTheme.colorScheme
    val line = Modifier.fillMaxWidth().height(ProgressLineMedium)
    if (opening) {
        LinearProgressIndicator(line, color = colors.primary, trackColor = colors.outlineVariant, gapSize = 0.dp)
        return
    }
    val progress = if (sentenceCount > 0) ((sentenceIndex + 1).toFloat() / sentenceCount).coerceIn(0f, 1f) else 0f
    Box(line.background(colors.outlineVariant)) {
        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(colors.primary))
    }
}

@Composable
private fun BarBody(
    state: PlaybackUiState,
    sentenceCount: Int,
    engine: SpeechEngine?,
    rate: Float,
    chapters: ChapterNav,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onRate: () -> Unit,
) {
    Column(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
        listOfNotNull(chapters.error, state.error).forEach { ErrorLine(it) }
        chapters.onOpenCheck?.let {
            AppButton(stringResource(R.string.verification_open), it, Modifier.align(Alignment.CenterHorizontally), ButtonVariant.Secondary)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = Spacing.xs)) {
                engine?.let {
                    Text(
                        stringResource(it.shortLabel),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    stringResource(R.string.playback_sentence_position, state.sentenceIndex + 1, sentenceCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val rateText = stringResource(R.string.reader_rate_short, rate)
            val rateLabel = stringResource(R.string.reader_rate)
            AppButton(
                text = rateText,
                onClick = onRate,
                // TalkBack would read only "1,0x" without saying what it is.
                modifier = Modifier.semantics { contentDescription = "$rateLabel $rateText" },
                variant = ButtonVariant.Secondary,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            IconButton(onClick = onPrevious) {
                Icon(Icons.AutoMirrored.Outlined.NavigateBefore, stringResource(R.string.player_previous))
            }
            ChapterButton(chapters, chapters.prevUrl, R.string.extract_prev, next = false)
            PlayPauseButton(state, onTogglePlay, filled = true)
            ChapterButton(chapters, chapters.nextUrl, R.string.extract_next, next = true)
            IconButton(onClick = onNext) {
                Icon(Icons.AutoMirrored.Outlined.NavigateNext, stringResource(R.string.player_next))
            }
        }
    }
}

@Composable
private fun ChapterButton(chapters: ChapterNav, url: String?, @StringRes label: Int, next: Boolean) {
    IconButton(onClick = { url?.let(chapters.onOpen) }, enabled = !chapters.opening && url != null) {
        Icon(if (next) Icons.Filled.SkipNext else Icons.Filled.SkipPrevious, stringResource(label))
    }
}

@Composable
private fun ErrorLine(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xs),
    )
}
