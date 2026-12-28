package com.trangnx.ttsbrowser.data.repo

import com.trangnx.ttsbrowser.data.db.ContentRuleDao
import com.trangnx.ttsbrowser.data.db.ContentRuleEntity
import com.trangnx.ttsbrowser.extraction.ContentRule
import com.trangnx.ttsbrowser.extraction.ContentRules
import com.trangnx.ttsbrowser.extraction.RuleKind
import com.trangnx.ttsbrowser.extraction.RuleScope
import com.trangnx.ttsbrowser.extraction.StoryKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The user's rules for what of a page is the chapter, per story or for a whole site. */
class ContentRuleRepository(
    private val dao: ContentRuleDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _pageChanges = MutableStateFlow<Set<String>>(emptySet())

    /** Scopes whose page rules changed and whose downloaded chapters were not dealt with yet. */
    val pageChanges: StateFlow<Set<String>> = _pageChanges.asStateFlow()

    /** [pageChanges], which are the caller's to deal with from now on. */
    fun takePageChanges(): Set<String> = _pageChanges.getAndUpdate { emptySet() }

    suspend fun rulesFor(url: String): ContentRules = Scopes.of(url)?.let { it.read(dao.get(it.keys)) } ?: ContentRules()

    fun observe(url: String): Flow<ContentRules> {
        val scopes = Scopes.of(url) ?: return flowOf(ContentRules())
        return dao.observe(scopes.keys).map(scopes::read)
    }

    /**
     * Saves a rule for the chapters like the one at [url], in place of [replaces]. A scope has one region at
     * most. Null when [url] is not an http(s) page.
     */
    suspend fun save(url: String, scope: RuleScope, kind: RuleKind, value: String, replaces: ContentRule? = null): ContentRule? {
        val key = Scopes.of(url)?.keyOf(scope) ?: return null
        if (replaces != null) delete(url, replaces)
        val row = ContentRuleEntity(scope = key, kind = kind, value = value.trim(), createdAt = clock())
        val id = if (kind == RuleKind.Region || kind == RuleKind.KeepEnds) dao.putOnly(row) else dao.put(row)
        if (kind.onPage) _pageChanges.update { it + key }
        return ContentRule(id, scope, kind, row.value)
    }

    suspend fun delete(url: String, rule: ContentRule) {
        dao.delete(rule.id)
        if (rule.kind.onPage) Scopes.of(url)?.keyOf(rule.scope)?.let { key -> _pageChanges.update { it + key } }
    }

    private class Scopes(val story: String, val site: String) {
        val keys = listOf(story, site)

        fun keyOf(scope: RuleScope) = if (scope == RuleScope.Story) story else site

        fun read(rows: List<ContentRuleEntity>) = ContentRules(
            rows.map { ContentRule(it.id, if (it.scope == story) RuleScope.Story else RuleScope.Site, it.kind, it.value) }.sortedBy { it.scope },
        )

        companion object {
            fun of(url: String): Scopes? {
                val site = hostOf(url) ?: return null
                return Scopes(StoryKey.of(url) ?: return null, site)
            }
        }
    }
}
