package com.example.game

import java.util.UUID
import kotlin.random.Random

object GameEngine {

    fun createSeats(
        ruleSet: RuleSet,
        localPlayerName: String,
        humanPeers: List<Pair<String, String>> = emptyList(), // (peerId, name)
        localAvatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID,
        humanPeerAvatars: Map<String, String> = emptyMap()
    ): List<PlayerSeat> {
        val botNames = listOf("Aarav", "Meera", "Vikram", "Diya", "Kabir", "Naina")
        val resolvedLocalAvatar = AvatarCatalog.sanitizeId(localAvatarId)
        val seats = mutableListOf<PlayerSeat>()
        for (i in 0 until ruleSet.playerCount) {
            val teamIndex = i % 2
            when {
                i == 0 -> seats.add(
                    PlayerSeat(
                        index = 0,
                        name = localPlayerName.ifBlank { "You" },
                        teamIndex = teamIndex,
                        isHuman = true,
                        isLocalUser = true,
                        avatarId = resolvedLocalAvatar
                    )
                )
                i - 1 < humanPeers.size -> {
                    val (peerId, peerName) = humanPeers[i - 1]
                    val peerAvatar = AvatarCatalog.sanitizeId(
                        humanPeerAvatars[peerId] ?: AvatarCatalog.resolve(null, peerName).id
                    )
                    seats.add(
                        PlayerSeat(
                            index = i,
                            name = peerName,
                            teamIndex = teamIndex,
                            isHuman = true,
                            isLocalUser = false,
                            peerId = peerId,
                            avatarId = peerAvatar
                        )
                    )
                }
                else -> seats.add(
                    PlayerSeat(
                        index = i,
                        name = "${botNames[i % botNames.size]} (AI)",
                        teamIndex = teamIndex,
                        isHuman = false,
                        isLocalUser = false,
                        avatarId = AvatarCatalog.botAvatarFor(i)
                    )
                )
            }
        }
        return seats
    }

    fun startNewMatch(
        config: MatchConfig,
        seats: List<PlayerSeat>,
        random: Random = Random.Default
    ): GameState {
        val initial = GameState(
            matchId = UUID.randomUUID().toString(),
            config = config,
            roundNumber = 1,
            dealerSeat = 0,
            seats = seats
        )
        return dealPhase1(initial, random)
    }

    fun dealPhase1(state: GameState, random: Random = Random.Default): GameState {
        val ruleSet = state.ruleSet
        val deck = PlayingCard.buildDeck(ruleSet).shuffled(random)
        val firstCount = ruleSet.firstDealCount
        var cursor = 0
        val dealtSeats = state.seats.map { seat ->
            val cards = sortHand(deck.subList(cursor, cursor + firstCount), ruleSet)
            cursor += firstCount
            seat.copy(
                hand = cards,
                hasPassedPhase1 = false,
                hasPassedPhase2 = false,
                lastActionLabel = ""
            )
        }
        val remaining = deck.subList(cursor, deck.size)
        val firstTurn = (state.dealerSeat + 1) % ruleSet.playerCount

        return state.copy(
            phase = GamePhase.BIDDING_PHASE_1,
            seats = dealtSeats,
            remainingDeck = remaining,
            currentTurnSeat = firstTurn,
            highestBid = 0,
            highestBidderSeat = null,
            phase1WinnerSeat = null,
            bidMultiplier = 1,
            trumpSuit = null,
            isTrumpRevealed = false,
            trumpRevealedBySeat = null,
            pairBonusTeam = null,
            currentTrick = emptyList(),
            lastCompletedTrick = emptyList(),
            lastTrickWinnerSeat = null,
            trickPendingResolution = false,
            tricksCompleted = 0,
            teamAPoints = 0,
            teamBPoints = 0,
            currentRoundBids = emptyList(),
            currentRoundTricks = emptyList(),
            statusMessage = "Round ${state.roundNumber}: Phase 1 Deal (${firstCount} cards). Bid for trump!"
        )
    }

