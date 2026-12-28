package com.trangnx.ttsbrowser.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.TtsBrowserApp
import com.trangnx.ttsbrowser.playback.LoadedChapter
import com.trangnx.ttsbrowser.ui.browser.BrowserScreen
import com.trangnx.ttsbrowser.ui.browser.BrowserViewModel
import com.trangnx.ttsbrowser.ui.browser.ExtractionUiState
import com.trangnx.ttsbrowser.ui.browser.ExtractionViewModel
import com.trangnx.ttsbrowser.ui.browser.rememberBrowserWebView
import com.trangnx.ttsbrowser.ui.common.rememberBarsVisibility
import com.trangnx.ttsbrowser.ui.downloads.DownloadsScreen
import com.trangnx.ttsbrowser.ui.library.ChapterDownloadSheetHost
import com.trangnx.ttsbrowser.ui.library.DownloadStart
import com.trangnx.ttsbrowser.ui.library.LibraryScreen
import com.trangnx.ttsbrowser.ui.library.LibraryViewModel
import com.trangnx.ttsbrowser.ui.reader.ReaderScreen
import com.trangnx.ttsbrowser.ui.reader.ReaderViewModel
import com.trangnx.ttsbrowser.ui.rules.ContentRulesViewModel
import com.trangnx.ttsbrowser.ui.rules.ReloadChaptersDialog
import com.trangnx.ttsbrowser.ui.settings.BackgroundPlaybackGuide
import com.trangnx.ttsbrowser.ui.settings.EdgeVoiceScreen
import com.trangnx.ttsbrowser.ui.settings.SettingsScreen
import com.trangnx.ttsbrowser.ui.settings.VieneuSettingsScreen
import com.trangnx.ttsbrowser.ui.update.UpdatePrompts
import kotlinx.coroutines.launch

