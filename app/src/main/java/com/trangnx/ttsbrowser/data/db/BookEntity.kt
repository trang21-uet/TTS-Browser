package com.trangnx.ttsbrowser.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A story saved to the library; one per (site, title). */
@Entity(tableName = "book", indices = [Index(value = ["host", "title"], unique = true)])
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val host: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Name of the cover image file kept by `CoverStore`; null: no cover. */
    val coverFile: String? = null,
    /** Chapter count found on the story's pages (only ever raised); null: never found. */
    val detectedTotalChapters: Int? = null,
    /** Chapter count the user typed; wins over [detectedTotalChapters]. Null: not set. */
    val userTotalChapters: Int? = null,
) {
    /** What the library shows as the story's chapter count. */
    val totalChapters: Int? get() = userTotalChapters ?: detectedTotalChapters
}
