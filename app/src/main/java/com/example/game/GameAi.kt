package com.example.game

object GameAi {

    fun chooseBid(state: GameState, seatIndex: Int): Int? {
        val seat = state.seats.getOrNull(seatIndex) ?: return null
        val ruleSet = state.ruleSet
        val hand = seat.hand
        val bestSuit = chooseBestTrumpSuit(hand, ruleSet)
        val suitCards = hand.filter { it.suit == bestSuit }

        val cardPoints = hand.sumOf { it.points(ruleSet) }
        val trumpSuitStrength = suitCards.sumOf { card ->
            when (card.rank) {
                Rank.JACK -> 4
                Rank.NINE -> 3
                Rank.ACE -> 2
                Rank.TEN -> 2
                Rank.EIGHT -> if (ruleSet == RuleSet.EXPANDED_32) 2 else 0
                else -> 1
            }
        }

        val estimatedMax = when (ruleSet) {
            RuleSet.STANDARD_29 -> {
                val base = 14 + (cardPoints * 0.9).toInt() + (suitCards.size * 1.5).toInt() + (trumpSuitStrength / 3)
                base.coerceIn(15, 25)
            }
            RuleSet.EXPANDED_32 -> {
                val base = 17 + (cardPoints * 0.9).toInt() + (suitCards.size * 1.6).toInt() + (trumpSuitStrength / 3)
                base.coerceIn(18, 29)
            }
        }

        val difficultyBonus = if (state.config.aiDifficulty == AiDifficulty.SHARP) 1 else 0
        val cap = (estimatedMax + difficultyBonus).coerceAtMost(ruleSet.maxPoints - 2)
        val minRequired = state.minLegalBid()

        // Don't overbid partner unnecessarily unless hand is very strong
        val partnerWinning = state.highestBidderSeat?.let {
            state.seats.getOrNull(it)?.teamIndex == seat.teamIndex
        } == true

        if (partnerWinning && state.highestBid >= ruleSet.minBid && cap <= state.highestBid + 2) {
            return null
        }

        return if (cap >= minRequired && (suitCards.size >= 2 || cardPoints >= 4)) {
            minRequired
        } else {
            null
        }
    }

    fun shouldDouble(state: GameState, seatIndex: Int): Boolean {
        if (!state.canSeatDouble(seatIndex)) return false
        val seat = state.seats.getOrNull(seatIndex) ?: return false
        val handPoints = seat.hand.sumOf { it.points(state.ruleSet) }
        val jacks = seat.hand.count { it.rank == Rank.JACK }
        return state.bidMultiplier == 1 &&
            state.config.aiDifficulty == AiDifficulty.SHARP &&
            (handPoints >= 8 || jacks >= 2) &&
            state.highestBid >= state.ruleSet.minBid + 4
    }

    fun chooseBestTrumpSuit(hand: List<PlayingCard>, ruleSet: RuleSet): Suit {
        return Suit.entries.maxByOrNull { suit ->
            val ofSuit = hand.filter { it.suit == suit }
            val countScore = ofSuit.size * 10
            val pointScore = ofSuit.sumOf { it.points(ruleSet) * 4 }
            val hasJack = if (ofSuit.any { it.rank == Rank.JACK }) 12 else 0
            val hasNine = if (ofSuit.any { it.rank == Rank.NINE }) 8 else 0
            countScore + pointScore + hasJack + hasNine
        } ?: Suit.SPADES
    }

    fun shouldRevealTrump(state: GameState, seatIndex: Int): Boolean {
        if (!state.canRevealTrump(seatIndex)) return false
        val seat = state.seats.getOrNull(seatIndex) ?: return false
        val trick = state.currentTrick
        val trickPoints = trick.sumOf { it.card.points(state.ruleSet) }
        val currentWinner = GameEngine.determineTrickWinner(trick, state.trumpSuit, state.ruleSet)
        val partnerWinning = state.seats.getOrNull(currentWinner)?.teamIndex == seat.teamIndex

        if (partnerWinning && trickPoints < 3) return false
        val trump = state.trumpSuit ?: return false
        val hasTrump = seat.hand.any { it.suit == trump }
        return hasTrump && (!partnerWinning || trickPoints >= 2)
    }

    fun chooseCardToPlay(state: GameState, seatIndex: Int): PlayingCard {
        val legal = state.legalCardsForSeat(seatIndex)
        if (legal.size == 1) return legal.first()

        val ruleSet = state.ruleSet
        val seat = state.seats[seatIndex]
        val trick = state.currentTrick

        // Leading the trick
        if (trick.isEmpty()) {
            val trump = if (state.isTrumpRevealed) state.trumpSuit else null
            // Lead strong non-trump card (Jack/9) or lowest 0-pt card if weak
            val nonTrumpJacks = legal.filter { it.suit != trump && it.rank == Rank.JACK }
            if (nonTrumpJacks.isNotEmpty()) return nonTrumpJacks.first()

            val nonTrump = legal.filter { it.suit != trump }
            val pool = if (nonTrump.isNotEmpty()) nonTrump else legal
            return if (state.config.aiDifficulty == AiDifficulty.SHARP) {
                pool.maxByOrNull { it.strength(ruleSet) } ?: legal.first()
            } else {
                pool.minByOrNull { it.points(ruleSet) * 10 + it.strength(ruleSet) } ?: legal.first()
            }
        }

        // Following in a trick
        val ledSuit = trick.first().card.suit
        val currentWinner = GameEngine.determineTrickWinner(trick, state.trumpSuit, ruleSet)
        val partnerWinning = state.seats.getOrNull(currentWinner)?.teamIndex == seat.teamIndex
        val trump = if (state.isTrumpRevealed) state.trumpSuit else null

        if (partnerWinning) {
            // Partner is winning: feed high-point card if safe, otherwise dump lowest
            return if (state.config.aiDifficulty == AiDifficulty.SHARP && trick.size >= ruleSet.playerCount - 1) {
                legal.maxByOrNull { it.points(ruleSet) } ?: legal.first()
            } else {
                legal.minByOrNull { it.strength(ruleSet) } ?: legal.first()
            }
        }

        // Opponents are winning: try to win with minimal winning card
        val winningCandidates = legal.filter { candidate ->
            val simulated = trick + TrickCard(seatIndex, candidate, state.isTrumpRevealed)
            GameEngine.determineTrickWinner(simulated, state.trumpSuit, ruleSet) == seatIndex
        }

        if (winningCandidates.isNotEmpty()) {
            // Prefer winning with non-trump over spending a trump if possible
            val nonTrumpWinners = winningCandidates.filter { it.suit != trump }
            val pool = if (nonTrumpWinners.isNotEmpty()) nonTrumpWinners else winningCandidates
            return pool.minByOrNull { it.strength(ruleSet) } ?: winningCandidates.first()
        }

        // Cannot win: throw away lowest-point card (and avoid throwing trumps)
        val nonTrump = legal.filter { it.suit != trump && it.suit != ledSuit }
        val dumpPool = if (nonTrump.isNotEmpty()) nonTrump else legal
        return dumpPool.minByOrNull { it.points(ruleSet) * 20 + it.strength(ruleSet) } ?: legal.first()
    }
}
