package com.trangnx.ttsbrowser.extraction

import com.trangnx.ttsbrowser.data.repo.ContentRuleRepository
import com.trangnx.ttsbrowser.text.ChapterNumbers
import com.trangnx.ttsbrowser.text.Sentence
import com.trangnx.ttsbrowser.text.SentenceSegmenter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

sealed interface ExtractionResult {
    /** [selectorMissed]: the region picked for the page was not on it, Readability was used instead. */
    data class Success(val chapter: Chapter, val sentences: List<Sentence>, val selectorMissed: Boolean) : ExtractionResult

    /** [checkUrl]: the page to open for the human check ([Reason.NeedsVerification]). */
    data class Failure(val reason: Reason, val detail: String? = null, val checkUrl: String? = null) : ExtractionResult

    /** [LoadFailed]: the page itself did not load (headless loading only). */
    enum class Reason {
        NoContent, TooShort, ScriptError, LoadFailed,

        /** The site shows a human check instead of the page; only the user can pass it, in the browser tab. */
        NeedsVerification,

        /** The chapter is not published in the edition the user asked for. */
        EditionMissing,
    }
}

/**
 * Extracts the current page of a WebView into a [Chapter]: the region the user picked if any, otherwise
 * Readability.js, both without the blocks the user excluded; then cleans the text, finds chapter links and
 * splits sentences. Rules on the text itself are applied later, by [ChapterFilter].
 */
class ReadabilityExtractor(
    private val scripts: ExtractionScripts,
    private val contentRules: ContentRuleRepository,
    private val segmenter: SentenceSegmenter = SentenceSegmenter(),
) {
    /** Readability.js + extract-page.js wrapped in an IIFE, built once; only the args differ per call. */
    @Volatile
    private var scriptPrefix: String? = null

    /** [rules] null: the saved ones for the page. */
    suspend fun extract(runner: PageScriptRunner, pageUrl: String, rules: PageRules? = null): ExtractionResult {
        val applied = rules ?: try {
            contentRules.rulesFor(pageUrl).page
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            PageRules() // A broken rule lookup should not block extraction.
        }
        val first = run(runner, applied) ?: return TIMEOUT
        val result = toResult(first, pageUrl)
        if (first.source == ContentSource.Selector && (result as? Failure)?.reason == ExtractionResult.Reason.TooShort) {
            // The saved region matched but is (nearly) empty on this page: let Readability try.
            val fallback = run(runner, applied.copy(region = null)) ?: return TIMEOUT
            return toResult(fallback.copy(selectorMissed = true), pageUrl)
        }
        return result
    }

    private suspend fun run(runner: PageScriptRunner, rules: PageRules): RawPage? {
        val args = JSONObject().put("selector", rules.region ?: JSONObject.NULL).put("exclude", JSONArray(rules.excludes))
        val script = "${scriptPrefix()}$args);"
        return try {
            JsResult.rawPage(withTimeout(TIMEOUT_MS) { runner.evaluate(script) })
        } catch (_: TimeoutCancellationException) {
            null
        }
    }

    private suspend fun scriptPrefix(): String = scriptPrefix ?: buildString {
        append("(function(args){\n")
        append(scripts.load(READABILITY_JS)).append('\n')
        append(scripts.load(EXTRACT_JS)).append('\n')
        append("return ttsExtractPage(args);\n})(")
    }.also { scriptPrefix = it }

    private fun toResult(raw: RawPage, pageUrl: String): ExtractionResult {
        if (VerificationPage.isTitle(raw.pageTitle) || VerificationPage.isText(raw.text)) {
            return Failure(ExtractionResult.Reason.NeedsVerification, checkUrl = pageUrl)
        }
        if (raw.error != null) return Failure(ExtractionResult.Reason.ScriptError, raw.error)
        if (!raw.ok) return Failure(ExtractionResult.Reason.NoContent)
        val chapter = toChapter(raw, pageUrl)
        if (chapter.length < MIN_CONTENT_LENGTH) return Failure(ExtractionResult.Reason.TooShort)
        return ExtractionResult.Success(chapter, segmenter.segment(chapter), raw.selectorMissed)
    }

    private fun toChapter(raw: RawPage, pageUrl: String): Chapter {
        val url = raw.url.ifBlank { pageUrl }
        val links = ChapterLinkFinder.find(url, raw.links)
        val title = TextCleaner.collapseSpaces(raw.title)
        val body = TextCleaner.paragraphs(raw.text, title)
        return Chapter(
            url = url,
            title = raw.title,
            paragraphs = if (title.isEmpty()) body else listOf(title) + body,
            startsWithTitle = title.isNotEmpty(),
            prevUrl = links.prevUrl,
            nextUrl = links.nextUrl,
            source = raw.source,
            pageTitle = raw.pageTitle,
            coverUrl = raw.coverUrl,
            totalChapters = ChapterNumbers.total(raw.maxChapterNumber, raw.title, url),
            editions = StoryAddress.editionsOn(url, raw.links.anchors),
        )
    }

    private companion object {
        const val READABILITY_JS = "Readability.js"
        const val EXTRACT_JS = "extract-page.js"
        const val MIN_CONTENT_LENGTH = 200
        const val TIMEOUT_MS = 10_000L
        val TIMEOUT = Failure(ExtractionResult.Reason.ScriptError, "timeout")
    }
}

private typealias Failure = ExtractionResult.Failure
