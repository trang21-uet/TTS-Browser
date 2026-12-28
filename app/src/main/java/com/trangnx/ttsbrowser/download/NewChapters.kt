package com.trangnx.ttsbrowser.download

import com.trangnx.ttsbrowser.extraction.StoryAddress

/** A chapter found by a scan: [link] is the URL it was reached by, [url] its own (they differ after a redirect). */
data class NewChapter(val link: String, val url: String, val title: String) {
    internal val keys: Set<String> = setOf(StoryAddress.chapterKeyOf(link), StoryAddress.chapterKeyOf(url))
}

/**
 * What a scan found after [fromUrl] (the chapter being read when the story was scanned): [chapters] in reading
 * order. [atLeast]: the scan stopped before the newest chapter, so there may be more.
 */
data class NewChapters(val fromUrl: String, val chapters: List<NewChapter>, val atLeast: Boolean = false) {

    /**
     * What is still new with reading at [readingUrl] and the chapters at [downloaded] stored: reading or
     * downloading a chapter, in any edition, makes it no longer new. Null when the scan says nothing about [readingUrl].
     */
    fun unseen(readingUrl: String, downloaded: Set<String>): UnseenChapters? {
        val reading = StoryAddress.chapterKeyOf(readingUrl)
        val stored = downloaded.mapTo(HashSet(), StoryAddress::chapterKeyOf)
        val read = chapters.indexOfFirst { reading in it.keys }
        if (read < 0 && reading != StoryAddress.chapterKeyOf(fromUrl)) return null
        val ahead = chapters.drop(read + 1)
        val isNew = { chapter: NewChapter -> chapter.keys.none { it in stored } }
        val first = ahead.indexOfFirst(isNew)
        return UnseenChapters(
            count = ahead.count(isNew),
            first = ahead.getOrNull(first),
            span = if (first < 0) 0 else ahead.size - first,
            atLeast = atLeast,
        )
    }
}

/**
 * A story's chapters neither read nor downloaded: [count] of them, starting with [first]. [span]: chapters from
 * [first] to the last one found, downloaded ones in between included (what a download has to walk through).
 */
data class UnseenChapters(val count: Int, val first: NewChapter?, val span: Int, val atLeast: Boolean) {
    /** The newest chapter is read or downloaded. */
    val upToDate: Boolean get() = count == 0 && !atLeast
}
