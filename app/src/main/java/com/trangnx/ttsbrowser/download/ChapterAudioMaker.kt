package com.trangnx.ttsbrowser.download

import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.text.SentenceSegmenter
import com.trangnx.ttsbrowser.tts.stream.AudioDiskStore
import com.trangnx.ttsbrowser.tts.stream.AudioKey
import com.trangnx.ttsbrowser.tts.stream.NetworkVoice
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Makes the audio of every sentence of a downloaded chapter ahead with [choice], synthesized by [voice],
 * so the chapter plays from [store] without the network. Sentences are cut exactly as the reader cuts them.
 */
class ChapterAudioMaker(
    val choice: DownloadVoice,
    private val voice: NetworkVoice,
    private val store: AudioDiskStore,
    private val segmenter: SentenceSegmenter = SentenceSegmenter(),
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * Throws when a sentence cannot be synthesized or stored; the sentences made before stay stored.
     * [onProgress] gets (sentences with audio, all sentences) after each sentence, on the caller's dispatcher.
     */
    suspend fun make(bookId: Long, chapter: Chapter, onProgress: (Int, Int) -> Unit = { _, _ -> }) {
        val keys = segmenter.segment(chapter.paragraphs).map { voice.key(it.text, choice.rate, choice.pitch) }.distinct()
        var done = 0
        onProgress(done, keys.size)
        // As many requests at once as the player prefetches: what the voice's server is known to take.
        keys.chunked(voice.config.prefetchCount).forEach { batch ->
            coroutineScope {
                batch.map { key ->
                    async {
                        makeOne(bookId, chapter.url, key)
                        onProgress(++done, keys.size)
                    }
                }.awaitAll()
            }
        }
    }

    private suspend fun makeOne(bookId: Long, chapterUrl: String, key: AudioKey) {
        if (withContext(io) { store.contains(key) }) {
            withContext(io) { store.claim(bookId, chapterUrl, key) }
            return
        }
        val audio = voice.synthesizer.synthesize(key.text, key.rate, key.pitch)
        withContext(io) { store.put(bookId, chapterUrl, key, audio) }
    }
}
