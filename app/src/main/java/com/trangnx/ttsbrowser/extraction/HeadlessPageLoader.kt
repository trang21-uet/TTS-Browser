package com.trangnx.ttsbrowser.extraction

import android.content.Context
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Loads a page in a WebView that is not attached to any UI and extracts its chapter, for opening a
 * saved story or the next chapter while the browser tab is not showing it (e.g. from the notification).
 * Shares cookies with the browser tab, so a site that needs a login or passed a challenge there works here too.
 */
class HeadlessPageLoader(
    context: Context,
    private val extractor: ReadabilityExtractor,
    private val adBlocker: AdBlocker,
) : ChapterLoader {
    private val appContext = context.applicationContext

    override suspend fun load(url: String): ExtractionResult = load(url, rules = null)

    /** Reads the page with [rules] instead of the saved ones (null: the saved ones), to try them out. */
    suspend fun load(url: String, rules: PageRules?): ExtractionResult = withContext(Dispatchers.Main) { loadAndExtract(url, rules) }

    private suspend fun loadAndExtract(url: String, rules: PageRules?): ExtractionResult = coroutineScope {
        val webView = WebView(appContext)
        val settled = CompletableDeferred<String>() // LOADED, otherwise why not
        var settle: Job? = null
        try {
            webView.settings.applyPageDefaults()
            webView.applyCookieDefaults()
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.scheme?.lowercase().let { it != "http" && it != "https" }

                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) = adBlocker.intercept(request)

                // Redirects and challenge pages finish more than once: wait until no other load follows.
                override fun onPageFinished(view: WebView, url: String?) {
                    settle?.cancel()
                    settle = launch {
                        delay(SETTLE_MS)
                        settled.complete(LOADED)
                    }
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) settled.complete(error.description.toString())
                }

                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                    // Other statuses come with real pages (403: a check that lets the page load by itself).
                    if (request.isForMainFrame && response.statusCode in GONE_STATUSES) settled.complete(GONE)
                }

                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    settled.complete("renderer gone")
                    return true
                }
            }
            webView.loadUrl(url)
            val error = withTimeoutOrNull(LOAD_TIMEOUT_MS) { settled.await() } ?: "timeout"
            val landed = webView.url ?: url
            when {
                error == GONE -> ExtractionResult.Failure(ExtractionResult.Reason.NoContent, error)
                error != LOADED -> ExtractionResult.Failure(ExtractionResult.Reason.LoadFailed, error)
                VerificationPage.isRedirect(url, landed) -> ExtractionResult.Failure(ExtractionResult.Reason.NeedsVerification, checkUrl = url)
                else -> extractor.extract(webView.asScriptRunner(), landed, rules)
            }
        } finally {
            settle?.cancel()
            flushPageCookies() // the site may have renewed the session cookie
            webView.stopLoading()
            webView.destroy()
        }
    }

    private companion object {
        const val LOADED = ""
        const val GONE = "page does not exist"
        val GONE_STATUSES = setOf(404, 410)
        const val LOAD_TIMEOUT_MS = 15_000L
        const val SETTLE_MS = 500L
    }
}
