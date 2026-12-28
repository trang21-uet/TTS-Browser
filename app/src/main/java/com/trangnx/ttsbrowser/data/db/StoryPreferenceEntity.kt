package com.trangnx.ttsbrowser.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * What is remembered about a story on its site, saved to the library or not. [storyKey] is
 * `StoryAddress.storyKey`; [editionPath] the edition the user reads (null: the one of the open chapter);
 * [editions] the ones seen on its pages, one `path<TAB>label` per line.
 */
@Entity(tableName = "story_preference")
data class StoryPreferenceEntity(
    @PrimaryKey val storyKey: String,
    val editionPath: String?,
    val editions: String,
    val updatedAt: Long,
)
