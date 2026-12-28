package com.trangnx.ttsbrowser.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StoryPreferenceDao {
    @Query("SELECT * FROM story_preference WHERE storyKey = :storyKey")
    suspend fun get(storyKey: String): StoryPreferenceEntity?

    @Query("SELECT * FROM story_preference WHERE storyKey = :storyKey")
    fun observe(storyKey: String): Flow<StoryPreferenceEntity?>

    @Upsert
    suspend fun upsert(preference: StoryPreferenceEntity)
}
