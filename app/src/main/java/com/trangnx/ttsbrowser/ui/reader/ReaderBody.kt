package com.trangnx.ttsbrowser.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.trangnx.ttsbrowser.data.settings.ReaderSettings
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.playback.LoadedChapter
import com.trangnx.ttsbrowser.playback.PlaybackUiState
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** On wide screens the bar stays a hand-sized pill instead of stretching edge to edge. */
private val MAX_BAR_WIDTH = 560.dp

/**
 * The reader's text with the floating TTS bar over it. Snackbars sit just above the bar (or the
 * navigation bar while the bar is hidden), never on top of it.
 */
@Composable
internal fun ReaderBody(
    loaded: LoadedChapter,
    playback: PlaybackUiState,
    isLoaded: Boolean,
    settings: ReaderSettings,
    engine: SpeechEngine?,
    note: String?,
    chapters: ChapterNav,
    barsHidden: Boolean,
    padding: PaddingValues,
    snackbar: SnackbarHostState,
    viewModel: ReaderViewModel,
    onRate: () -> Unit,
    onParagraphHold: (String) -> Unit,
) {
    // The bar floats over the text, which can scroll above it.
    val density = LocalDensity.current
    var barHeight by remember { mutableStateOf(0.dp) }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ReaderText(
            loaded = loaded,
            currentIndex = if (isLoaded) playback.sentenceIndex else -1,
            fontSizeSp = settings.fontSizeSp,
            fontFamily = settings.font.family,
            note = note,
            onSentenceClick = viewModel::playFrom,
            onParagraphHold = onParagraphHold,
            modifier = Modifier.padding(top = padding.calculateTopPadding()),
            bottomInset = maxOf(barHeight, padding.calculateBottomPadding()),
        )
        AnimatedVisibility(
            visible = !barsHidden,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { barHeight = with(density) { it.height.toDp() } },
        ) {
            ReaderTtsBar(
                state = playback,
                sentenceCount = loaded.sentences.size,
                engine = engine,
                rate = settings.rate,
                chapters = chapters,
                onPrevious = viewModel::previousSentence,
                onTogglePlay = viewModel::togglePlayPause,
                onNext = viewModel::nextSentence,
                onRate = onRate,
                modifier = Modifier
                    .navigationBarsPadding()
                    .widthIn(max = MAX_BAR_WIDTH)
                    .padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.sm),
            )
        }
        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .then(if (barsHidden) Modifier.navigationBarsPadding() else Modifier.padding(bottom = barHeight)),
        )
    }
}
