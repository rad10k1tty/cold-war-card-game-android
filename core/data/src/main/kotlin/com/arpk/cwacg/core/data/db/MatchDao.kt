package com.arpk.cwacg.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MatchDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMatch(match: MatchEntity)

    @Upsert
    suspend fun upsertMatch(match: MatchEntity)

    @Upsert
    suspend fun upsertSummary(summary: MatchSummaryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAction(action: ActionEntity)

    @Query("SELECT * FROM matches WHERE id = :id")
    suspend fun match(id: String): MatchEntity?

    @Query("SELECT * FROM match_actions WHERE matchId = :id ORDER BY sequence")
    suspend fun actions(id: String): List<ActionEntity>

    @Query("SELECT COALESCE(MAX(sequence), -1) FROM match_actions WHERE matchId = :id")
    suspend fun lastSequence(id: String): Int

    @Query("SELECT * FROM match_summaries ORDER BY updatedAt DESC")
    fun observeSummaries(): Flow<List<MatchSummaryEntity>>

    @Query("SELECT * FROM match_summaries WHERE status = 'ACTIVE' ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latestActive(): MatchSummaryEntity?

    @Query("SELECT * FROM match_summaries WHERE matchId = :id")
    suspend fun summary(id: String): MatchSummaryEntity?

    @Query("UPDATE match_summaries SET status = :status WHERE matchId = :id")
    suspend fun setSummaryStatus(id: String, status: String)

    @Query("UPDATE matches SET status = :status WHERE id = :id")
    suspend fun setMatchStatus(id: String, status: String)

    @Query("DELETE FROM matches WHERE id = :id")
    suspend fun delete(id: String)

    @Transaction
    suspend fun create(match: MatchEntity, summary: MatchSummaryEntity) {
        insertMatch(match)
        upsertSummary(summary)
    }

    /** One transaction per accepted command: action log + snapshot + summary. */
    @Transaction
    suspend fun appendAction(action: ActionEntity, match: MatchEntity, summary: MatchSummaryEntity) {
        insertAction(action)
        upsertMatch(match)
        upsertSummary(summary)
    }
}
