package com.trangnx.ttsbrowser.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.extraction.ContentSource
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.playback.PlaybackUiState
import com.trangnx.ttsbrowser.ui.browser.message
import com.trangnx.ttsbrowser.ui.common.rememberBarsVisibility
import com.trangnx.ttsbrowser.ui.player.SleepTimerSheet
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** On wide screens the bar stays a hand-sized pill instead of stretching edge to edge. */
private val MAX_BAR_WIDTH = 560.dp

/** Browser-side actions the reader offers; the host navigates back to the browser for them. */
class ReaderActions(
    val onBack: () -> Unit,
    /** Show the chapter's page in the browser. */
    val onOpenPage: (String) -> Unit,
    val onPickOther: () -> Unit,
    val onClearRule: () -> Unit,
)

/**
 * Reader for [ReaderViewModel.shown]; player state (highlight, position, errors) only when the player
 * holds that chapter. [pageResult] is the browser page's extraction: when it is this chapter, picking
 * another region / clearing the site's selector are offered.
 */
@Composable
fun ReaderScreen(viewModel: ReaderViewModel, pageResult: ExtractionResult.Success?, actions: ReaderActions) {
    val shown by viewModel.shown.collectAsStateWithLifecycle()
    val isLoaded by viewModel.isShownLoaded.collectAsStateWithLifecycle()
    val playerState by viewModel.playbackState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val savedBook by viewModel.savedBook.collectAsStateWithLifecycle()
    val sleepTimer by viewModel.sleepTimerState.collectAsStateWithLifecycle()
    val openingChapter by viewModel.openingChapter.collectAsStateWithLifecycle()
    val chapterError by viewModel.chapterError.collectAsStateWithLifecycle()
    val autoHide by viewModel.autoHideBars.collectAsStateWithLifecycle()
    val engine by viewModel.engine.collectAsStateWithLifecycle()
    val bars = rememberBarsVisibility()
    val barsHidden = autoHide && bars.hidden
    DisposableEffect(viewModel) {
        onDispose { viewModel.cancelChapterNavigation() }
    }
    var showDisplay by rememberSaveable { mutableStateOf(false) }
    var showSleepTimer by rememberSaveable { mutableStateOf(false) }
    var showSave by rememberSaveable { mutableStateOf(false) }

    val current = shown
    if (current == null) {
        // Nothing to show (e.g. the process was recreated).
        LaunchedEffect(Unit) { actions.onBack() }
        return
    }
    val readerSettings = settings ?: return
    val playback = if (isLoaded) playerState else PlaybackUiState()
    val chapter = current.chapter
    val samePage = pageResult?.takeIf { it.chapter.url == chapter.url }
    val note = when {
        samePage?.selectorMissed == true -> R.string.extract_selector_missed
        chapter.source == ContentSource.Selector -> R.string.extract_source_selector
        else -> null
    }

    // The whole screen takes the reader's paper and ink, bars included; sheets and dialogs keep the app theme.
    ReaderColorTheme(readerSettings.theme, readerSettings.textColor) {
        SystemBarIconsFor(MaterialTheme.colorScheme.background)
        Scaffold(
            modifier = Modifier.nestedScroll(bars.nestedScroll),
            topBar = {
                // The status bar strip stays so content never slides under it while the bar is away.
                Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                    Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars))
                    AnimatedVisibility(
                        visible = !barsHidden,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        ReaderTopBar(
                            chapter = chapter,
                            book = savedBook,
                            sleepTimer = sleepTimer,
                            onBack = actions.onBack,
                            onSleepTimer = { showSleepTimer = true },
                            onDisplay = { showDisplay = true },
                            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                        ) {
                            ReaderMenu(
                                onOpenPage = { actions.onOpenPage(chapter.url) },
                                saved = savedBook != null,
                                onSave = { showSave = true },
                                onPickOther = actions.onPickOther.takeIf { samePage != null },
                                onClearRule = actions.onClearRule.takeIf { samePage?.chapter?.source == ContentSource.Selector },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            // The bar floats over the text, which can scroll above it.
            val density = LocalDensity.current
            var barHeight by remember { mutableStateOf(0.dp) }
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                ReaderText(
                    loaded = current,
                    currentIndex = if (isLoaded) playback.sentenceIndex else -1,
                    fontSizeSp = readerSettings.fontSizeSp,
                    fontFamily = readerSettings.font.family,
                    note = note?.let { stringResource(it) },
                    onSentenceClick = viewModel::playFrom,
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
                        sentenceCount = current.sentences.size,
                        engine = engine,
                        rate = readerSettings.rate,
                        chapters = ChapterNav(
                            prevUrl = chapter.prevUrl,
                            nextUrl = chapter.nextUrl,
                            opening = openingChapter,
                            error = chapterError?.let { stringResource(it.message) },
                            onOpen = viewModel::openChapter,
                        ),
                        onPrevious = viewModel::previousSentence,
                        onTogglePlay = viewModel::togglePlayPause,
                        onNext = viewModel::nextSentence,
                        onRate = { showDisplay = true },
                        modifier = Modifier
                            .navigationBarsPadding()
                            .widthIn(max = MAX_BAR_WIDTH)
                            .padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.sm),
                    )
                }
            }
        }
    }
    if (showSave) {
        SaveBookDialog(
            suggestedName = remember { viewModel.suggestedBookName() },
            onSave = {
                viewModel.saveBook(it)
                showSave = false
            },
            onDismiss = { showSave = false },
        )
    }
    if (showSleepTimer) {
        SleepTimerSheet(
            state = sleepTimer,
            onMinutes = viewModel::startSleepTimer,
            onEndOfChapter = viewModel::startSleepTimerAtChapterEnd,
            onOff = viewModel::cancelSleepTimer,
            onDismiss = { showSleepTimer = false },
        )
    }
    if (showDisplay) {
        ReaderDisplaySheet(
            settings = readerSettings,
            onFontSize = viewModel::setFontSize,
            onTheme = viewModel::setTheme,
            onTextColor = viewModel::setTextColor,
            onFont = viewModel::setFont,
            onRate = viewModel::setRate,
            onDismiss = { showDisplay = false },
        )
    }
}
