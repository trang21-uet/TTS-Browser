package com.trangnx.ttsbrowser.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.trangnx.ttsbrowser.extraction.RuleKind
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentRuleDao {
    @Query("SELECT * FROM content_rule WHERE scope IN (:scopes) ORDER BY createdAt, id")
    suspend fun get(scopes: List<String>): List<ContentRuleEntity>

    @Query("SELECT * FROM content_rule WHERE scope IN (:scopes) ORDER BY createdAt, id")
    fun observe(scopes: List<String>): Flow<List<ContentRuleEntity>>

    /** A rule equal to a stored one, or with its id, takes its place. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(rule: ContentRuleEntity): Long

    @Query("DELETE FROM content_rule WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM content_rule WHERE scope = :scope AND kind = :kind")
    suspend fun deleteKind(scope: String, kind: RuleKind)

    /** For kinds that make sense once per scope. */
    @Transaction
    suspend fun putOnly(rule: ContentRuleEntity): Long {
        deleteKind(rule.scope, rule.kind)
        return put(rule)
    }
}
