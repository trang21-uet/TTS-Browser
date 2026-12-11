package com.trangnx.ttsbrowser.download

/** Where one chapter of a download is. */
enum class ChapterStep { LoadingPage, MakingAudio, Done, Failed }

/**
 * One chapter of a download. [title] is null until its page is read; [stored]: its text was downloaded
 * before and was not loaded again. [audioDone] of [audioTotal] sentences have audio (made or found stored).
 */
data class ChapterProgress(
    val url: String,
    val title: String? = null,
    val step: ChapterStep = ChapterStep.LoadingPage,
    val stored: Boolean = false,
    val audioDone: Int = 0,
    val audioTotal: Int = 0,
)

/**
 * The latest download in detail, chapter by chapter; kept after it ends until the next one starts.
 * [voice] null: text only. [result] null while it runs.
 */
data class DownloadRun(
    val bookId: Long,
    val bookTitle: String,
    val total: Int,
    val voice: DownloadVoice?,
    val chapters: List<ChapterProgress> = emptyList(),
    val result: DownloadState.Finished? = null,
) {
    val running: Boolean get() = result == null

    /** Replaces the last chapter (the one in progress) with [change] applied. */
    internal fun updateLast(change: (ChapterProgress) -> ChapterProgress) =
        copy(chapters = chapters.dropLast(1) + change(chapters.last()))
}
