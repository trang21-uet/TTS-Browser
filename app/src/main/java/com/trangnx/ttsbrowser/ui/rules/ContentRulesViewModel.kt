package com.trangnx.ttsbrowser.ui.rules

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trangnx.ttsbrowser.TtsBrowserApp
import com.trangnx.ttsbrowser.data.repo.BookDownloads
import com.trangnx.ttsbrowser.data.repo.ContentRuleRepository
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.data.settings.SettingsRepository
import com.trangnx.ttsbrowser.download.ChapterAudioMaker
import com.trangnx.ttsbrowser.download.ChapterDownloader
import com.trangnx.ttsbrowser.download.DownloadVoice
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ContentRule
import com.trangnx.ttsbrowser.extraction.ContentRules
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.extraction.HeadlessPageLoader
import com.trangnx.ttsbrowser.extraction.PageRules
import com.trangnx.ttsbrowser.extraction.RuleKind
import com.trangnx.ttsbrowser.extraction.RuleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What trying page rules on the open chapter gave. */
sealed interface PagePreview {
    data object Loading : PagePreview
    data class Read(val chapter: Chapter, val regionMissed: Boolean) : PagePreview
    data class Failed(val reason: ExtractionResult.Reason) : PagePreview
}

/** The rules for the open chapter's content, and reading downloaded chapters again after page rules changed. */
class ContentRulesViewModel(
    private val rules: ContentRuleRepository,
    private val offline: OfflineChapterRepository,
    private val downloader: ChapterDownloader,
    private val settings: SettingsRepository,
    private val pages: HeadlessPageLoader,
    private val audioMakerFor: suspend (DownloadVoice) -> ChapterAudioMaker?,
) : ViewModel() {
    fun rulesFor(url: String): Flow<ContentRules> = rules.observe(url).catch { if (it !is SQLException) throw it }

    /** [onSaved] gets the new rule, so it can be taken back. */
    fun save(
        url: String,
        scope: RuleScope,
        kind: RuleKind,
        value: String,
        replaces: ContentRule? = null,
        onSaved: (ContentRule) -> Unit = {},
    ) = store { rules.save(url, scope, kind, value, replaces)?.let(onSaved) }

    fun delete(url: String, rule: ContentRule) = store { rules.delete(url, rule) }

    fun setCleanEnds(url: String, on: Boolean) = store {
        if (on) {
            rules.rulesFor(url).all.filter { it.kind == RuleKind.KeepEnds }.forEach { rules.delete(url, it) }
        } else {
            rules.save(url, RuleScope.Story, RuleKind.KeepEnds, value = "")
        }
    }

    private fun store(change: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                change()
            } catch (_: SQLException) {
                // Storage failure: the list still shows the rules in force.
            }
        }
    }

    private val _preview = MutableStateFlow<PagePreview?>(null)
    val preview: StateFlow<PagePreview?> = _preview.asStateFlow()
    private var previewJob: Job? = null

    /** Reads the page at [url] as it would be with one more page rule, in place of [replaces]. */
    fun tryPageRule(url: String, kind: RuleKind, value: String, replaces: ContentRule?) {
        previewJob?.cancel()
        _preview.value = PagePreview.Loading
        previewJob = viewModelScope.launch {
            _preview.value = try {
                val current = ContentRules(rules.rulesFor(url).all.filter { it.id != replaces?.id }).page
                val tried = if (kind == RuleKind.Region) current.copy(region = value) else current.copy(excludes = current.excludes + value)
                when (val result = pages.load(url, tried)) {
                    is ExtractionResult.Success -> PagePreview.Read(result.chapter, result.selectorMissed)
                    is ExtractionResult.Failure -> PagePreview.Failed(result.reason)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                PagePreview.Failed(ExtractionResult.Reason.LoadFailed)
            }
        }
    }

    fun clearPreview() {
        previewJob?.cancel()
        _preview.value = null
    }

    private val _reloadOffer = MutableStateFlow<List<BookDownloads>>(emptyList())

    /** Downloaded chapters read with page rules that have changed since; empty: nothing to ask. */
    val reloadOffer: StateFlow<List<BookDownloads>> = _reloadOffer.asStateFlow()

    /** Page rules changed since the last call; if so, offers to read the downloaded chapters again. */
    fun finishPageChanges(): Boolean {
        val scopes = rules.takePageChanges()
        if (scopes.isEmpty()) return false
        store { _reloadOffer.value = offline.chaptersIn(scopes) }
        return true
    }

    /** Queues the offered chapters; new sentences get audio in the voice playback uses now. */
    fun acceptReload() {
        for (book in _reloadOffer.value) {
            downloader.reload(book.bookId, book.bookTitle, book.chapters.map { it.chapter.url }) {
                DownloadVoice.from(settings.speechSettings.first())?.let { audioMakerFor(it) }
            }
        }
        declineReload()
    }

    fun declineReload() {
        _reloadOffer.value = emptyList()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TtsBrowserApp).container
                ContentRulesViewModel(
                    container.contentRuleRepository,
                    container.offlineChapterRepository,
                    container.chapterDownloader,
                    container.settingsRepository,
                    container.headlessPageLoader,
                    container::chapterAudioMaker,
                )
            }
        }
    }
}