@Composable
fun AppNavHost() {
    val appContext = LocalContext.current.applicationContext
    val container = (appContext as TtsBrowserApp).container
    var showBackgroundGuide by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val saveError = stringResource(R.string.settings_save_error)
    BackgroundPlaybackGuide(
        container.settingsRepository,
        showBackgroundGuide,
        onSaveError = { scope.launch { snackbar.showSnackbar(saveError) } },
        onClose = { showBackgroundGuide = false },
    )
    val resources = LocalResources.current
    LaunchedEffect(container, lifecycle, resources) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            container.speechFallbackNotices.collect { snackbar.showSnackbar(resources.getString(it)) }
        }
    }
    // Activity-scoped (outside NavHost): the page survives switching tabs, and the reader talks to
    // the browser page through the extraction view model.
    UpdatePrompts(container.updateController, snackbar)
    val browserViewModel: BrowserViewModel = viewModel(factory = BrowserViewModel.Factory)
    val extractionViewModel: ExtractionViewModel = viewModel(factory = ExtractionViewModel.Factory)
    val readerViewModel: ReaderViewModel = viewModel(factory = ReaderViewModel.Factory)
    val libraryViewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)
    val rulesViewModel: ContentRulesViewModel = viewModel(factory = ContentRulesViewModel.Factory)
    val browserWebView = rememberBrowserWebView(browserViewModel, container.adBlocker)
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    // Browser tab only: scrolling the page down tucks away the address bar and the bottom bars, and so does
    // picking blocks on the page, which has a bar of its own.
    val autoHide by container.settingsRepository.autoHideBars.collectAsStateWithLifecycle(initialValue = true)
    val bars = rememberBarsVisibility()
    val onBrowserTab = currentDestination?.route == TopLevelRoute.Browser.route
    val extraction by extractionViewModel.state.collectAsStateWithLifecycle()
    val hideBars = onBrowserTab && (extraction is ExtractionUiState.Picking || (autoHide && bars.hidden))
    LaunchedEffect(currentDestination?.route) { bars.show() }

    var readerDownload by remember { mutableStateOf<DownloadStart?>(null) }
    val readerActions = rememberReaderActions(
        navController, browserWebView, extractionViewModel,
        onDownload = { readerDownload = it },
        onSystemVoiceSettingsClosed = { container.ttsPlayer.refreshSpeechEngine() },
    )
    val downloadQueued = stringResource(R.string.download_queued)
    ChapterDownloadSheetHost(libraryViewModel, readerDownload, onDismiss = { readerDownload = null }) {
        scope.launch { snackbar.showSnackbar(downloadQueued) }
    }

    val reloadOffer by rulesViewModel.reloadOffer.collectAsStateWithLifecycle()
    if (reloadOffer.isNotEmpty()) {
        ReloadChaptersDialog(reloadOffer.sumOf { it.chapters.size }, onReload = rulesViewModel::acceptReload, onKeep = rulesViewModel::declineReload)
    }

    // Collected for the whole Activity; a result that finishes after the user left the browser is dropped.
    LaunchedEffect(extractionViewModel) {
        extractionViewModel.openReader.collect { result ->
            if (navController.currentDestination?.route != TopLevelRoute.Browser.route) return@collect
            readerViewModel.showFromPage(LoadedChapter(result.chapter, result.sentences), continuing = false)
            navController.openReader()
            rulesViewModel.finishPageChanges()
        }
    }

    // A saved story finished loading: the reader opens above whichever tab the user is on by then.
    LaunchedEffect(libraryViewModel) {
        libraryViewModel.resume.collect { request ->
            readerViewModel.resume(request.chapter, request.startIndex)
            navController.openReader()
        }
    }

    // A page that needs the user (a human check) before the app can load the site's chapters again.
    val openPage: (String) -> Unit = { url ->
        navController.navigateToTab(TopLevelRoute.Browser.route)
        browserWebView.loadUrl(url)
    }

    Scaffold(
        // The reader hosts the same snackbars itself, above its TTS bar.
        snackbarHost = { if (currentDestination?.route != READER_ROUTE) SnackbarHost(snackbar) },
        bottomBar = {
            if (currentDestination?.route != READER_ROUTE) {
                AppBottomBars(container.updateController, readerViewModel, navController, currentDestination, bars, hideBars) {
                    readerViewModel.showLoaded()
                    navController.openReader()
                }
            }
        },
    ) { innerPadding ->
        // Consumed so a tab's own Scaffold does not add the status and navigation bars a second time.
        val tabModifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        // Tabs take the scaffold padding; the reader handles insets itself (its colors reach the status bar).
        NavHost(navController = navController, startDestination = TopLevelRoute.Library.route) {
            composable(TopLevelRoute.Browser.route) {
                BrowserScreen(
                    browserViewModel, extractionViewModel, browserWebView, bars, hideBars,
                    tabModifier,
                )
            }
            navigation(startDestination = LIBRARY_MAIN_ROUTE, route = TopLevelRoute.Library.route) {
                composable(LIBRARY_MAIN_ROUTE) {
                    Box(tabModifier) {
                        LibraryScreen(
                            libraryViewModel,
                            onOpenDownloads = { navController.navigate(LIBRARY_DOWNLOADS_ROUTE) { launchSingleTop = true } },
                            onOpenBrowser = { navController.navigateToTab(TopLevelRoute.Browser.route) },
                            onOpenPage = openPage,
                        )
                    }
                }
                composable(LIBRARY_DOWNLOADS_ROUTE) {
                    Box(tabModifier) { DownloadsScreen(onBack = { navController.popBackStack() }, onOpenPage = openPage) }
                }
            }
            navigation(startDestination = SETTINGS_MAIN_ROUTE, route = TopLevelRoute.Settings.route) {
                composable(SETTINGS_MAIN_ROUTE) {
                    Box(tabModifier) {
                        SettingsScreen(
                            onBackgroundGuide = { showBackgroundGuide = true },
                            onOpenEdge = { navController.navigate(SETTINGS_EDGE_ROUTE) { launchSingleTop = true } },
                            onOpenVieneu = { navController.navigate(SETTINGS_VIENEU_ROUTE) { launchSingleTop = true } },
                            onSystemVoiceSettingsClosed = { container.ttsPlayer.refreshSpeechEngine() },
                        )
                    }
                }
                composable(SETTINGS_EDGE_ROUTE) {
                    Box(tabModifier) { EdgeVoiceScreen(onBack = { navController.popBackStack() }) }
                }
                composable(SETTINGS_VIENEU_ROUTE) {
                    Box(tabModifier) { VieneuSettingsScreen(onBack = { navController.popBackStack() }) }
                }
            }
            composable(READER_ROUTE) {
                val pageResult by extractionViewModel.pageResult.collectAsStateWithLifecycle()
                ReaderScreen(readerViewModel, rulesViewModel, pageResult, readerActions, snackbar)
            }
        }
    }
}
