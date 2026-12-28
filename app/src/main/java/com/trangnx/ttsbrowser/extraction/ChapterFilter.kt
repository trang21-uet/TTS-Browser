package com.trangnx.ttsbrowser.extraction

import android.database.SQLException
import com.trangnx.ttsbrowser.data.repo.ContentRuleRepository
import com.trangnx.ttsbrowser.text.SentenceSegmenter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Hides what the user's rules say in loaded chapters. Off the main thread: a regular expression can be slow. */
class ChapterFilter(
    private val rules: ContentRuleRepository,
    private val segmenter: SentenceSegmenter = SentenceSegmenter(),
) {
    suspend fun apply(result: ExtractionResult): ExtractionResult =
        if (result is ExtractionResult.Success) apply(result) else result

    suspend fun apply(result: ExtractionResult.Success): ExtractionResult.Success =
        apply(result.chapter, rulesFor(result.chapter.url)).let { chapter ->
            if (chapter == result.chapter) result else result.copy(chapter = chapter, sentences = sentencesOf(chapter))
        }

    /** [chapter] with only the paragraphs to read aloud and show left visible. */
    suspend fun apply(chapter: Chapter): Chapter = apply(chapter, rulesFor(chapter.url))

    suspend fun apply(chapter: Chapter, rules: ContentRules): Chapter =
        withContext(Dispatchers.Default) { ContentFilter.apply(chapter, rules) }

    suspend fun sentencesOf(chapter: Chapter) = withContext(Dispatchers.Default) { segmenter.segment(chapter) }

    fun observe(url: String): Flow<ContentRules> = rules.observe(url)

    private suspend fun rulesFor(url: String): ContentRules = try {
        rules.rulesFor(url)
    } catch (_: SQLException) {
        ContentRules() // A broken rule lookup must not block reading.
    }
}

/** [loader] with the user's rules applied to every chapter. */
class FilteringChapterLoader(private val loader: ChapterLoader, private val filter: ChapterFilter) : ChapterLoader {
    override suspend fun load(url: String): ExtractionResult = filter.apply(loader.load(url))
}
