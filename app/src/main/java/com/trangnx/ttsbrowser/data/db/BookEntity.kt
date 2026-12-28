package com.trangnx.ttsbrowser.data.db

import androidx.room.ColumnInfo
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
    /** Chapter count found on the story's pages (only ever raised), shown in the library; null: never found. */
    val detectedTotalChapters: Int? = null,
    /** No longer used (the count comes from the web only); kept so the table needs no migration. */
    val userTotalChapters: Int? = null,
    /** The user marked the story as finished by its author: it is not checked for new chapters. */
    @ColumnInfo(defaultValue = "0") val completed: Boolean = false,
) {
    /** What the library shows as the story's chapter count. */
    val totalChapters: Int? get() = detectedTotalChapters
}
