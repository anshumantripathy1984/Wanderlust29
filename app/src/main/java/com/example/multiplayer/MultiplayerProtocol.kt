package com.example.multiplayer

import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.MatchConfig
import com.example.game.PlayingCard
import com.example.game.RuleSet
import com.example.game.Suit
import com.example.game.TrickCard
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

data class NetworkSeatInfo(
    val index: Int,
    val name: String,
    val teamIndex: Int,
    val isHuman: Boolean,
    val cardCount: Int,
    val hasPassedPhase1: Boolean,
    val hasPassedPhase2: Boolean,
    val lastActionLabel: String,
    val avatarId: String = com.example.game.AvatarCatalog.DEFAULT_AVATAR_ID
)

data class NetworkTrickCard(
    val seatIndex: Int,
    val cardId: String,
    val playedWithTrumpRevealed: Boolean
)

data class NetworkTrickPlayRecord(
    val seatIndex: Int,
    val playerName: String,
    val teamIndex: Int,
    val cardId: String,
    val playedWithTrumpRevealed: Boolean
)

data class NetworkTrickHistoryEntry(
    val roundNumber: Int,
    val trickNumber: Int,
    val winnerSeatIndex: Int,
    val winnerName: String,
    val winnerTeam: Int,
    val pointsWon: Int,
    val plays: List<NetworkTrickPlayRecord>
)

data class NetworkRoundEntry(
    val roundNumber: Int,
    val bidderSeat: Int,
    val bidderName: String,
    val bidderTeam: Int,
    val bidAmount: Int,
    val effectiveTarget: Int,
    val multiplier: Int,
    val trumpSuitCode: String,
    val teamAPoints: Int,
    val teamBPoints: Int,
    val pairBonusTeam: Int?,
    val bidderWon: Boolean,
    val matchDeltaA: Int,
    val matchDeltaB: Int,
    val tricks: List<NetworkTrickHistoryEntry> = emptyList()
)

data class NetworkBidEntry(
    val roundNumber: Int,
    val stage: Int,
    val seatIndex: Int,
    val playerName: String,
    val teamIndex: Int,
    val actionName: String,
    val amount: Int?
)

data class PublicGameSnapshot(
    val matchId: String,
    val ruleSetName: String,
    val targetMatchPoints: Int,
    val pairBonusEnabled: Boolean,
    val roundNumber: Int,
    val dealerSeat: Int,
    val phaseName: String,
    val seats: List<NetworkSeatInfo>,
    val recipientSeatIndex: Int,
    val recipientHandIds: List<String>,
    val currentTurnSeat: Int,
    val highestBid: Int,
    val highestBidderSeat: Int?,
    val phase1WinnerSeat: Int?,
    val bidMultiplier: Int,
    val visibleTrumpSuitCode: String?,
    val isTrumpRevealed: Boolean,
    val trumpRevealedBySeat: Int?,
    val pairBonusTeam: Int?,
    val currentTrick: List<NetworkTrickCard>,
    val lastTrickWinnerSeat: Int?,
    val trickPendingResolution: Boolean,
    val tricksCompleted: Int,
    val teamAPoints: Int,
    val teamBPoints: Int,
    val teamAMatchScore: Int,
    val teamBMatchScore: Int,
    val statusMessage: String,
    val roundHistory: List<NetworkRoundEntry>,
    val currentRoundBids: List<NetworkBidEntry> = emptyList(),
    val currentRoundTricks: List<NetworkTrickHistoryEntry> = emptyList(),
    val winningTeam: Int?
)

data class LobbyPeerDto(
    val peerId: String,
    val name: String,
    val seatIndex: Int
)

data class NetworkPacket(
    val type: String, // JOIN_REQUEST, JOIN_ACK, LOBBY_UPDATE, GAME_STATE_SYNC, PLAYER_ACTION
    val peerId: String? = null,
    val playerName: String? = null,
    val assignedSeatIndex: Int? = null,
    val ruleSetName: String? = null,
    val targetMatchPoints: Int? = null,
    val lobbyPeers: List<LobbyPeerDto>? = null,
    val snapshot: PublicGameSnapshot? = null,
    val actionType: String? = null, // BID, PASS, DOUBLE, SELECT_TRUMP, REVEAL_TRUMP, PLAY_CARD, NEXT_ROUND
    val intValue: Int? = null,
    val stringValue: String? = null
)

object MultiplayerCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(NetworkPacket::class.java)

    fun encode(packet: NetworkPacket): String = adapter.toJson(packet)

    fun decode(raw: String): NetworkPacket? = runCatching {
        adapter.fromJson(raw)
    }.getOrNull()

    fun toSnapshot(state: GameState, recipientSeatIndex: Int): PublicGameSnapshot {
        val recipientHand = state.seats.getOrNull(recipientSeatIndex)?.hand?.map { it.id } ?: emptyList()
        val canSeeTrump = state.isTrumpRevealed || state.highestBidderSeat == recipientSeatIndex
        val visibleTrump = if (canSeeTrump) state.trumpSuit?.code else null

        return PublicGameSnapshot(
            matchId = state.matchId,
            ruleSetName = state.ruleSet.name,
            targetMatchPoints = state.config.targetMatchPoints,
            pairBonusEnabled = state.config.pairBonusEnabled,
            roundNumber = state.roundNumber,
            dealerSeat = state.dealerSeat,
            phaseName = state.phase.name,
            seats = state.seats.map { seat ->
                NetworkSeatInfo(
                    index = seat.index,
                    name = seat.name,
                    teamIndex = seat.teamIndex,
                    isHuman = seat.isHuman,
                    cardCount = seat.hand.size,
                    hasPassedPhase1 = seat.hasPassedPhase1,
                    hasPassedPhase2 = seat.hasPassedPhase2,
                    lastActionLabel = seat.lastActionLabel,
                    avatarId = seat.avatarId
                )
            },
            recipientSeatIndex = recipientSeatIndex,
            recipientHandIds = recipientHand,
            currentTurnSeat = state.currentTurnSeat,
            highestBid = state.highestBid,
            highestBidderSeat = state.highestBidderSeat,
            phase1WinnerSeat = state.phase1WinnerSeat,
            bidMultiplier = state.bidMultiplier,
            visibleTrumpSuitCode = visibleTrump,
            isTrumpRevealed = state.isTrumpRevealed,
            trumpRevealedBySeat = state.trumpRevealedBySeat,
            pairBonusTeam = state.pairBonusTeam,
            currentTrick = state.currentTrick.map {
                NetworkTrickCard(it.seatIndex, it.card.id, it.playedWithTrumpRevealed)
            },
            lastTrickWinnerSeat = state.lastTrickWinnerSeat,
            trickPendingResolution = state.trickPendingResolution,
            tricksCompleted = state.tricksCompleted,
            teamAPoints = state.teamAPoints,
            teamBPoints = state.teamBPoints,
            teamAMatchScore = state.teamAMatchScore,
            teamBMatchScore = state.teamBMatchScore,
            statusMessage = state.statusMessage,
            roundHistory = state.roundHistory.map {
                NetworkRoundEntry(
                    roundNumber = it.roundNumber,
                    bidderSeat = it.bidderSeat,
                    bidderName = it.bidderName,
                    bidderTeam = it.bidderTeam,
                    bidAmount = it.bidAmount,
                    effectiveTarget = it.effectiveTarget,
                    multiplier = it.multiplier,
                    trumpSuitCode = it.trumpSuit.code,
                    teamAPoints = it.teamAPoints,
                    teamBPoints = it.teamBPoints,
                    pairBonusTeam = it.pairBonusTeam,
                    bidderWon = it.bidderWon,
                    matchDeltaA = it.matchDeltaA,
                    matchDeltaB = it.matchDeltaB,
                    tricks = it.tricks.map(::toNetworkTrick)
                )
            },
            currentRoundBids = state.currentRoundBids.map {
                NetworkBidEntry(
                    roundNumber = it.roundNumber,
                    stage = it.stage,
                    seatIndex = it.seatIndex,
                    playerName = it.playerName,
                    teamIndex = it.teamIndex,
                    actionName = it.action.name,
                    amount = it.amount
                )
            },
            currentRoundTricks = state.currentRoundTricks.map(::toNetworkTrick),
            winningTeam = state.winningTeam
        )
    }

    private fun toNetworkTrick(entry: com.example.game.TrickHistoryEntry): NetworkTrickHistoryEntry {
        return NetworkTrickHistoryEntry(
            roundNumber = entry.roundNumber,
            trickNumber = entry.trickNumber,
            winnerSeatIndex = entry.winnerSeatIndex,
            winnerName = entry.winnerName,
            winnerTeam = entry.winnerTeam,
            pointsWon = entry.pointsWon,
            plays = entry.plays.map { play ->
                NetworkTrickPlayRecord(
                    seatIndex = play.seatIndex,
                    playerName = play.playerName,
                    teamIndex = play.teamIndex,
                    cardId = play.card.id,
                    playedWithTrumpRevealed = play.playedWithTrumpRevealed
                )
            }
        )
    }

    private fun fromNetworkTrick(entry: NetworkTrickHistoryEntry): com.example.game.TrickHistoryEntry {
        return com.example.game.TrickHistoryEntry(
            roundNumber = entry.roundNumber,
            trickNumber = entry.trickNumber,
            winnerSeatIndex = entry.winnerSeatIndex,
            winnerName = entry.winnerName,
            winnerTeam = entry.winnerTeam,
            pointsWon = entry.pointsWon,
            plays = entry.plays.mapNotNull { play ->
                PlayingCard.fromId(play.cardId)?.let { card ->
                    com.example.game.TrickPlayRecord(
                        seatIndex = play.seatIndex,
                        playerName = play.playerName,
                        teamIndex = play.teamIndex,
                        card = card,
                        playedWithTrumpRevealed = play.playedWithTrumpRevealed
                    )
                }
            }
        )
    }

    fun fromSnapshot(snap: PublicGameSnapshot): GameState {
        val ruleSet = RuleSet.entries.firstOrNull { it.name == snap.ruleSetName } ?: RuleSet.STANDARD_29
        val phase = GamePhase.entries.firstOrNull { it.name == snap.phaseName } ?: GamePhase.BIDDING_PHASE_1
        val seats = snap.seats.map { info ->
            val isLocal = info.index == snap.recipientSeatIndex
            val hand = if (isLocal) {
                snap.recipientHandIds.mapNotNull { PlayingCard.fromId(it) }
            } else {
                // Placeholder card backs for count rendering on remote seats
                emptyList()
            }
            com.example.game.PlayerSeat(
                index = info.index,
                name = info.name,
                teamIndex = info.teamIndex,
                isHuman = info.isHuman,
                isLocalUser = isLocal,
                hand = hand,
                hasPassedPhase1 = info.hasPassedPhase1,
                hasPassedPhase2 = info.hasPassedPhase2,
                lastActionLabel = info.lastActionLabel,
                remoteCardCount = if (isLocal) null else info.cardCount,
                avatarId = com.example.game.AvatarCatalog.sanitizeId(info.avatarId)
            )
        }

        return GameState(
            matchId = snap.matchId,
            config = MatchConfig(
                ruleSet = ruleSet,
                targetMatchPoints = snap.targetMatchPoints,
                pairBonusEnabled = snap.pairBonusEnabled
            ),
            roundNumber = snap.roundNumber,
            dealerSeat = snap.dealerSeat,
            phase = phase,
            seats = seats,
            currentTurnSeat = snap.currentTurnSeat,
            highestBid = snap.highestBid,
            highestBidderSeat = snap.highestBidderSeat,
            phase1WinnerSeat = snap.phase1WinnerSeat,
            bidMultiplier = snap.bidMultiplier,
            trumpSuit = snap.visibleTrumpSuitCode?.let { Suit.fromCode(it) },
            isTrumpRevealed = snap.isTrumpRevealed,
            trumpRevealedBySeat = snap.trumpRevealedBySeat,
            pairBonusTeam = snap.pairBonusTeam,
            hasHiddenTrump = (phase == GamePhase.PLAYING_TRICKS || phase == GamePhase.BIDDING_PHASE_2) && !snap.isTrumpRevealed,
            currentTrick = snap.currentTrick.mapNotNull { tc ->
                PlayingCard.fromId(tc.cardId)?.let { card ->
                    TrickCard(tc.seatIndex, card, tc.playedWithTrumpRevealed)
                }
            },
            lastTrickWinnerSeat = snap.lastTrickWinnerSeat,
            trickPendingResolution = snap.trickPendingResolution,
            tricksCompleted = snap.tricksCompleted,
            teamAPoints = snap.teamAPoints,
            teamBPoints = snap.teamBPoints,
            teamAMatchScore = snap.teamAMatchScore,
            teamBMatchScore = snap.teamBMatchScore,
            statusMessage = snap.statusMessage,
            roundHistory = snap.roundHistory.map {
                com.example.game.RoundHistoryEntry(
                    roundNumber = it.roundNumber,
                    bidderSeat = it.bidderSeat,
                    bidderName = it.bidderName,
                    bidderTeam = it.bidderTeam,
                    bidAmount = it.bidAmount,
                    effectiveTarget = it.effectiveTarget,
                    multiplier = it.multiplier,
                    trumpSuit = Suit.fromCode(it.trumpSuitCode),
                    teamAPoints = it.teamAPoints,
                    teamBPoints = it.teamBPoints,
                    pairBonusTeam = it.pairBonusTeam,
                    bidderWon = it.bidderWon,
                    matchDeltaA = it.matchDeltaA,
                    matchDeltaB = it.matchDeltaB,
                    tricks = it.tricks.map(::fromNetworkTrick)
                )
            },
            currentRoundBids = snap.currentRoundBids.mapNotNull { entry ->
                val kind = com.example.game.BidActionKind.entries.firstOrNull { it.name == entry.actionName }
                    ?: return@mapNotNull null
                com.example.game.BidHistoryEntry(
                    roundNumber = entry.roundNumber,
                    stage = entry.stage,
                    seatIndex = entry.seatIndex,
                    playerName = entry.playerName,
                    teamIndex = entry.teamIndex,
                    action = kind,
                    amount = entry.amount
                )
            },
            currentRoundTricks = snap.currentRoundTricks.map(::fromNetworkTrick),
            winningTeam = snap.winningTeam
        )
    }
}