    fun submitBid(state: GameState, seatIndex: Int, bidAmount: Int?): GameState {
        if (state.phase != GamePhase.BIDDING_PHASE_1 && state.phase != GamePhase.BIDDING_PHASE_2) return state
        if (state.currentTurnSeat != seatIndex) return state

        val isPhase1 = state.phase == GamePhase.BIDDING_PHASE_1
        val ruleSet = state.ruleSet
        val seat = state.seats.getOrNull(seatIndex) ?: return state

        val updatedSeats = state.seats.toMutableList()
        var newBid = state.highestBid
        var newBidder = state.highestBidderSeat
        var message: String

        if (bidAmount == null) {
            updatedSeats[seatIndex] = if (isPhase1) {
                seat.copy(hasPassedPhase1 = true, lastActionLabel = "Pass")
            } else {
                seat.copy(hasPassedPhase2 = true, lastActionLabel = "Pass")
            }
            message = "${seat.name} passed."
        } else {
            val minRequired = state.minLegalBid()
            val clampedBid = bidAmount.coerceIn(minRequired, ruleSet.maxPoints)
            if (clampedBid <= state.highestBid && state.highestBid > 0) return state
            newBid = clampedBid
            newBidder = seatIndex
            updatedSeats[seatIndex] = seat.copy(lastActionLabel = "Bid $clampedBid")
            message = "${seat.name} bid $clampedBid!"
        }

        val bidEntry = BidHistoryEntry(
            roundNumber = state.roundNumber,
            stage = if (isPhase1) 1 else 2,
            seatIndex = seatIndex,
            playerName = seat.name,
            teamIndex = seat.teamIndex,
            action = if (bidAmount == null) BidActionKind.PASS else BidActionKind.BID,
            amount = if (bidAmount == null) null else newBid
        )
        val updatedBids = state.currentRoundBids + bidEntry

        // Check if bidding phase is complete
        if (isPhase1) {
            val activeCount = updatedSeats.count { !it.hasPassedPhase1 }
            if (newBidder == null && activeCount == 0) {
                // Everyone passed with 0 bids: redeal Phase 1 cleanly
                return dealPhase1(
                    state.copy(
                        dealerSeat = (state.dealerSeat + 1) % ruleSet.playerCount,
                        seats = updatedSeats
                    )
                ).copy(statusMessage = "All passed! Redealing Round ${state.roundNumber}...")
            }

            if (newBidder != null && activeCount <= 1) {
                // Phase 1 winner chooses hidden trump suit
                return state.copy(
                    phase = GamePhase.CHOOSING_TRUMP_1,
                    seats = updatedSeats,
                    highestBid = newBid,
                    highestBidderSeat = newBidder,
                    phase1WinnerSeat = newBidder,
                    currentTurnSeat = newBidder,
                    currentRoundBids = updatedBids,
                    statusMessage = "${updatedSeats[newBidder].name} won Phase 1 ($newBid). Choosing hidden trump..."
                )
            }

            val nextTurn = nextEligibleBidder(updatedSeats, seatIndex, isPhase1 = true, currentWinner = newBidder)
            if (nextTurn == null && newBidder != null) {
                return state.copy(
                    phase = GamePhase.CHOOSING_TRUMP_1,
                    seats = updatedSeats,
                    highestBid = newBid,
                    highestBidderSeat = newBidder,
                    phase1WinnerSeat = newBidder,
                    currentTurnSeat = newBidder,
                    currentRoundBids = updatedBids,
                    statusMessage = "${updatedSeats[newBidder].name} won Phase 1 ($newBid). Choosing hidden trump..."
                )
            }
            return state.copy(
                seats = updatedSeats,
                highestBid = newBid,
                highestBidderSeat = newBidder,
                currentTurnSeat = nextTurn ?: seatIndex,
                currentRoundBids = updatedBids,
                statusMessage = message
            )
        } else {
            // BIDDING_PHASE_2 (Final bidding round after second deal)
            val activeCount = updatedSeats.count { !it.hasPassedPhase2 && it.index != newBidder }
            if (activeCount == 0 || newBid >= ruleSet.maxPoints) {
                return finishPhase2Bidding(
                    state.copy(
                        seats = updatedSeats,
                        highestBid = newBid,
                        highestBidderSeat = newBidder,
                        currentRoundBids = updatedBids
                    )
                )
            }
            val nextTurn = nextEligibleBidder(updatedSeats, seatIndex, isPhase1 = false, currentWinner = newBidder)
            if (nextTurn == null) {
                return finishPhase2Bidding(
                    state.copy(
                        seats = updatedSeats,
                        highestBid = newBid,
                        highestBidderSeat = newBidder,
                        currentRoundBids = updatedBids
                    )
                )
            }
            return state.copy(
                seats = updatedSeats,
                highestBid = newBid,
                highestBidderSeat = newBidder,
                currentTurnSeat = nextTurn,
                currentRoundBids = updatedBids,
                statusMessage = message
            )
        }
    }

