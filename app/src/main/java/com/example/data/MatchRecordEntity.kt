package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "match_records")
data class MatchRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleSetName: String,
    val connectivityModeName: String,
    val playerName: String,
    val teamAScore: Int,
    val teamBScore: Int,
    val userWon: Boolean,
    val highestBidMade: Int,
    val roundsPlayed: Int,
    val playedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "player_stats")
data class PlayerStatEntity(
    @PrimaryKey val playerName: String,
    val matchesPlayed: Int = 0,
    val matchesWon: Int = 0,
    val totalMatchPoints: Int = 0,
    val highestBidWon: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)
