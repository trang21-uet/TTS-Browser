package com.trangnx.ttsbrowser.text

import kotlin.math.abs

/**
 * The sentence to resume from, given where reading stopped ([sentenceIndex], [charOffset] = the
 * sentence's start in the chapter text). The saved index is trusted if that sentence still starts at
 * [charOffset]; otherwise (the chapter or its segmentation changed) the sentence covering [charOffset].
 */
fun List<Sentence>.resumeIndex(sentenceIndex: Int, charOffset: Int): Int {
    if (isEmpty()) return 0
    if (getOrNull(sentenceIndex)?.start == charOffset) return sentenceIndex
    val covering = indexOfLast { it.start <= charOffset }
    return if (covering >= 0) covering else 0
}

/**
 * Where [sentence] is after the chapter's text changed (paragraphs hidden or shown again, its page read
 * again): the same words nearest to where they were, else the first sentence from there on.
 */
fun List<Sentence>.indexAfterChange(sentence: Sentence): Int {
    val same = filter { it.text == sentence.text }.minByOrNull { abs(it.start - sentence.start) }
    val next = same ?: firstOrNull { it.start >= sentence.start }
    return next?.index ?: lastIndex.coerceAtLeast(0)
}