    fun submitDouble(state: GameState, seatIndex: Int): GameState {
        if (!state.canSeatDouble(seatIndex)) return state
        val seat = state.seats[seatIndex]
        val newMultiplier = if (state.bidMultiplier == 1) 2 else 4
        val actionText = if (newMultiplier == 2) "Double 2x" else "Redouble 4x"
        val updatedSeats = state.seats.toMutableList()
        updatedSeats[seatIndex] = seat.copy(hasPassedPhase2 = true, lastActionLabel = actionText)

        val doubleEntry = BidHistoryEntry(
            roundNumber = state.roundNumber,
            stage = 2,
            seatIndex = seatIndex,
            playerName = seat.name,
            teamIndex = seat.teamIndex,
            action = if (newMultiplier == 2) BidActionKind.DOUBLE else BidActionKind.REDOUBLE,
            amount = state.highestBid
        )
        val nextTurn = nextEligibleBidder(updatedSeats, seatIndex, isPhase1 = false, currentWinner = state.highestBidderSeat)
        val updatedState = state.copy(
            seats = updatedSeats,
            bidMultiplier = newMultiplier,
            currentRoundBids = state.currentRoundBids + doubleEntry,
            statusMessage = "${seat.name} called $actionText!"
        )
        return if (nextTurn == null) {
            finishPhase2Bidding(updatedState)
        } else {
            updatedState.copy(currentTurnSeat = nextTurn)
        }
    }

    fun selectTrump(state: GameState, seatIndex: Int, suit: Suit): GameState {
        if (state.currentTurnSeat != seatIndex) return state
        return when (state.phase) {
            GamePhase.CHOOSING_TRUMP_1 -> {
                val withTrump = state.copy(
                    trumpSuit = suit,
                    isTrumpRevealed = false,
                    statusMessage = "${state.seats[seatIndex].name} set hidden trump. Dealing remaining cards..."
                )
                dealPhase2(withTrump)
            }
            GamePhase.CHOOSING_TRUMP_2 -> {
                val firstLead = (state.dealerSeat + 1) % state.ruleSet.playerCount
                state.copy(
                    phase = GamePhase.PLAYING_TRICKS,
                    trumpSuit = suit,
                    isTrumpRevealed = false,
                    currentTurnSeat = firstLead,
                    seats = state.seats.map { it.copy(lastActionLabel = "") },
                    statusMessage = "${state.seats[seatIndex].name} updated hidden trump! ${state.seats[firstLead].name} leads."
                )
            }
            else -> state
        }
    }

