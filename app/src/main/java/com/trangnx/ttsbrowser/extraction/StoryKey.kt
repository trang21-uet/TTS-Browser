package com.trangnx.ttsbrowser.extraction

import com.trangnx.ttsbrowser.data.repo.hostOf

/**
 * Names the story a chapter URL belongs to, the same for all its chapters: `site.vn/ten-truyen`. Unlike
 * [StoryAddress] it also takes URLs that do not say "chương" (`site.vn/ten-truyen/12`).
 */
object StoryKey {
    private val extension = Regex("\\.[a-z]{2,5}$")
    private val trailingNumber = Regex("[-_.]*\\d+$")

    /** Null when [url] is not an http(s) page. */
    fun of(url: String): String? {
        StoryAddress.of(url)?.let { return it.storyKey }
        val host = hostOf(url) ?: return null
        val path = url.trim().substringAfter("://").substringBefore('?').substringBefore('#').substringAfter('/', "")
        val folders = path.lowercase().split('/').filter { it.isNotEmpty() }
        val page = folders.lastOrNull() ?: return "$host/"
        val story = if (folders.size > 1) folders[folders.size - 2] else page.replace(extension, "").replace(trailingNumber, "")
        return "$host/${story.ifEmpty { page }}"
    }
}
