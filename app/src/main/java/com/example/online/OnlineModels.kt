package com.example.online

import androidx.annotation.Keep
import com.example.game.AvatarCatalog
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class LeaderboardEntryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val avatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID,
    val matchesPlayed: Long = 0L,
    val matchesWon: Long = 0L,
    val totalMatchPoints: Long = 0L,
    val highestBidWon: Long = 0L,
    val rating: Long = 1000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlineRoomDoc(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val ruleSetName: String = "STANDARD_29",
    val targetMatchPoints: Long = 6L,
    val pairBonusEnabled: Boolean = true,
    val maxPlayers: Long = 4L,
    val status: String = "WAITING",
    val publicRoom: Boolean = true,
    val memberUids: List<String> = emptyList(),
    val seatUids: List<String> = emptyList(),
    val seatNames: List<String> = emptyList(),
    val seatAvatars: List<String> = emptyList(),
    val roundNumber: Long = 0L,
    val dealerSeat: Long = 0L,
    val phaseName: String = "BIDDING_PHASE_1",
    val currentTurnSeat: Long = 1L,
    val highestBid: Long = 0L,
    val highestBidderSeat: Long = -1L,
    val bidMultiplier: Long = 1L,
    val trumpRevealed: Boolean = false,
    val revealedTrumpCode: String = "",
    val tricksCompleted: Long = 0L,
    val teamAPoints: Long = 0L,
    val teamBPoints: Long = 0L,
    val teamAMatchScore: Long = 0L,
    val teamBMatchScore: Long = 0L,
    val lastTrickWinnerSeat: Long = -1L,
    val trickPendingResolution: Boolean = false,
    val winningTeam: Long = -1L,
    val statusMessage: String = "",
    val seatLabels: List<String> = emptyList(),
    val seatCardCounts: List<Long> = emptyList(),
    val currentTrickEntries: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SeatHandDoc(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val seatUid: String = "",
    val cardIds: List<String> = emptyList(),
    val hiddenTrumpCode: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomActionDoc(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val hostId: String = "",
    val memberUids: List<String> = emptyList(),
    val seatIndex: Long = 0L,
    val actionType: String = "",
    val intValue: Long = -1L,
    val stringValue: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
