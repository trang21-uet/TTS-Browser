package com.trangnx.ttsbrowser.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.trangnx.ttsbrowser.extraction.RuleKind

/** A rule for a chapter's content. [scope] is a story (`StoryKey`, `host/ten-truyen`) or a whole site (its host). */
@Entity(tableName = "content_rule", indices = [Index("scope", "kind", "value", unique = true)])
data class ContentRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scope: String,
    val kind: RuleKind,
    val value: String,
    val createdAt: Long,
)
