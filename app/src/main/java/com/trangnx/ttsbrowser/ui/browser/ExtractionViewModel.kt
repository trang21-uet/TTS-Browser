package com.trangnx.ttsbrowser.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trangnx.ttsbrowser.TtsBrowserApp
import com.trangnx.ttsbrowser.data.repo.ContentRuleRepository
import com.trangnx.ttsbrowser.extraction.ChapterFilter
import com.trangnx.ttsbrowser.extraction.ElementPicker
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.extraction.PageScriptRunner
import com.trangnx.ttsbrowser.extraction.PickerStatus
import com.trangnx.ttsbrowser.extraction.ReadabilityExtractor
import com.trangnx.ttsbrowser.extraction.RuleKind
import com.trangnx.ttsbrowser.extraction.RuleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * "Đọc" flow on the browser page: extraction, and picking by hand what to take and what to leave out.
 * A successful extraction asks for the reader ([openReader]); it does not touch the player.
 * Calls take a [PageScriptRunner] bound to the WebView, which stays in the UI layer.
 * Activity-scoped: the reader sends [PageRequest]s that run when the browser is shown again.
 */
class ExtractionViewModel(
    private val extractor: ReadabilityExtractor,
    private val picker: ElementPicker,
    private val contentRules: ContentRuleRepository,
    private val filter: ChapterFilter,
) : ViewModel() {

    private val _state = MutableStateFlow<ExtractionUiState>(ExtractionUiState.Idle)
    val state: StateFlow<ExtractionUiState> = _state.asStateFlow()

    private val _pageResult = MutableStateFlow<ExtractionResult.Success?>(null)
    /** Last successful extraction of the page the browser shows; cleared when the page changes. */
    val pageResult: StateFlow<ExtractionResult.Success?> = _pageResult.asStateFlow()

    private val pending = PendingPageRequest()
    val request: StateFlow<PageRequest?> = pending.value

    private val readerRequests = Channel<ExtractionResult.Success>(Channel.CONFLATED)
    /** Emits each successful extraction; collected for the whole Activity, so never stale. */
    val openReader: Flow<ExtractionResult.Success> = readerRequests.receiveAsFlow()

    private var job: Job? = null
    private var pageUrl: String? = null

    fun extract(runner: PageScriptRunner, url: String) {
        pending.set(null)
        launch { runExtraction(runner, url) }
    }

    /** Sets (or with null, drops: the user navigates themselves) the reader's request for the page. */
    fun request(request: PageRequest?) = pending.set(request)

    /** Runs the pending [request] on the page at [url] once it has loaded. */
    fun handleRequest(runner: PageScriptRunner, url: String, isLoading: Boolean) {
        when (val request = pending.value.value) {
            null -> return
            is PageRequest.Pick -> {
                if (isLoading || !request.isReachedBy(url)) return
                startPicking(runner, url)
            }
        }
        pending.set(null)
    }

    fun dismiss() {
        job?.cancel()
        _state.value = ExtractionUiState.Idle
    }

    /** Blocks of the page at [url] left out already are marked. */
    fun startPicking(runner: PageScriptRunner, url: String) = launch {
        picker.start(runner)
        picker.showExcluded(runner, contentRules.rulesFor(url).page.excludes)
        _state.value = ExtractionUiState.Picking()
    }

    /**
     * One poll of the page picker; the UI calls it in a sequential loop while picking (the page reports
     * taps only when asked). A picker that vanished (reload, new document) ends picking.
     */
    suspend fun pollPick(runner: PageScriptRunner) {
        val current = _state.value as? ExtractionUiState.Picking ?: return
        if (job?.isActive == true) return // expand/confirm in flight owns the state
        val status = try {
            withTimeoutOrNull(PICK_POLL_TIMEOUT_MS) { picker.status(runner) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return
        if (_state.value != current || job?.isActive == true) return
        _state.value = when (status) {
            PickerStatus.Gone -> ExtractionUiState.Idle
            is PickerStatus.Active ->
                if (status.picked == current.picked) current else current.copy(picked = status.picked, error = null)
        }
    }

    fun expandPick(runner: PageScriptRunner) = launch {
        val status = picker.expand(runner)
        updatePicking { (status as? PickerStatus.Active)?.let { active -> it.copy(picked = active.picked, error = null) } }
    }

    fun setPickScope(scope: RuleScope) = updatePicking { it.copy(scope = scope) }

    /** Changes the picking state; null from [change]: picking is over. */
    private fun updatePicking(change: (ExtractionUiState.Picking) -> ExtractionUiState.Picking?) {
        val picking = _state.value as? ExtractionUiState.Picking ?: return
        _state.value = change(picking) ?: ExtractionUiState.Idle
    }

    fun confirmPick(runner: PageScriptRunner, url: String) = launch {
        val picking = _state.value as? ExtractionUiState.Picking ?: return@launch
        val selector = picker.selector(runner)
        val error = when {
            selector == null -> PickError.NoSelector
            contentRules.save(url, picking.scope, RuleKind.Region, selector) == null -> PickError.CannotSave
            else -> null
        }
        if (error != null) updatePicking { it.copy(error = error) } else finishPick(runner, url)
    }

    /** Leaves the picked block out of the page's chapters; picking goes on. */
    fun excludePick(runner: PageScriptRunner, url: String) = launch {
        val picking = _state.value as? ExtractionUiState.Picking ?: return@launch
        val selector = picker.exclude(runner)
        val error = when {
            selector == null -> PickError.NothingDistinct
            contentRules.save(url, picking.scope, RuleKind.Exclude, selector) == null -> PickError.CannotSave
            else -> null
        }
        updatePicking { if (error != null) it.copy(error = error) else it.copy(picked = null, error = null, excluded = it.excluded + 1) }
    }

    /** Ends picking and reads the page with what was chosen. */
    fun finishPicking(runner: PageScriptRunner, url: String) = launch { finishPick(runner, url) }

    private suspend fun finishPick(runner: PageScriptRunner, url: String) {
        picker.stop(runner)
        runExtraction(runner, url)
    }

    fun cancelPick(runner: PageScriptRunner) = launch {
        picker.stop(runner)
        _state.value = ExtractionUiState.Idle
    }

    /**
     * Navigating away drops whatever belongs to the old page: a running extraction, its result
     * or error, requests for it, and the picker (stopped too, in case the page changed URL without
     * a new document). A request on its way to its page is kept (see [PendingPageRequest]).
     */
    fun onPageUrlChanged(runner: PageScriptRunner, url: String) {
        val page = pageOf(url)
        if (page == pageUrl) return
        val previous = pageUrl
        pageUrl = page
        _pageResult.value = null
        pending.onPageChanged(previous, page)
        if (previous == null || _state.value == ExtractionUiState.Idle) return
        val wasPicking = _state.value is ExtractionUiState.Picking
        job?.cancel()
        _state.value = ExtractionUiState.Idle
        if (wasPicking) viewModelScope.launch { picker.stopQuietly(runner) }
    }

    private suspend fun runExtraction(runner: PageScriptRunner, url: String) {
        _state.value = ExtractionUiState.Extracting
        _state.value = when (val result = filter.apply(extractor.extract(runner, url))) {
            is ExtractionResult.Success -> {
                _pageResult.value = result
                readerRequests.trySend(result)
                ExtractionUiState.Idle
            }
            is ExtractionResult.Failure -> ExtractionUiState.Failed(result.reason)
        }
    }

    /** Runs one action at a time; a new action cancels the running one. Errors end in [ExtractionUiState.Failed]. */
    private fun launch(block: suspend () -> Unit) {
        job?.cancel()
        job = viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = ExtractionUiState.Failed(ExtractionResult.Reason.ScriptError)
            }
        }
    }

    companion object {
        private const val PICK_POLL_TIMEOUT_MS = 2_000L

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TtsBrowserApp).container
                ExtractionViewModel(container.readabilityExtractor, container.elementPicker, container.contentRuleRepository, container.chapterFilter)
            }
        }
    }
}
