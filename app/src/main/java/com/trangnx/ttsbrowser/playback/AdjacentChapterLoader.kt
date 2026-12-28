package com.trangnx.ttsbrowser.playback

import android.database.SQLException
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.extraction.EditionLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Previous/next chapter without the browser tab (notification, lock screen, headset): loads the
 * loaded chapter's `prevUrl` / `nextUrl` with [loader] and reads it from the start.
 * One at a time. Main thread only.
 */
class AdjacentChapterLoader(
    private val scope: CoroutineScope,
    private val loader: EditionLoader,
    private val offline: OfflineChapterRepository,
    private val playback: PlaybackConnection,
) {
    private var job: Job? = null

    /** [onFailure] gets why it failed; null: the chapter has no previous chapter. */
    fun openPrevious(onFailure: (ExtractionResult.Reason?) -> Unit) = open({ it.prevUrl }, onFailure)

    /** [onFailure] gets why it failed; null: the chapter has no next chapter. */
    fun openNext(onFailure: (ExtractionResult.Reason?) -> Unit) =
        open({ it.nextUrl ?: storedNextUrl(it) }, onFailure)

    /** A downloaded chapter may have gained its next link after it was loaded into the player. */
    private suspend fun storedNextUrl(chapter: Chapter): String? = try {
        offline.nextUrl(chapter.url).first()
    } catch (_: SQLException) {
        null
    }

    private fun open(target: suspend (Chapter) -> String?, onFailure: (ExtractionResult.Reason?) -> Unit) {
        if (job?.isActive == true) return
        val from = playback.loaded.value?.chapter
        if (from == null) {
            onFailure(null)
            return
        }
        job = scope.launch {
            val url = target(from)
            if (url == null) {
                onFailure(null)
                return@launch
            }
            val result = try {
                loader.loadAdjacent(from, url)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ExtractionResult.Failure(ExtractionResult.Reason.LoadFailed)
            }
            when (result) {
                is ExtractionResult.Failure -> onFailure(result.reason)
                is ExtractionResult.Success -> {
                    // Something else was loaded meanwhile (the user went on by themselves): leave it.
                    if (playback.loaded.value?.chapter?.url != from.url) return@launch
                    playback.load(LoadedChapter(result.chapter, result.sentences))
                    playback.playFrom(0)
                }
            }
        }
    }
}
