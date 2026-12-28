package com.trangnx.ttsbrowser.text

import java.text.BreakIterator
import java.util.Locale

/**
 * One TTS utterance. [start] is the char offset in the chapter text, i.e. the paragraphs
 * joined with [SentenceSegmenter.PARAGRAPH_SEPARATOR]; used to restore progress if segmentation changes.
 */
data class Sentence(val index: Int, val text: String, val paragraphIndex: Int, val start: Int)

/**
 * Splits paragraphs into sentences; sentences longer than [maxLength] are cut at `,;:` or spaces and
 * ones shorter than [MIN_WORDS] words are joined to a neighbour in the same paragraph.
 */
class SentenceSegmenter(
    private val locale: Locale = Locale.forLanguageTag("vi"),
    private val maxLength: Int = DEFAULT_MAX_LENGTH,
) {
    /** Paragraphs at the indices [hidden] give no sentences but still count in [Sentence.start]. */
    fun segment(paragraphs: List<String>, hidden: Set<Int> = emptySet()): List<Sentence> {
        val result = ArrayList<Sentence>()
        var base = 0
        // BreakIterator is stateful and not thread-safe: one instance per call.
        val iterator = BreakIterator.getSentenceInstance(locale)
        paragraphs.forEachIndexed { paragraphIndex, paragraph ->
            val textStart = base
            base += paragraph.length + PARAGRAPH_SEPARATOR.length
            if (paragraphIndex in hidden) return@forEachIndexed
            iterator.setText(paragraph)
            val ranges = ArrayList<Pair<Int, Int>>()
            var start = iterator.first()
            var end = iterator.next()
            while (end != BreakIterator.DONE) {
                splitLong(paragraph, start, end).filterTo(ranges) { (from, to) ->
                    (from until to).any { paragraph[it].isLetterOrDigit() }
                }
                start = end
                end = iterator.next()
            }
            for ((from, to) in mergeShort(paragraph, ranges)) {
                result += Sentence(result.size, paragraph.substring(from, to), paragraphIndex, textStart + from)
            }
        }
        return result
    }

    /**
     * Joins sentences of fewer than [MIN_WORDS] words ("Ầm! Ầm! Ầm!") to the next one, or the last
     * to the previous one: neural voices garble a lone syllable. Joined ranges stay within [maxLength].
     */
    private fun mergeShort(text: String, ranges: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
        val merged = ArrayList<Pair<Int, Int>>()
        var pending: Pair<Int, Int>? = null // short sentences waiting for the next one
        for ((from, to) in ranges) {
            var start = from
            pending?.let { (pendingFrom, pendingTo) ->
                if (to - pendingFrom <= maxLength) start = pendingFrom else merged += pendingFrom to pendingTo
            }
            pending = null
            if (wordCount(text, from, to) < MIN_WORDS) pending = start to to else merged += start to to
        }
        pending?.let { (pendingFrom, pendingTo) ->
            val last = merged.lastOrNull()
            if (last != null && pendingTo - last.first <= maxLength) merged[merged.lastIndex] = last.first to pendingTo
            else merged += pendingFrom to pendingTo
        }
        return merged
    }

    private fun wordCount(text: String, from: Int, to: Int) =
        text.substring(from, to).split(WHITESPACE).count { word -> word.any { it.isLetterOrDigit() } }

    /** Trimmed `[from, to)` ranges of `text[start, end)`, each at most [maxLength] long. */
    private fun splitLong(text: String, start: Int, end: Int): List<Pair<Int, Int>> {
        val ranges = ArrayList<Pair<Int, Int>>()
        var from = skipSpaces(text, start, end)
        while (from < end) {
            var to = trimEnd(text, from, end)
            if (to - from > maxLength) to = cutPoint(text, from)
            val trimmedTo = trimEnd(text, from, to)
            if (trimmedTo > from) ranges += from to trimmedTo
            from = skipSpaces(text, to, end)
        }
        return ranges
    }

    /** End of the first piece of a too-long range starting at [from]. */
    private fun cutPoint(text: String, from: Int): Int {
        val limit = from + maxLength
        val minCut = from + maxLength / MIN_PIECE_DIVISOR
        for (i in limit downTo minCut + 1) {
            if (text[i - 1] in CLAUSE_PUNCTUATION) return i
        }
        for (i in limit downTo minCut + 1) {
            if (text[i].isWhitespace()) return i
        }
        return limit
    }

    private fun skipSpaces(text: String, from: Int, end: Int): Int {
        var i = from
        while (i < end && text[i].isWhitespace()) i++
        return i
    }

    private fun trimEnd(text: String, from: Int, to: Int): Int {
        var i = to
        while (i > from && text[i - 1].isWhitespace()) i--
        return i
    }

    companion object {
        const val PARAGRAPH_SEPARATOR = "\n\n"
        const val DEFAULT_MAX_LENGTH = 300
        /** Sentences with fewer words are joined to a neighbour. */
        const val MIN_WORDS = 3
        private val WHITESPACE = Regex("\\s+")
        private const val MIN_PIECE_DIVISOR = 3
        private val CLAUSE_PUNCTUATION = setOf(',', ';', ':', '，', '、')
    }
}
