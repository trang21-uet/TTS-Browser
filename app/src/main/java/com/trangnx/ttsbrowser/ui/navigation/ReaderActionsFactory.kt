package com.trangnx.ttsbrowser.ui.navigation

import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation.NavHostController
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.ui.browser.ExtractionViewModel
import com.trangnx.ttsbrowser.ui.browser.PageRequest
import com.trangnx.ttsbrowser.ui.browser.pageOf
import com.trangnx.ttsbrowser.ui.library.DownloadStart
import com.trangnx.ttsbrowser.ui.reader.ReaderActions

/**
 * The reader's requests to the rest of the app: the browser page (open, pick a region, clear it), the
 * voice screens of the Settings tab and the host-level download sheet and background guide.
 */
@Composable
internal fun rememberReaderActions(
    navController: NavHostController,
    browserWebView: WebView,
    extractionViewModel: ExtractionViewModel,
    onDownload: (DownloadStart) -> Unit,
    onSystemVoiceSettingsClosed: () -> Unit,
    onBackgroundGuide: () -> Unit,
): ReaderActions {
    val download by rememberUpdatedState(onDownload)
    val systemVoiceClosed by rememberUpdatedState(onSystemVoiceSettingsClosed)
    val backgroundGuide by rememberUpdatedState(onBackgroundGuide)
    return remember(navController, browserWebView, extractionViewModel) {
        // Over to the browser tab, loading [url] unless the page shows it already.
        // Switching tabs like the tab bar keeps a Library/Settings tab's saved state.
        val showPage: (String?) -> Unit = { url ->
            navController.popBackStack(READER_ROUTE, inclusive = true)
            navController.navigateToTab(TopLevelRoute.Browser.route)
            if (url != null && pageOf(url) != browserWebView.url?.let(::pageOf)) browserWebView.loadUrl(url)
        }
        ReaderActions(
            onBack = { navController.popBackStack(READER_ROUTE, inclusive = true) },
            onOpenPage = showPage,
            onPickOther = {
                extractionViewModel.request(PageRequest.Pick)
                showPage(null)
            },
            onClearRule = {
                extractionViewModel.request(PageRequest.ClearRule)
                showPage(null)
            },
            onDownload = { download(it) },
            // Pushed over the reader inside the Settings tab; back returns to the reader.
            onOpenVoice = { engine ->
                val route = if (engine == SpeechEngine.VieNeu) SETTINGS_VIENEU_ROUTE else SETTINGS_EDGE_ROUTE
                navController.navigate(route) { launchSingleTop = true }
            },
            onSystemVoiceSettingsClosed = { systemVoiceClosed() },
            onBackgroundGuide = { backgroundGuide() },
        )
    }
}
