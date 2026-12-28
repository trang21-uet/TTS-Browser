package com.trangnx.ttsbrowser.extraction

import com.trangnx.ttsbrowser.data.repo.StoryEditionRepository

/** [missing]: the chapter is not published in the edition asked for, another one was loaded. */
data class EditionResult(val result: ExtractionResult, val missing: Boolean = false)

/**
 * Loads the chapter at [url] in the edition at [path] (null: as linked). When the site does not have it in
 * that edition, the linked one is loaded instead. A page that failed for another reason (no network) is a
 * failure, unless the linked one [hasCopy] on the device.
 */
suspend fun ChapterLoader.loadInEdition(url: String, path: String?, hasCopy: suspend (String) -> Boolean): EditionResult {
    val wanted = path?.let { StoryAddress.inEdition(url, it) }
    if (wanted == null || wanted == url) return EditionResult(load(url))
    when (val result = load(wanted)) {
        is ExtractionResult.Success -> {
            val asked = StoryAddress.of(wanted)
            val got = StoryAddress.of(result.chapter.url)
            // Sites answer for a missing edition with another one of the same chapter, or with some other page.
            if (asked != null && got != null && got.isSameChapter(asked)) {
                return EditionResult(result, missing = got.storyPath != asked.storyPath)
            }
        }
        is ExtractionResult.Failure -> when (result.reason) {
            ExtractionResult.Reason.NoContent, ExtractionResult.Reason.TooShort -> Unit
            else -> if (!hasCopy(url)) return EditionResult(result)
        }
    }
    return EditionResult(load(url), missing = true)
}

/**
 * Moves between chapters inside the edition being read: sites link the next chapter to their default edition.
 * [onMissing] once when a story's next chapters are not published in it, until one is again. Main thread only.
 */
class EditionLoader(
    private val loader: ChapterLoader,
    private val editions: StoryEditionRepository,
    private val hasCopy: suspend (String) -> Boolean,
    private val onMissing: () -> Unit,
) {
    private val reported = mutableSetOf<String>()

    /** The chapter [from] links to with [url]. */
    suspend fun loadAdjacent(from: Chapter, url: String): ExtractionResult {
        val path = editions.currentFor(from.url)
        val loaded = loader.loadInEdition(url, path, hasCopy)
        val chapter = (loaded.result as? ExtractionResult.Success)?.chapter ?: return loaded.result
        editions.note(chapter)
        val story = StoryAddress.of(from.url)?.storyKey ?: return loaded.result
        if (loaded.missing && path != null) {
            // Keeps asking for this edition from the chapter standing in for it.
            editions.choose(from.url, path)
            if (reported.add(story)) onMissing()
        } else {
            reported.remove(story)
        }
        return loaded.result
    }

    /** [chapter] in the edition at [path], which is read from then on; fails when it is not published in it. */
    suspend fun switch(chapter: Chapter, path: String): ExtractionResult {
        val url = StoryAddress.inEdition(chapter.url, path) ?: return MISSING
        val result = loader.load(url)
        if (result is ExtractionResult.Success) {
            if (StoryAddress.of(result.chapter.url)?.storyPath != path) return MISSING
            editions.note(result.chapter)
            editions.choose(chapter.url, path)
            return result
        }
        val reason = (result as ExtractionResult.Failure).reason
        return if (reason == ExtractionResult.Reason.NoContent || reason == ExtractionResult.Reason.TooShort) MISSING else result
    }

    private companion object {
        val MISSING = ExtractionResult.Failure(ExtractionResult.Reason.EditionMissing)
    }
}
