package com.trangnx.ttsbrowser.extraction

/** What a content rule does with its value. The names are stored in the database. */
enum class RuleKind {
    /** CSS selector of the only part of the page to take. */
    Region,

    /** CSS selector of blocks to leave out. */
    Exclude,

    /** Hides paragraphs with exactly this text. */
    Paragraph,

    /** Hides paragraphs that contain this text. */
    Phrase,

    /** Hides paragraphs this regular expression is found in. */
    Regex,

    /** Turns the automatic clean-up of the chapter's first and last lines off; has no value. */
    KeepEnds;

    /** Applied to the page while it is read, so it changes nothing in chapters already downloaded. */
    val onPage: Boolean get() = this == Region || this == Exclude
}

/** The chapters a rule is for. */
enum class RuleScope { Story, Site }

data class ContentRule(val id: Long, val scope: RuleScope, val kind: RuleKind, val value: String)

/** The CSS selectors a page is read with; [region] null: found automatically. */
data class PageRules(val region: String? = null, val excludes: List<String> = emptyList())

/** Every rule for one chapter: those of its story, then those of its site. */
data class ContentRules(val all: List<ContentRule> = emptyList()) {
    /** The story's own region wins over the site's. */
    val page: PageRules
        get() = PageRules(
            region = all.filter { it.kind == RuleKind.Region }.minByOrNull { it.scope }?.value,
            excludes = all.filter { it.kind == RuleKind.Exclude }.map { it.value },
        )

    /** First and last lines that only repeat the title or name dates, authors and donations are hidden. */
    val cleansEnds: Boolean get() = all.none { it.kind == RuleKind.KeepEnds }
}
