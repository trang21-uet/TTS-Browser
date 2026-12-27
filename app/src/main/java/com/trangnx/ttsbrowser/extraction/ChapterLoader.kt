package com.trangnx.ttsbrowser.extraction

import android.database.SQLException
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.text.SentenceSegmenter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Loads the chapter at a URL without the browser tab. */
fun interface ChapterLoader {
    suspend fun load(url: String): ExtractionResult
}

/**
 * A downloaded chapter if there is one, right away and without network, otherwise [online]. A storage
 * error falls back to [online] too: reading must not depend on the download store. The page of a downloaded
 * chapter without a next link is checked in [scope], in case newer chapters were published; a link found
 * goes to the store ([OfflineChapterRepository.nextUrl]). Main thread only.
 */
class OfflineFirstChapterLoader(
    private val offline: OfflineChapterRepository,
    private val online: ChapterLoader,
    private val scope: CoroutineScope,
    private val segmenter: SentenceSegmenter = SentenceSegmenter(),
) : ChapterLoader {
    private val checking = mutableSetOf<String>()

    override suspend fun load(url: String): ExtractionResult {
        val chapter = try {
            offline.find(url)
        } catch (_: SQLException) {
            null
        }
        if (chapter == null) return online.load(url)
        if (chapter.nextUrl == null) checkNextLink(chapter.url)
        return ExtractionResult.Success(chapter, segmenter.segment(chapter.paragraphs), selectorMissed = false)
    }

    private fun checkNextLink(url: String) {
        if (!checking.add(url)) return
        scope.launch {
            try {
                val fresh = online.load(url)
                if (fresh is ExtractionResult.Success) offline.updateNextLink(url, fresh.chapter)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No network or a storage failure: the page is checked again next time.
            } finally {
                checking.remove(url)
            }
        }
    }
}
