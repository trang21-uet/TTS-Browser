package com.trangnx.ttsbrowser.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineChapterDao {
    /** The downloaded chapter at [url]: its own URL first, else the link it was reached by. */
    @Query("SELECT * FROM offline_chapter WHERE url = :url OR requestedUrl = :url ORDER BY url = :url DESC LIMIT 1")
    suspend fun find(url: String): OfflineChapterEntity?

    /** The next link of the downloaded chapter whose own URL is [url]; null while it has none or is not stored. */
    @Query("SELECT nextUrl FROM offline_chapter WHERE url = :url")
    fun observeNextUrl(url: String): Flow<String?>

    @Upsert
    suspend fun upsert(chapter: OfflineChapterEntity)

    /** The chapter whose own URL is [url] has all it was to be downloaded with. */
    @Query("UPDATE offline_chapter SET audioPending = 0 WHERE url = :url")
    suspend fun clearAudioPending(url: String)

    /** Chapters still waiting for their audio are left out, here and in [observeUrls]. */
    @Query("SELECT bookId, COUNT(*) AS count FROM offline_chapter WHERE audioPending = 0 GROUP BY bookId")
    fun observeCounts(): Flow<List<OfflineChapterCount>>

    @Query("SELECT url, requestedUrl FROM offline_chapter WHERE audioPending = 0")
    fun observeUrls(): Flow<List<OfflineChapterUrls>>

    /** Every downloaded chapter without its text, by story and then in download order. */
    @Query(
        "SELECT o.url, o.bookId, b.title AS bookTitle, o.title, o.savedAt, o.audioPending FROM offline_chapter o " +
            "JOIN book b ON b.id = o.bookId ORDER BY b.title, o.bookId, o.savedAt",
    )
    fun observeSummaries(): Flow<List<OfflineChapterSummary>>

    @Query("DELETE FROM offline_chapter WHERE bookId = :bookId")
    suspend fun deleteForBook(bookId: Long)
}
