package com.example.game

enum class GamePhase {
    BIDDING_PHASE_1,
    CHOOSING_TRUMP_1,
    BIDDING_PHASE_2,
    CHOOSING_TRUMP_2,
    PLAYING_TRICKS,
    ROUND_COMPLETE,
    MATCH_COMPLETE
}

data class PlayerSeat(
    val index: Int,
    val name: String,
    val teamIndex: Int, // 0 = Team A (even seats), 1 = Team B (odd seats)
    val isHuman: Boolean,
    val isLocalUser: Boolean,
    val peerId: String? = null,
    val hand: List<PlayingCard> = emptyList(),
    val hasPassedPhase1: Boolean = false,
    val hasPassedPhase2: Boolean = false,
    val lastActionLabel: String = "",
    val remoteCardCount: Int? = null,
    val avatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID
)

data class TrickCard(
    val seatIndex: Int,
    val card: PlayingCard,
    val playedWithTrumpRevealed: Boolean = false
)

data class TrickPlayRecord(
    val seatIndex: Int,
    val playerName: String,
    val teamIndex: Int,
    val card: PlayingCard,
    val playedWithTrumpRevealed: Boolean = false
)

data class TrickHistoryEntry(
    val roundNumber: Int,
    val trickNumber: Int,
    val winnerSeatIndex: Int,
    val winnerName: String,
    val winnerTeam: Int,
    val pointsWon: Int,
    val plays: List<TrickPlayRecord>
)

data class RoundHistoryEntry(
    val roundNumber: Int,
    val bidderSeat: Int,
    val bidderName: String,
    val bidderTeam: Int,
    val bidAmount: Int,
    val effectiveTarget: Int,
    val multiplier: Int,
    val trumpSuit: Suit,
    val teamAPoints: Int,
    val teamBPoints: Int,
    val pairBonusTeam: Int?,
    val bidderWon: Boolean,
    val matchDeltaA: Int,
    val matchDeltaB: Int,
    val tricks: List<TrickHistoryEntry> = emptyList()
)

enum class BidActionKind(val label: String) {
    BID("Bid"),
    PASS("Pass"),
    DOUBLE("Double 2x"),
    REDOUBLE("Redouble 4x")
}

data class BidHistoryEntry(
    val roundNumber: Int,
    val stage: Int, // 1 = Phase 1 (first 4 cards), 2 = Phase 2 (final deal)
    val seatIndex: Int,
    val playerName: String,
    val teamIndex: Int,
    val action: BidActionKind,
    val amount: Int? = null
)

data class GameState(
    val matchId: String,
    val config: MatchConfig,
    val roundNumber: Int = 1,
    val dealerSeat: Int = 0,
    val phase: GamePhase = GamePhase.BIDDING_PHASE_1,
    val seats: List<PlayerSeat> = emptyList(),
    val remainingDeck: List<PlayingCard> = emptyList(),
    val currentTurnSeat: Int = 1,
    val highestBid: Int = 0,
    val highestBidderSeat: Int? = null,
    val phase1WinnerSeat: Int? = null,
    val bidMultiplier: Int = 1, // 1 = normal, 2 = doubled, 4 = redoubled
    val trumpSuit: Suit? = null,
    val isTrumpRevealed: Boolean = false,
    val trumpRevealedBySeat: Int? = null,
    val pairBonusTeam: Int? = null, // 0 or 1 if K+Q of trump held at reveal
    val currentTrick: List<TrickCard> = emptyList(),
    val lastCompletedTrick: List<TrickCard> = emptyList(),
    val lastTrickWinnerSeat: Int? = null,
    val trickPendingResolution: Boolean = false,
    val tricksCompleted: Int = 0,
    val teamAPoints: Int = 0,
    val teamBPoints: Int = 0,
    val teamAMatchScore: Int = 0,
    val teamBMatchScore: Int = 0,
    val statusMessage: String = "",
    val roundHistory: List<RoundHistoryEntry> = emptyList(),
    val currentRoundBids: List<BidHistoryEntry> = emptyList(),
    val currentRoundTricks: List<TrickHistoryEntry> = emptyList(),
    val winningTeam: Int? = null,
    val hasHiddenTrump: Boolean = false
) {
    val ruleSet: RuleSet get() = config.ruleSet

    fun currentSeat(): PlayerSeat? = seats.getOrNull(currentTurnSeat)

    fun minLegalBid(): Int {
        return if (highestBid == 0) ruleSet.minBid else (highestBid + 1).coerceAtMost(ruleSet.maxPoints)
    }

    fun canSeatBid(seatIndex: Int): Boolean {
        if (phase != GamePhase.BIDDING_PHASE_1 && phase != GamePhase.BIDDING_PHASE_2) return false
        if (currentTurnSeat != seatIndex) return false
        if (highestBid >= ruleSet.maxPoints) return false
        if (highestBidderSeat == seatIndex) return false
        return true
    }

    fun canSeatDouble(seatIndex: Int): Boolean {
        if (phase != GamePhase.BIDDING_PHASE_2 || currentTurnSeat != seatIndex) return false
        val bidder = highestBidderSeat ?: return false
        val seatTeam = seats.getOrNull(seatIndex)?.teamIndex ?: return false
        val bidderTeam = seats.getOrNull(bidder)?.teamIndex ?: return false
        return when (bidMultiplier) {
            1 -> seatTeam != bidderTeam
            2 -> seatTeam == bidderTeam
            else -> false
        }
    }

    fun legalCardsForSeat(seatIndex: Int): List<PlayingCard> {
        val seat = seats.getOrNull(seatIndex) ?: return emptyList()
        if (phase != GamePhase.PLAYING_TRICKS || trickPendingResolution || currentTurnSeat != seatIndex) {
            return emptyList()
        }
        val ledSuit = currentTrick.firstOrNull()?.card?.suit ?: return seat.hand
        val matchingSuit = seat.hand.filter { it.suit == ledSuit }
        return if (matchingSuit.isNotEmpty()) matchingSuit else seat.hand
    }

    fun canRevealTrump(seatIndex: Int): Boolean {
        if (phase != GamePhase.PLAYING_TRICKS || trickPendingResolution || currentTurnSeat != seatIndex) {
            return false
        }
        if (isTrumpRevealed || (trumpSuit == null && !hasHiddenTrump)) return false
        val ledSuit = currentTrick.firstOrNull()?.card?.suit ?: return false
        val seat = seats.getOrNull(seatIndex) ?: return false
        return seat.hand.none { it.suit == ledSuit }
    }

    fun effectiveBidTarget(): Int {
        if (highestBid == 0) return ruleSet.minBid
        val bidderTeam = highestBidderSeat?.let { seats.getOrNull(it)?.teamIndex }
        return when {
            pairBonusTeam == null || bidderTeam == null -> highestBid
            pairBonusTeam == bidderTeam -> (highestBid - 4).coerceAtLeast(ruleSet.minBid)
            else -> (highestBid + 4).coerceAtMost(ruleSet.maxPoints)
        }
    }
}
