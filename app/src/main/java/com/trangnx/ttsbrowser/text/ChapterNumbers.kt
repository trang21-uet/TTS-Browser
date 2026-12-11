package com.trangnx.ttsbrowser.text

/** Chapter numbers read from chapter titles ("Chương 476: …") and URLs (".../chuong-476/"). */
object ChapterNumbers {
    private val IN_TITLE = Regex("""(?:ch(?:ươ|uo)ng|chapter|chap|ch\.)\s*(\d{1,5})""", RegexOption.IGNORE_CASE)
    private val IN_URL = Regex("""(?:chuong|chapter|chap)[-_/]?(\d{1,5})(?!\d)""", RegexOption.IGNORE_CASE)

    /** The chapter's number, from its title first, then its URL; null when neither names one. */
    fun of(title: String, url: String): Int? =
        IN_TITLE.find(title)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }
            ?: IN_URL.find(url)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }

    /**
     * The story's chapter count from the highest chapter number listed on the page ([listedMax], 0 if
     * none). A list that stops before the chapter being read is a "latest chapters" teaser or a partial
     * dropdown, not the whole story, so it is ignored.
     */
    fun total(listedMax: Int, title: String, url: String): Int? {
        if (listedMax <= 0) return null
        val current = of(title, url) ?: return null
        return listedMax.takeIf { it >= current }
    }
}
