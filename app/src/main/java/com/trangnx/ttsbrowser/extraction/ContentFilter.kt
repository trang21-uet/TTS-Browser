package com.trangnx.ttsbrowser.extraction

import java.text.Normalizer
import java.util.regex.PatternSyntaxException

/** Why a paragraph is not shown: [rule], or null for the automatic clean-up of the chapter's ends. */
data class HiddenParagraph(val index: Int, val rule: ContentRule?)

/**
 * Applies the text rules to a chapter. Paragraphs are only marked as hidden, never removed: a rule can be
 * taken back at any time, and saved positions and audio of the other sentences stay valid.
 */
object ContentFilter {
    fun apply(chapter: Chapter, rules: ContentRules): Chapter {
        val hidden = hiddenIn(chapter, rules).mapTo(HashSet()) { it.index }
        return if (hidden == chapter.hidden) chapter else chapter.copy(hidden = hidden)
    }

    /** In paragraph order; empty when the rules would leave nothing of the chapter's text. */
    fun hiddenIn(chapter: Chapter, rules: ContentRules): List<HiddenParagraph> {
        val textStart = if (chapter.startsWithTitle) 1 else 0
        val matchers = rules.all.mapNotNull { rule -> matcher(rule.kind, rule.value)?.let { rule to it } }
        val ends = if (rules.cleansEnds) {
            ChapterEnds.find(chapter.paragraphs.drop(textStart), chapter.title).mapTo(HashSet()) { it + textStart }
        } else {
            emptySet()
        }
        val hidden = chapter.paragraphs.mapIndexedNotNull { index, paragraph ->
            val rule = matchers.firstOrNull { (_, matches) -> matches(paragraph) }?.first
            if (rule != null || index in ends) HiddenParagraph(index, rule) else null
        }
        val left = (textStart until chapter.paragraphs.size) - hidden.mapTo(HashSet()) { it.index }
        return if (left.isEmpty()) emptyList() else hidden
    }

    /** Indices of [chapter]'s paragraphs a text rule matches, whatever the other rules do. */
    fun matches(chapter: Chapter, kind: RuleKind, value: String): List<Int> {
        val matches = matcher(kind, value) ?: return emptyList()
        return chapter.paragraphs.indices.filter { matches(chapter.paragraphs[it]) }
    }

    fun isValidRegex(value: String): Boolean = regexOf(value) != null

    /** Same text whatever its case, spacing and way of writing accents. */
    internal fun normalize(text: String): String =
        TextCleaner.collapseSpaces(Normalizer.normalize(text, Normalizer.Form.NFC)).lowercase()

    /** Null for page rules and for values that cannot match anything. */
    private fun matcher(kind: RuleKind, value: String): ((String) -> Boolean)? {
        val text = normalize(value)
        if (text.isEmpty()) return null
        return when (kind) {
            RuleKind.Paragraph -> { paragraph -> normalize(paragraph) == text }
            RuleKind.Phrase -> { paragraph -> text in normalize(paragraph) }
            RuleKind.Regex -> regexOf(value)?.let { regex ->
                { paragraph -> regex.containsMatchIn(Normalizer.normalize(paragraph, Normalizer.Form.NFC)) }
            }
            RuleKind.Region, RuleKind.Exclude, RuleKind.KeepEnds -> null
        }
    }

    private fun regexOf(value: String): Regex? = try {
        Regex(Normalizer.normalize(value.trim(), Normalizer.Form.NFC), RegexOption.IGNORE_CASE)
    } catch (_: PatternSyntaxException) {
        null
    }
}