    private fun dealPhase2(state: GameState): GameState {
        val ruleSet = state.ruleSet
        val secondCount = ruleSet.secondDealCount
        var cursor = 0
        val updatedSeats = state.seats.map { seat ->
            val extra = state.remainingDeck.subList(cursor, cursor + secondCount)
            cursor += secondCount
            val combined = sortHand(seat.hand + extra, ruleSet)
            seat.copy(
                hand = combined,
                hasPassedPhase2 = seat.index == state.highestBidderSeat,
                lastActionLabel = if (seat.index == state.highestBidderSeat) "Bid ${state.highestBid}" else ""
            )
        }
        val firstPhase2Turn = nextEligibleBidder(
            updatedSeats,
            state.dealerSeat,
            isPhase1 = false,
            currentWinner = state.highestBidderSeat
        )

        val base = state.copy(
            phase = GamePhase.BIDDING_PHASE_2,
            seats = updatedSeats,
            remainingDeck = emptyList(),
            statusMessage = "Final deal (+${secondCount} cards). Final bidding round!"
        )

        return if (firstPhase2Turn == null) {
            finishPhase2Bidding(base)
        } else {
            base.copy(currentTurnSeat = firstPhase2Turn)
        }
    }

    private fun finishPhase2Bidding(state: GameState): GameState {
        val bidderSeat = state.highestBidderSeat ?: state.dealerSeat
        if (bidderSeat != state.phase1WinnerSeat) {
            return state.copy(
                phase = GamePhase.CHOOSING_TRUMP_2,
                currentTurnSeat = bidderSeat,
                statusMessage = "${state.seats[bidderSeat].name} won final bid (${state.highestBid}). Choosing hidden trump..."
            )
        }
        val firstLead = (state.dealerSeat + 1) % state.ruleSet.playerCount
        return state.copy(
            phase = GamePhase.PLAYING_TRICKS,
            currentTurnSeat = firstLead,
            seats = state.seats.map { it.copy(lastActionLabel = "") },
            statusMessage = "Contract: ${state.highestBid} by ${state.seats[bidderSeat].name}. ${state.seats[firstLead].name} leads!"
        )
    }

    fun revealTrump(state: GameState, seatIndex: Int): GameState {
        if (!state.canRevealTrump(seatIndex)) return state
        val trump = state.trumpSuit ?: return state
        val seat = state.seats[seatIndex]

        // Evaluate Pair (K + Q of trump) bonus at reveal time if enabled
        var pairTeam: Int? = state.pairBonusTeam
        if (state.config.pairBonusEnabled && pairTeam == null) {
            for (s in state.seats) {
                val hasK = s.hand.any { it.suit == trump && it.rank == Rank.KING }
                val hasQ = s.hand.any { it.suit == trump && it.rank == Rank.QUEEN }
                if (hasK && hasQ) {
                    pairTeam = s.teamIndex
                    break
                }
            }
        }

        val updatedSeats = state.seats.toMutableList()
        updatedSeats[seatIndex] = seat.copy(lastActionLabel = "Revealed ${trump.symbol}")
        val bonusText = if (pairTeam != null) " (Pair Bonus active!)" else ""
        return state.copy(
            seats = updatedSeats,
            isTrumpRevealed = true,
            trumpRevealedBySeat = seatIndex,
            pairBonusTeam = pairTeam,
            statusMessage = "${seat.name} revealed trump: ${trump.symbol} ${trump.displayName}!$bonusText"
        )
    }

    fun playCard(state: GameState, seatIndex: Int, card: PlayingCard): GameState {
        if (state.phase != GamePhase.PLAYING_TRICKS || state.trickPendingResolution) return state
        if (state.currentTurnSeat != seatIndex) return state
        val legal = state.legalCardsForSeat(seatIndex)
        if (card !in legal) return state

        val seat = state.seats[seatIndex]
        val updatedHand = seat.hand.filterNot { it == card }
        val updatedSeats = state.seats.toMutableList()
        updatedSeats[seatIndex] = seat.copy(
            hand = updatedHand,
            lastActionLabel = "${card.rank.shortName}${card.suit.symbol}"
        )

        val trickEntry = TrickCard(
            seatIndex = seatIndex,
            card = card,
            playedWithTrumpRevealed = state.isTrumpRevealed
        )
        val newTrick = state.currentTrick + trickEntry

        if (newTrick.size < state.ruleSet.playerCount) {
            val nextTurn = (seatIndex + 1) % state.ruleSet.playerCount
            return state.copy(
                seats = updatedSeats,
                currentTrick = newTrick,
                currentTurnSeat = nextTurn,
                statusMessage = "${seat.name} played ${card.rank.shortName}${card.suit.symbol}."
            )
        }

        // Trick complete! Mark pending resolution so UI can show all played cards cleanly
        val winner = determineTrickWinner(newTrick, state.trumpSuit, state.ruleSet)
        val winnerName = updatedSeats[winner].name
        return state.copy(
            seats = updatedSeats,
            currentTrick = newTrick,
            trickPendingResolution = true,
            lastTrickWinnerSeat = winner,
            statusMessage = "$winnerName wins the trick!"
        )
    }

