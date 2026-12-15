package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.game.GameState
import kotlinx.coroutines.flow.Flow

@Database(
    entities = [MatchRecordEntity::class, PlayerStatEntity::class],
    version = 1,
    exportSchema = false
)
abstract class Royal29Database : RoomDatabase() {
    abstract fun matchDao(): MatchDao

    companion object {
        @Volatile
        private var INSTANCE: Royal29Database? = null

        fun getInstance(context: Context): Royal29Database {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    Royal29Database::class.java,
                    "royal29_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class StatsRepository(private val matchDao: MatchDao) {
    val matchHistory: Flow<List<MatchRecordEntity>> = matchDao.observeMatchHistory()
    val localLeaderboard: Flow<List<PlayerStatEntity>> = matchDao.observeLeaderboard()

    suspend fun recordCompletedMatch(state: GameState, localSeatIndex: Int) {
        val localSeat = state.seats.getOrNull(localSeatIndex) ?: return
        val localTeam = localSeat.teamIndex
        val userWon = state.winningTeam == localTeam
        val highestBidMade = state.roundHistory
            .filter { it.bidderTeam == localTeam && it.bidderWon }
            .maxOfOrNull { it.bidAmount } ?: 0

        val record = MatchRecordEntity(
            ruleSetName = state.ruleSet.name,
            connectivityModeName = state.config.connectivityMode.name,
            playerName = localSeat.name,
            teamAScore = state.teamAMatchScore,
            teamBScore = state.teamBMatchScore,
            userWon = userWon,
            highestBidMade = highestBidMade,
            roundsPlayed = state.roundHistory.size
        )
        matchDao.insertMatchRecord(record)

        val existing = matchDao.getPlayerStat(localSeat.name)
        val matchPtsEarned = if (localTeam == 0) state.teamAMatchScore else state.teamBMatchScore
        val newStreak = if (userWon) (existing?.currentStreak ?: 0) + 1 else 0
        val updatedStat = PlayerStatEntity(
            playerName = localSeat.name,
            matchesPlayed = (existing?.matchesPlayed ?: 0) + 1,
            matchesWon = (existing?.matchesWon ?: 0) + if (userWon) 1 else 0,
            totalMatchPoints = (existing?.totalMatchPoints ?: 0) + matchPtsEarned.coerceAtLeast(0),
            highestBidWon = maxOf(existing?.highestBidWon ?: 0, highestBidMade),
            currentStreak = newStreak,
            bestStreak = maxOf(existing?.bestStreak ?: 0, newStreak),
            updatedAtEpochMs = System.currentTimeMillis()
        )
        matchDao.upsertPlayerStat(updatedStat)
    }
}
