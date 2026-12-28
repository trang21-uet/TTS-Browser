package com.trangnx.ttsbrowser.download

import com.trangnx.ttsbrowser.extraction.ExtractionResult

sealed interface DownloadState {
    data object Idle : DownloadState

    /** [done] of [total] chapters are downloaded (or were already); [withAudio]: with their audio. */
    data class Running(
        val bookId: Long,
        val bookTitle: String,
        val done: Int,
        val total: Int,
        val withAudio: Boolean = false,
    ) : DownloadState

    /**
     * Ended with [done] chapters. [failure] null: all asked for, or the story had no more chapters
     * ([reachedEnd]); [cancelled]: stopped by the user; [audioFailed]: a chapter's audio could not be made
     * (its text is stored, but it does not count as downloaded).
     */
    data class Finished(
        val bookId: Long,
        val bookTitle: String,
        val done: Int,
        val reachedEnd: Boolean,
        val cancelled: Boolean = false,
        val failure: ExtractionResult.Reason? = null,
        val audioFailed: Boolean = false,
    ) : DownloadState
}

/** What asking for a download did: it runs now, waits for the running one, or was not possible. */
enum class DownloadStartResult { Started, Queued, Rejected }
