package com.example

import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.MatchConfig
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.game.RuleSet
import com.example.game.Suit
import com.example.multiplayer.MultiplayerCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun `4-player 29 deck has 32 cards and 28 card points plus 1 last trick`() {
        val deck = PlayingCard.buildDeck(RuleSet.STANDARD_29)
        assertEquals(32, deck.size)
        val totalCardPoints = deck.sumOf { it.points(RuleSet.STANDARD_29) }
        assertEquals(28, totalCardPoints)
        assertEquals(29, totalCardPoints + RuleSet.STANDARD_29.lastTrickBonus)
        assertEquals(0, Rank.EIGHT.points(RuleSet.STANDARD_29))
    }

    @Test
    fun `6-player 32 deck has 36 cards with 5 instead of 6, 32 total points, and min bid 20`() {
        assertEquals(16, RuleSet.STANDARD_29.minBid)
        assertEquals(20, RuleSet.EXPANDED_32.minBid)

        val deck = PlayingCard.buildDeck(RuleSet.EXPANDED_32)
        assertEquals(36, deck.size)
        assertTrue(deck.any { it.rank == Rank.FIVE })
        assertTrue(deck.none { it.rank.shortName == "6" })

        val totalCardPoints = deck.sumOf { it.points(RuleSet.EXPANDED_32) }
        assertEquals(32, totalCardPoints)
        assertEquals(1, Rank.EIGHT.points(RuleSet.EXPANDED_32))
        assertTrue(Rank.ACE.strength(RuleSet.EXPANDED_32) > Rank.TEN.strength(RuleSet.EXPANDED_32))
        assertTrue(Rank.TEN.strength(RuleSet.EXPANDED_32) > Rank.EIGHT.strength(RuleSet.EXPANDED_32))
        assertTrue(Rank.EIGHT.strength(RuleSet.EXPANDED_32) > Rank.KING.strength(RuleSet.EXPANDED_32))
        assertTrue(Rank.SEVEN.strength(RuleSet.EXPANDED_32) > Rank.FIVE.strength(RuleSet.EXPANDED_32))
    }

    @Test
    fun `6-player 32 deals 4 cards in phase 1 then 2 cards for final bidding round`() {
        val config = MatchConfig(ruleSet = RuleSet.EXPANDED_32)
        val seats = GameEngine.createSeats(RuleSet.EXPANDED_32, "Host")
        var state = GameEngine.startNewMatch(config, seats, Random(42))

        assertEquals(GamePhase.BIDDING_PHASE_1, state.phase)
        assertEquals(6, state.seats.size)
        assertEquals(20, state.minLegalBid())
        assertTrue(state.seats.all { it.hand.size == 4 })
        assertEquals(12, state.remainingDeck.size)

        // Seat 1 bids 20, seats 2..5 and 0 pass
        state = GameEngine.submitBid(state, 1, 20)
        state = GameEngine.submitBid(state, 2, null)
        state = GameEngine.submitBid(state, 3, null)
        state = GameEngine.submitBid(state, 4, null)
        state = GameEngine.submitBid(state, 5, null)
        state = GameEngine.submitBid(state, 0, null)

        assertEquals(GamePhase.CHOOSING_TRUMP_1, state.phase)
        assertEquals(1, state.highestBidderSeat)
        assertEquals(20, state.highestBid)

        // Choose hidden trump -> deals 2 more cards to each player (6 total) -> enters final bidding
        state = GameEngine.selectTrump(state, 1, Suit.HEARTS)
        assertEquals(GamePhase.BIDDING_PHASE_2, state.phase)
        assertTrue(state.seats.all { it.hand.size == 6 })
        assertFalse(state.isTrumpRevealed)
        assertEquals(Suit.HEARTS, state.trumpSuit)
    }

    @Test
    fun `snapshot sanitization hides trump from non-declarers and hides other hands`() {
        val config = MatchConfig(ruleSet = RuleSet.STANDARD_29)
        val seats = GameEngine.createSeats(RuleSet.STANDARD_29, "Host")
        var state = GameEngine.startNewMatch(config, seats, Random(7))
        state = GameEngine.submitBid(state, 1, 16)
        state = GameEngine.submitBid(state, 2, null)
        state = GameEngine.submitBid(state, 3, null)
        state = GameEngine.submitBid(state, 0, null)
        state = GameEngine.selectTrump(state, 1, Suit.SPADES)

        val declarerSnapshot = MultiplayerCodec.toSnapshot(state, recipientSeatIndex = 1)
        val opponentSnapshot = MultiplayerCodec.toSnapshot(state, recipientSeatIndex = 0)

        assertEquals("S", declarerSnapshot.visibleTrumpSuitCode)
        assertNull(opponentSnapshot.visibleTrumpSuitCode)
        assertEquals(8, opponentSnapshot.recipientHandIds.size)

        val reconstructed = MultiplayerCodec.fromSnapshot(opponentSnapshot)
        assertNull(reconstructed.trumpSuit)
        assertNotNull(reconstructed.seats[0].hand.firstOrNull())
        assertTrue(reconstructed.seats[1].hand.isEmpty())
    }

    @Test
    fun `trick history records chronological card plays and archives into round history`() {
        val config = MatchConfig(ruleSet = RuleSet.STANDARD_29, targetMatchPoints = 6)
        val seats = GameEngine.createSeats(RuleSet.STANDARD_29, "Host")
        var state = GameEngine.startNewMatch(config, seats, Random(12))

        // Phase 1 bidding
        state = GameEngine.submitBid(state, 1, 16)
        state = GameEngine.submitBid(state, 2, null)
        state = GameEngine.submitBid(state, 3, null)
        state = GameEngine.submitBid(state, 0, null)
        state = GameEngine.selectTrump(state, 1, Suit.SPADES)
        assertEquals(GamePhase.BIDDING_PHASE_2, state.phase)

        // Complete Phase 2 final bidding passes
        while (state.phase == GamePhase.BIDDING_PHASE_2) {
            state = GameEngine.submitBid(state, state.currentTurnSeat, null)
        }

        assertEquals(GamePhase.PLAYING_TRICKS, state.phase)
        assertTrue(state.currentRoundTricks.isEmpty())

        // Play all 8 tricks chronologically using legal cards
        for (trickIdx in 1..8) {
            val expectedOrderSeats = mutableListOf<Int>()
            val expectedCards = mutableListOf<PlayingCard>()
            repeat(4) {
                val turnSeat = state.currentTurnSeat
                val chosenCard = state.legalCardsForSeat(turnSeat).first()
                expectedOrderSeats.add(turnSeat)
                expectedCards.add(chosenCard)
                state = GameEngine.playCard(state, turnSeat, chosenCard)
            }
            assertTrue(state.trickPendingResolution)
            state = GameEngine.resolveCompletedTrick(state)

            if (trickIdx < 8) {
                assertEquals(trickIdx, state.currentRoundTricks.size)
                val logged = state.currentRoundTricks.last()
                assertEquals(1, logged.roundNumber)
                assertEquals(trickIdx, logged.trickNumber)
                assertEquals(expectedOrderSeats, logged.plays.map { it.seatIndex })
                assertEquals(expectedCards, logged.plays.map { it.card })
            }
        }

        assertEquals(GamePhase.ROUND_COMPLETE, state.phase)
        assertEquals(1, state.roundHistory.size)
        val roundTricks = state.roundHistory.first().tricks
        assertEquals(8, roundTricks.size)
        assertEquals((1..8).toList(), roundTricks.map { it.trickNumber })

        val synced = MultiplayerCodec.fromSnapshot(MultiplayerCodec.toSnapshot(state, 0))
        assertEquals(8, synced.roundHistory.first().tricks.size)
        assertEquals(roundTricks.first().plays, synced.roundHistory.first().tricks.first().plays)

        val nextRound = GameEngine.startNextRound(state, Random(99))
        assertTrue(nextRound.currentRoundTricks.isEmpty())
        assertEquals(8, nextRound.roundHistory.first().tricks.size)
    }
}
