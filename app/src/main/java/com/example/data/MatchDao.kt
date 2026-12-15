package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MatchDao {
    @Query("SELECT * FROM match_records ORDER BY playedAtEpochMs DESC LIMIT 50")
    fun observeMatchHistory(): Flow<List<MatchRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatchRecord(record: MatchRecordEntity)

    @Query("SELECT * FROM player_stats ORDER BY totalMatchPoints DESC, matchesWon DESC")
    fun observeLeaderboard(): Flow<List<PlayerStatEntity>>

    @Query("SELECT * FROM player_stats WHERE playerName = :playerName LIMIT 1")
    suspend fun getPlayerStat(playerName: String): PlayerStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayerStat(stat: PlayerStatEntity)

    @Query("DELETE FROM match_records")
    suspend fun clearMatchHistory()
}
