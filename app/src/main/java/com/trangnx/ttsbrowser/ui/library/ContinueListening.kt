package com.trangnx.ttsbrowser.ui.library

import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.text.ChapterNumbers

/**
 * What the "Nghe tiếp" card shows for the story read last: the chapter's number (null when its title and
 * URL name none), the chapter's name without the "Chương 476:" prefix (may be blank), the sentence the
 * reader stopped at counted from 1, and the story's chapter count when it is known and not below the number.
 */
data class ContinueListening(
    val item: BookWithProgress,
    val chapterNumber: Int?,
    val chapterName: String,
    val sentenceNumber: Int,
    val totalChapters: Int?,
)

/** The story read most recently: [books] come newest first, so the first one with a saved position. */
fun continueListeningOf(books: List<BookWithProgress>): ContinueListening? {
    val item = books.firstOrNull { it.progress != null } ?: return null
    val progress = item.progress ?: return null
    val number = ChapterNumbers.of(progress.chapterTitle, progress.chapterUrl)
    return ContinueListening(
        item = item,
        chapterNumber = number,
        chapterName = if (number != null) withoutChapterPrefix(progress.chapterTitle) else progress.chapterTitle.trim(),
        sentenceNumber = progress.sentenceIndex.coerceAtLeast(0) + 1,
        totalChapters = item.book.totalChapters?.takeIf { number != null && it >= number },
    )
}

/** "Chương 476: Đêm mưa" → "Đêm mưa"; a title without the prefix is returned trimmed. */
internal fun withoutChapterPrefix(title: String): String = CHAPTER_PREFIX.replaceFirst(title, "").trim()

private val CHAPTER_PREFIX = Regex("""^\s*(?:ch(?:ươ|uo)ng|chapter|chap|ch\.)\s*\d{1,5}\s*[:.\-–—]?\s*""", RegexOption.IGNORE_CASE)
