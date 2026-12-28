package com.trangnx.ttsbrowser.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.extraction.ContentSource
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.playback.PlaybackUiState
import com.trangnx.ttsbrowser.ui.browser.message
import com.trangnx.ttsbrowser.ui.common.rememberBarsVisibility
import com.trangnx.ttsbrowser.ui.library.DownloadStart
import com.trangnx.ttsbrowser.ui.player.SleepTimerSheet
import com.trangnx.ttsbrowser.ui.rules.ContentRulesDialog
import com.trangnx.ttsbrowser.ui.rules.ContentRulesViewModel
import com.trangnx.ttsbrowser.ui.rules.HideParagraphSheet
import com.trangnx.ttsbrowser.ui.settings.rememberSystemVoiceSettingsOpener
import kotlinx.coroutines.launch

/**
 * Reader for [ReaderViewModel.shown]; player state (highlight, position, errors) only when the player
 * holds that chapter. [pageResult] is the browser page's extraction: when it is this chapter, a region that
 * was not found on it is reported. App-wide snackbars show through [snackbar]
 * so they land above the TTS bar.
 */
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    rules: ContentRulesViewModel,
    pageResult: ExtractionResult.Success?,
    actions: ReaderActions,
    snackbar: SnackbarHostState,
) {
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
    var showMenu by rememberSaveable { mutableStateOf(false) }
    var showRules by rememberSaveable { mutableStateOf(false) }
    var held by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var showEditions by rememberSaveable { mutableStateOf(false) }
    val editions by viewModel.editions.collectAsStateWithLifecycle()
    val speech by viewModel.speechSettings.collectAsStateWithLifecycle()
    val openSystemVoice = rememberSystemVoiceSettingsOpener(actions.onSystemVoiceSettingsClosed)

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
                            onMenu = { showMenu = true },
                            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                        )
                    }
                }
            },
        ) { padding ->
            ReaderBody(
                loaded = current,
                playback = playback,
                isLoaded = isLoaded,
                settings = readerSettings,
                engine = engine,
                note = note?.let { stringResource(it) },
                chapters = ChapterNav(
                    prevUrl = chapter.prevUrl,
                    nextUrl = chapter.nextUrl,
                    opening = openingChapter,
                    error = chapterError?.let { stringResource(it.reason.message) },
                    onOpenCheck = chapterError?.checkUrl?.let { url -> { actions.onOpenPage(url) } },
                    onOpen = viewModel::openChapter,
                ),
                barsHidden = barsHidden,
                padding = padding,
                snackbar = snackbar,
                viewModel = viewModel,
                onRate = { showDisplay = true },
                onParagraphHold = { held = it },
            )
        }
    }
    if (showMenu) {
        val book = savedBook
        ReaderMenuSheet(
            ReaderMenuContent(
                saved = book != null,
                onSave = { showSave = true },
                // From the chapter after this one: the open chapter is read or downloaded already.
                onDownload = book?.let { b ->
                    chapter.nextUrl?.let { next -> { actions.onDownload(DownloadStart(b.id, b.title, next, chapterTitle = "", readingUrl = chapter.url)) } }
                },
                onOpenPage = { actions.onOpenPage(chapter.url) },
                edition = editions.known.takeIf { it.size > 1 }?.let { known -> known.firstOrNull { it.path == editions.current }?.label.orEmpty() },
                onEdition = { showEditions = true },
                onRules = { showRules = true },
                onVoice = {
                    when (val engine = speech?.engine) {
                        null -> Unit
                        SpeechEngine.System -> openSystemVoice()
                        else -> actions.onOpenVoice(engine)
                    }
                },
            ),
            onDismiss = { showMenu = false },
        )
    }
    if (showRules) {
        ContentRulesDialog(
            rules, chapter,
            onPick = {
                showRules = false
                actions.onPickOnPage(chapter.url)
            },
            onClose = {
                showRules = false
                if (rules.finishPageChanges()) viewModel.reloadShown()
            },
        )
    }
    held?.let { paragraph ->
        val hidden = stringResource(R.string.hide_done)
        val undo = stringResource(R.string.hide_undo)
        HideParagraphSheet(
            chapter, paragraph,
            onHide = { ruleScope, kind, value ->
                rules.save(chapter.url, ruleScope, kind, value) { rule ->
                    scope.launch {
                        val answer = snackbar.showSnackbar(hidden, undo, duration = SnackbarDuration.Short)
                        if (answer == SnackbarResult.ActionPerformed) rules.delete(chapter.url, rule)
                    }
                }
            },
            onDismiss = { held = null },
        )
    }
    if (showEditions) {
        EditionSheet(editions, onChoose = viewModel::switchEdition, onDismiss = { showEditions = false })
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
