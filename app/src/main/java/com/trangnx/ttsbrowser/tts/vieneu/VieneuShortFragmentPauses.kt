package com.trangnx.ttsbrowser.tts.vieneu

import com.trangnx.ttsbrowser.text.SentenceSegmenter

/**
 * The text VieNeu reads for one sentence: the end mark of each short fragment becomes "...", so
 * "Ầm! Ầm! Ầm! Cánh cửa rung lên." is read "Ầm... Ầm... Ầm... Cánh cửa rung lên.". VieNeu's
 * normalizer turns "..." into a comma pause; with "!" it adds stray sounds, with no marks it rushes.
 * A sentence of a single fragment is left as it is.
 */
internal fun vieneuSpokenText(text: String): String {
    val fragments = text.trim().split(FRAGMENT_BOUNDARY)
    if (fragments.size < 2) return text
    return fragments.joinToString(" ") { fragment ->
        val words = fragment.split(WHITESPACE).count { word -> word.any { it.isLetterOrDigit() } }
        if (words in 1 until SentenceSegmenter.MIN_WORDS) END_MARK.replace(fragment, "...") else fragment
    }
}

/** Spaces after a sentence end mark, which may be followed by closing quotes or brackets. */
private val FRAGMENT_BOUNDARY = Regex("(?<=[.!?…][\"'”’»)\\]]{0,3})\\s+")

/** The fragment's last run of end marks, before any closing quotes or brackets. */
private val END_MARK = Regex("[.!?…]+(?=[\"'”’»)\\]]*$)")

private val WHITESPACE = Regex("\\s+")
