package com.trangnx.ttsbrowser.extraction

import com.trangnx.ttsbrowser.text.Sentence
import com.trangnx.ttsbrowser.text.SentenceSegmenter

/** Where the chapter text came from. */
enum class ContentSource { Readability, Selector }

/**
 * A cleaned chapter extracted from a page. When [startsWithTitle] is set, `paragraphs[0]` is [title],
 * so the title is read aloud like the rest of the text.
 */
data class Chapter(
    val url: String,
    val title: String,
    val paragraphs: List<String>,
    val prevUrl: String?,
    val nextUrl: String?,
    val source: ContentSource,
    /** The page's `og:title` / `<title>`: usually also names the story and the site, see `BookTitleSuggester`. */
    val pageTitle: String = "",
    /** The page's `og:image` (absolute http(s) URL, or empty): the default cover of a saved story. */
    val coverUrl: String = "",
    val startsWithTitle: Boolean = false,
    /** The story's chapter count when the page lists its chapters; null: unknown. */
    val totalChapters: Int? = null,
    /** The editions the page offers this chapter in, its own included; empty: only one, or not known. */
    val editions: List<Edition> = emptyList(),
    /** Indices in [paragraphs] the user's rules hide ([ContentFilter]): kept, but neither shown nor read aloud. */
    val hidden: Set<Int> = emptySet(),
) {
    /** Length of the story text, without the title paragraph. */
    val length: Int get() = paragraphs.drop(if (startsWithTitle) 1 else 0).sumOf { it.length }
}

/** Sentences of what is shown of [chapter]; positions count its hidden paragraphs too, so they outlive a rule. */
fun SentenceSegmenter.segment(chapter: Chapter): List<Sentence> = segment(chapter.paragraphs, chapter.hidden)