    fun resolveCompletedTrick(state: GameState): GameState {
        if (!state.trickPendingResolution || state.currentTrick.size < state.ruleSet.playerCount) {
            return state
        }
        val ruleSet = state.ruleSet
        val winnerSeat = determineTrickWinner(state.currentTrick, state.trumpSuit, ruleSet)
        val winnerTeam = state.seats[winnerSeat].teamIndex
        val tricksDone = state.tricksCompleted + 1
        val isLastTrick = tricksDone >= ruleSet.cardsPerPlayer

        val cardPoints = state.currentTrick.sumOf { it.card.points(ruleSet) }
        val totalTrickPoints = cardPoints + if (isLastTrick) ruleSet.lastTrickBonus else 0

        val newTeamAPoints = state.teamAPoints + if (winnerTeam == 0) totalTrickPoints else 0
        val newTeamBPoints = state.teamBPoints + if (winnerTeam == 1) totalTrickPoints else 0

        val trickHistoryEntry = TrickHistoryEntry(
            roundNumber = state.roundNumber,
            trickNumber = tricksDone,
            winnerSeatIndex = winnerSeat,
            winnerName = state.seats[winnerSeat].name,
            winnerTeam = winnerTeam,
            pointsWon = totalTrickPoints,
            plays = state.currentTrick.map { tc ->
                val playSeat = state.seats[tc.seatIndex]
                TrickPlayRecord(
                    seatIndex = tc.seatIndex,
                    playerName = playSeat.name,
                    teamIndex = playSeat.teamIndex,
                    card = tc.card,
                    playedWithTrumpRevealed = tc.playedWithTrumpRevealed
                )
            }
        )
        val updatedRoundTricks = state.currentRoundTricks + trickHistoryEntry

        if (isLastTrick) {
            return scoreRound(
                state.copy(
                    lastCompletedTrick = state.currentTrick,
                    currentTrick = emptyList(),
                    trickPendingResolution = false,
                    tricksCompleted = tricksDone,
                    teamAPoints = newTeamAPoints,
                    teamBPoints = newTeamBPoints,
                    lastTrickWinnerSeat = winnerSeat,
                    currentRoundTricks = updatedRoundTricks
                )
            )
        }

        return state.copy(
            lastCompletedTrick = state.currentTrick,
            currentTrick = emptyList(),
            trickPendingResolution = false,
            tricksCompleted = tricksDone,
            teamAPoints = newTeamAPoints,
            teamBPoints = newTeamBPoints,
            currentTurnSeat = winnerSeat,
            lastTrickWinnerSeat = winnerSeat,
            currentRoundTricks = updatedRoundTricks,
            seats = state.seats.map { it.copy(lastActionLabel = "") },
            statusMessage = "${state.seats[winnerSeat].name} won the trick (+$totalTrickPoints pts) and leads next."
        )
    }

