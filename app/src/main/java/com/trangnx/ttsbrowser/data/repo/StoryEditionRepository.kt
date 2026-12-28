package com.trangnx.ttsbrowser.data.repo

import com.trangnx.ttsbrowser.data.db.StoryPreferenceDao
import com.trangnx.ttsbrowser.data.db.StoryPreferenceEntity
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.Edition
import com.trangnx.ttsbrowser.extraction.StoryAddress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The editions known of a story and the one being read ([current] is a path; null: the URL names no story). */
data class StoryEditions(val known: List<Edition> = emptyList(), val current: String? = null)

/** Which edition of each story the user reads, and which ones its pages offered. */
class StoryEditionRepository(
    private val dao: StoryPreferenceDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val writing = Mutex()

    /** The edition to read the story of [url] in: the chosen one, else the one [url] is in. */
    suspend fun currentFor(url: String): String? {
        val address = StoryAddress.of(url) ?: return null
        return dao.get(address.storyKey)?.editionPath ?: address.storyPath
    }

    fun observe(url: String): Flow<StoryEditions> {
        val address = StoryAddress.of(url) ?: return flowOf(StoryEditions())
        return dao.observe(address.storyKey).map { row ->
            StoryEditions(decode(row?.editions.orEmpty()), row?.editionPath ?: address.storyPath)
        }
    }

    /** Reads the story of [url] in the edition at [path] from now on. */
    suspend fun choose(url: String, path: String) = update(url) { it.copy(editionPath = path) }

    /** Remembers the editions the page of [chapter] offered. */
    suspend fun note(chapter: Chapter) {
        if (chapter.editions.isEmpty()) return
        update(chapter.url) { it.withEditions(chapter.editions) }
    }

    /**
     * The user opened [chapter] from its page themselves. An edition other than the chosen one becomes the
     * chosen one, unless the page does not offer the chosen one: then it only stands in for it.
     */
    suspend fun openedFromPage(chapter: Chapter) {
        if (chapter.editions.isEmpty()) return
        val path = StoryAddress.of(chapter.url)?.storyPath ?: return
        update(chapter.url) { row ->
            val replaces = row.editionPath != null && chapter.editions.any { it.path == row.editionPath }
            row.withEditions(chapter.editions).copy(editionPath = if (replaces) path else row.editionPath)
        }
    }

    private suspend fun update(url: String, change: (StoryPreferenceEntity) -> StoryPreferenceEntity) {
        val key = StoryAddress.of(url)?.storyKey ?: return
        writing.withLock {
            val old = dao.get(key)
            val base = old ?: StoryPreferenceEntity(key, editionPath = null, editions = "", updatedAt = 0)
            val new = change(base)
            if (new != old) dao.upsert(new.copy(updatedAt = clock()))
        }
    }

    private fun StoryPreferenceEntity.withEditions(seen: List<Edition>): StoryPreferenceEntity {
        val merged = decode(editions).associateByTo(LinkedHashMap()) { it.path }
        seen.forEach { merged[it.path] = it }
        return copy(editions = merged.values.joinToString("\n") { "${it.path}\t${it.label}" })
    }

    private fun decode(text: String): List<Edition> = text.lines().mapNotNull { line ->
        line.split('\t', limit = 2).takeIf { it.size == 2 }?.let { Edition(it[0], it[1]) }
    }
}
