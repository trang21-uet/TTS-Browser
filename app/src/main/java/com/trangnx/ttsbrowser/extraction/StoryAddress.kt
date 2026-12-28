package com.trangnx.ttsbrowser.extraction

import com.trangnx.ttsbrowser.data.repo.hostOf

/** A version of a story on its site (hand translated, machine translated…): the part of its URLs before the chapter. */
data class Edition(val path: String, val label: String)

/**
 * A chapter URL taken apart: `https://site.vn` + [storyPath] `/doc-truyen/ai/ten-truyen/` + [chapterPart] `chuong-5`.
 * Sites that offer a story in several editions give each its own [storyPath], one path segment apart
 * (`/doc-truyen/ten-truyen/`, `/doc-truyen/ai/ten-truyen/`), with the same chapter part.
 */
class StoryAddress private constructor(
    private val origin: String,
    val storyPath: String,
    private val chapterPart: String,
    private val query: String,
    val number: Int,
    /** The story on its site, whatever the edition: `site.vn/ten-truyen`. */
    val storyKey: String,
    private val parents: List<String>,
) {
    /** The chapter whatever its edition; keeps the whole chapter part, as `chuong-5-2` is not `chuong-5`. */
    val chapterKey: String = "$storyKey/${chapterPart.trimEnd('/').lowercase()}"

    /** The same chapter in the same or another edition. */
    fun isSameChapter(other: StoryAddress): Boolean = storyKey == other.storyKey && number == other.number

    private fun isEditionOf(other: StoryAddress): Boolean = chapterKey == other.chapterKey && differByOne(parents, other.parents)

    companion object {
        private val urlParts = Regex("^(https?://[^/?#]+)([^?#]*)(\\?[^#]*)?", RegexOption.IGNORE_CASE)
        /** Path segments that introduce a chapter, not a story: `/truyen/ten-truyen/chap/7310525-chuong-1`. */
        private val chapterWords = setOf("chap", "chapter", "chapters", "chuong", "doc")
        private const val MAX_LABEL = 40

        /** Null when [url] does not name a chapter by number inside a story. */
        fun of(url: String): StoryAddress? {
            val parts = urlParts.find(url.trim()) ?: return null
            val host = hostOf(url) ?: return null
            val path = parts.groupValues[2]
            val match = ChapterLinkFinder.chapterNumber.findAll(path).lastOrNull() ?: return null
            val number = match.groupValues[1].toIntOrNull() ?: return null
            val cut = path.lastIndexOf('/', match.range.first) + 1
            val folders = path.substring(0, cut).split('/').filter { it.isNotEmpty() }.map { it.lowercase() }
            // "/ten-truyen-chuong-5" names the story in the chapter's own segment.
            val inline = path.substring(cut, maxOf(cut, match.range.first)).trim('-', '_', '.').lowercase()
            val named = inline.any { it.isLetter() }
            val storyFolders = if (named) folders else folders.dropLastWhile { it in chapterWords }
            val slug = if (named) inline else storyFolders.lastOrNull() ?: return null
            return StoryAddress(
                origin = parts.groupValues[1],
                storyPath = path.substring(0, cut),
                chapterPart = path.substring(cut),
                query = parts.groupValues[3],
                number = number,
                storyKey = "$host/$slug",
                parents = if (named) folders else folders.dropLast(folders.size - storyFolders.size + 1),
            )
        }

        /** [url]'s chapter in the edition at [storyPath]; null when that is not the same story. */
        fun inEdition(url: String, storyPath: String): String? {
            val address = of(url) ?: return null
            if (address.storyPath == storyPath) return url
            val moved = address.origin + storyPath + address.chapterPart + address.query
            return moved.takeIf { of(it)?.storyKey == address.storyKey }
        }

        /** What tells chapters apart whatever the edition; the URL itself when it names no chapter number. */
        fun chapterKeyOf(url: String): String = of(url)?.chapterKey ?: url

        /**
         * The editions the page at [pageUrl] links to for its own chapter, its own included; empty when there
         * is only one. A label is the link's text: links that name a chapter number are the chapter list.
         */
        fun editionsOn(pageUrl: String, anchors: List<LinkCandidate>): List<Edition> {
            val page = of(pageUrl) ?: return emptyList()
            val labels = LinkedHashMap<String, String>()
            for (anchor in anchors) {
                val address = of(anchor.href) ?: continue
                if (address.storyPath != page.storyPath && !address.isEditionOf(page)) continue
                if (address.chapterKey != page.chapterKey) continue
                val text = anchor.text.ifBlank { anchor.label }.trim().takeIf { t -> t.isNotEmpty() && t.none(Char::isDigit) }
                if (labels[address.storyPath].isNullOrEmpty()) labels[address.storyPath] = text.orEmpty().take(MAX_LABEL)
            }
            labels.putIfAbsent(page.storyPath, "")
            if (labels.size < 2) return emptyList()
            return labels.map { (path, label) -> Edition(path, label.ifEmpty { path.trim('/') }) }
        }

        /** One segment added, removed or replaced. */
        private fun differByOne(a: List<String>, b: List<String>): Boolean {
            val (short, long) = if (a.size <= b.size) a to b else b to a
            return when (long.size - short.size) {
                0 -> short.indices.count { short[it] != long[it] } == 1
                1 -> long.indices.any { skipped -> long.filterIndexed { i, _ -> i != skipped } == short }
                else -> false
            }
        }
    }
}