    private fun scoreRound(state: GameState): GameState {
        val bidderSeat = state.highestBidderSeat ?: 0
        val bidderTeam = state.seats[bidderSeat].teamIndex
        val effectiveTarget = state.effectiveBidTarget()
        val bidderPoints = if (bidderTeam == 0) state.teamAPoints else state.teamBPoints
        val bidderWon = bidderPoints >= effectiveTarget
        val pointDelta = state.bidMultiplier

        val deltaA = when {
            bidderTeam == 0 && bidderWon -> pointDelta
            bidderTeam == 0 && !bidderWon -> -pointDelta
            bidderTeam == 1 && !bidderWon -> pointDelta
            else -> 0
        }
        val deltaB = when {
            bidderTeam == 1 && bidderWon -> pointDelta
            bidderTeam == 1 && !bidderWon -> -pointDelta
            bidderTeam == 0 && !bidderWon -> pointDelta
            else -> 0
        }

        val newMatchA = state.teamAMatchScore + deltaA
        val newMatchB = state.teamBMatchScore + deltaB
        val trump = state.trumpSuit ?: Suit.SPADES

        val entry = RoundHistoryEntry(
            roundNumber = state.roundNumber,
            bidderSeat = bidderSeat,
            bidderName = state.seats[bidderSeat].name,
            bidderTeam = bidderTeam,
            bidAmount = state.highestBid,
            effectiveTarget = effectiveTarget,
            multiplier = state.bidMultiplier,
            trumpSuit = trump,
            teamAPoints = state.teamAPoints,
            teamBPoints = state.teamBPoints,
            pairBonusTeam = state.pairBonusTeam,
            bidderWon = bidderWon,
            matchDeltaA = deltaA,
            matchDeltaB = deltaB,
            tricks = state.currentRoundTricks
        )

        val target = state.config.targetMatchPoints
        val matchWinner = when {
            newMatchA >= target || newMatchB <= -target -> 0
            newMatchB >= target || newMatchA <= -target -> 1
            else -> null
        }

        val summaryMsg = if (bidderWon) {
            "Round ${state.roundNumber}: Team ${if (bidderTeam == 0) "A" else "B"} made $bidderPoints/$effectiveTarget (+$pointDelta match pt)!"
        } else {
            "Round ${state.roundNumber}: Team ${if (bidderTeam == 0) "A" else "B"} set at $bidderPoints/$effectiveTarget!"
        }

        return state.copy(
            phase = if (matchWinner != null) GamePhase.MATCH_COMPLETE else GamePhase.ROUND_COMPLETE,
            teamAMatchScore = newMatchA,
            teamBMatchScore = newMatchB,
            roundHistory = state.roundHistory + entry,
            winningTeam = matchWinner,
            statusMessage = summaryMsg
        )
    }

    fun startNextRound(state: GameState, random: Random = Random.Default): GameState {
        val nextDealer = (state.dealerSeat + 1) % state.ruleSet.playerCount
        return dealPhase1(
            state.copy(
                roundNumber = state.roundNumber + 1,
                dealerSeat = nextDealer
            ),
            random
        )
    }

    fun determineTrickWinner(
        trick: List<TrickCard>,
        trumpSuit: Suit?,
        ruleSet: RuleSet
    ): Int {
        if (trick.isEmpty()) return 0
        val ledSuit = trick.first().card.suit
        val activeTrumps = if (trumpSuit != null) {
            trick.filter { it.playedWithTrumpRevealed && it.card.suit == trumpSuit }
        } else {
            emptyList()
        }
        val winningPool = if (activeTrumps.isNotEmpty()) {
            activeTrumps
        } else {
            trick.filter { it.card.suit == ledSuit }
        }
        return winningPool.maxByOrNull { it.card.strength(ruleSet) }?.seatIndex ?: trick.first().seatIndex
    }

    private fun nextEligibleBidder(
        seats: List<PlayerSeat>,
        fromSeat: Int,
        isPhase1: Boolean,
        currentWinner: Int?
    ): Int? {
        val count = seats.size
        for (offset in 1..count) {
            val idx = (fromSeat + offset) % count
            val seat = seats[idx]
            val passed = if (isPhase1) seat.hasPassedPhase1 else seat.hasPassedPhase2
            if (!passed && idx != currentWinner) {
                return idx
            }
        }
        return null
    }

    fun sortHand(hand: List<PlayingCard>, ruleSet: RuleSet): List<PlayingCard> {
        return hand.sortedWith(
            compareBy<PlayingCard> { it.suit.ordinal }
                .thenByDescending { it.strength(ruleSet) }
        )
    }
}
