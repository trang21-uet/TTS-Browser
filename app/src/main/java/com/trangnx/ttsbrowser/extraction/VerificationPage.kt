package com.trangnx.ttsbrowser.extraction

/**
 * Recognizes the "are you human" pages sites show instead of a chapter after many page loads. The app never
 * answers them: it stops and lets the user do it in the browser tab.
 */
object VerificationPage {
    private val pathWords = Regex("verify|captcha|challenge|xac-minh|xac-thuc", RegexOption.IGNORE_CASE)
    private val titles = Regex("^(just a moment|attention required! \\| cloudflare|(xin )?chờ một chút)[ .…]*$", RegexOption.IGNORE_CASE)

    /** The page asked for as [requested] ended at [landed], which is a check. */
    fun isRedirect(requested: String, landed: String): Boolean {
        if (landed.substringBefore('#') == requested.substringBefore('#')) return false
        val path = landed.substringAfter("://").substringBefore('?').substringBefore('#').substringAfter('/', "")
        return pathWords.containsMatchIn(path) && !pathWords.containsMatchIn(requested)
    }

    /** Cloudflare's check, shown at the chapter's own URL. Whole titles only: a chapter may be called something alike. */
    fun isTitle(title: String): Boolean = titles.containsMatchIn(title.trim())

    /** [text] is what a page shows while a check covers the chapter: little text, with a line that names the check. */
    fun isText(text: String): Boolean =
        text.length <= MAX_TEXT && text.lineSequence().any { line -> line.length <= MAX_LINE && lines.containsMatchIn(line) }

    private val lines = Regex(
        "xác thực bảo mật|kiểm tra bảo mật|xác minh (bạn là )?(con )?người|verify(ing)? (that )?you are (a )?human|checking your browser",
        RegexOption.IGNORE_CASE,
    )
    private const val MAX_TEXT = 3_000
    private const val MAX_LINE = 80
}
