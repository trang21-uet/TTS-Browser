package com.trangnx.ttsbrowser.download

/** Where one chapter of a download is. */
enum class ChapterStep { LoadingPage, MakingAudio, Done, Failed }

/**
 * One chapter of a download. [title] is null until its page is read; [stored]: its text was downloaded
 * before and was not loaded again. [checkUrl]: the page to open when the site asked for a human check. [audioDone] of [audioTotal] sentences have audio (made or found stored).
 */
data class ChapterProgress(
    val url: String,
    val title: String? = null,
    val step: ChapterStep = ChapterStep.LoadingPage,
    val stored: Boolean = false,
    val checkUrl: String? = null,
    val audioDone: Int = 0,
    val audioTotal: Int = 0,
)

/**
 * One download in detail, chapter by chapter: waiting, running or ended. [voice] null: text only (or not
 * started yet). [result] null until it ends. It goes on from [fromUrl], in the edition at the path [edition]
 * (null: as linked), with the audio of the maker [audio] gives.
 */
data class DownloadRun(
    val bookId: Long,
    val bookTitle: String,
    val total: Int,
    val voice: DownloadVoice?,
    val chapters: List<ChapterProgress> = emptyList(),
    val result: DownloadState.Finished? = null,
    internal val fromUrl: String = "",
    internal val edition: String? = null,
    /** Chapters already downloaded whose pages are read again, by their own URLs; null: a download that follows the next links. */
    internal val reload: List<String>? = null,
    internal val audio: suspend () -> ChapterAudioMaker? = { null },
) {
    val running: Boolean get() = result == null

    /** It reads the pages of downloaded chapters again instead of adding chapters. */
    val reloads: Boolean get() = reload != null

    /** A story waits, or can be retried, at most once for each of the two. */
    internal fun isSameTask(other: DownloadRun) = bookId == other.bookId && reloads == other.reloads

    /** It ended on its own before all chapters were done (not stopped by the user). */
    val failed: Boolean get() = result != null && (result.failure != null || result.audioFailed)

    /** Replaces the last chapter (the one in progress) with [change] applied. */
    internal fun updateLast(change: (ChapterProgress) -> ChapterProgress) =
        copy(chapters = chapters.dropLast(1) + change(chapters.last()))
}
