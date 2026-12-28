package com.trangnx.ttsbrowser.ui.browser

import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.extraction.PickedElement
import com.trangnx.ttsbrowser.extraction.RuleScope

/** A successful extraction loads the chapter and opens the reader, so there is no "ready" state here. */
sealed interface ExtractionUiState {
    data object Idle : ExtractionUiState
    data object Extracting : ExtractionUiState
    data class Failed(val reason: ExtractionResult.Reason) : ExtractionUiState

    /** [scope]: the chapters the next choice is for; [excluded]: blocks left out since picking started. */
    data class Picking(
        val picked: PickedElement? = null,
        val error: PickError? = null,
        val scope: RuleScope = RuleScope.Story,
        val excluded: Int = 0,
    ) : ExtractionUiState
}

enum class PickError {
    /** No unique selector could be built for the picked element. */
    NoSelector,

    /** Nothing sets the block apart from the story's paragraphs, so leaving it out could drop story text. */
    NothingDistinct,

    /** The page has no http(s) host to remember the selector for. */
    CannotSave,
}

/** Work the reader asks of the browser page, run once the browser is shown again. */
sealed interface PageRequest {
    /**
     * Pick what to take and leave out once [url], asked while the browser showed [fromUrl], has loaded.
     * Reached by [url] itself or by any other page than [fromUrl] (a redirect).
     */
    data class Pick(val url: String, val fromUrl: String?) : PageRequest {
        fun isReachedBy(pageUrl: String): Boolean =
            pageOf(pageUrl) == pageOf(url) || fromUrl == null || pageOf(pageUrl) != pageOf(fromUrl)
    }
}

/** The page part of [url]: fragments do not make another page. */
fun pageOf(url: String): String = url.substringBefore('#')
