package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.AvatarCatalog
import com.example.game.BidActionKind
import com.example.game.BidHistoryEntry
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.MatchConfig
import com.example.game.PlayerSeat
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.game.RoundHistoryEntry
import com.example.game.RuleSet
import com.example.game.Suit
import com.example.game.TrickHistoryEntry
import com.example.game.TrickPlayRecord
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrimsonSuit
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.IvoryCard
import com.example.ui.theme.ObsidianSuit
import com.example.ui.theme.Royal29Theme
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBRuby
import com.example.ui.theme.TextMutedOnDark
import com.example.ui.theme.TextOnDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Scoreboard(
    state: GameState,
    localSeatIndex: Int = 0,
    modifier: Modifier = Modifier,
    initialTab: Int = 0
) {
    var selectedTab by remember { mutableIntStateOf(initialTab) } // 0 = Bidding, 1 = Tricks, 2 = Rounds
    val localTeam = state.seats.getOrNull(localSeatIndex)?.teamIndex ?: 0
    val canSeeTrump = state.isTrumpRevealed || state.highestBidderSeat == localSeatIndex
    val totalTricksInRound = state.ruleSet.cardsPerPlayer
    val bidderTeam = state.highestBidderSeat?.let { state.seats.getOrNull(it)?.teamIndex }
    val bidderName = state.highestBidderSeat?.let { state.seats.getOrNull(it)?.name }
    val roundGroups = remember(state.roundHistory, state.currentRoundTricks, state.roundNumber) {
        buildTrickRoundGroups(state)
    }
    val totalRecordedTricks = remember(roundGroups) {
        roundGroups.sumOf { it.tricks.size }
    }
    val seatAvatarMap = remember(state.seats) {
        state.seats.associate { it.index to it.avatarId }
    }

    val roundStatusLabel = when (state.phase) {
        GamePhase.BIDDING_PHASE_1 -> "Round ${state.roundNumber} · Phase 1 Bidding (${state.ruleSet.firstDealCount} cards)"
        GamePhase.CHOOSING_TRUMP_1 -> "Round ${state.roundNumber} · Selecting Hidden Trump"
        GamePhase.BIDDING_PHASE_2 -> "Round ${state.roundNumber} · Final Bidding (+${state.ruleSet.secondDealCount} cards)"
        GamePhase.CHOOSING_TRUMP_2 -> "Round ${state.roundNumber} · Updating Hidden Trump"
        GamePhase.PLAYING_TRICKS -> "Round ${state.roundNumber} · Trick ${state.tricksCompleted + 1} of $totalTricksInRound"
        GamePhase.ROUND_COMPLETE -> "Round ${state.roundNumber} Complete"
        GamePhase.MATCH_COMPLETE -> "Match Complete"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 620.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("scoreboard_root"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Round Status Banner
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Scoreboard · ${state.ruleSet.shortTitle}",
                    style = MaterialTheme.typography.titleLarge,
                    color = BrightGold
                )
                Text(
                    text = roundStatusLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMutedOnDark
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = EmeraldSurface,
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.trumpSuit != null && canSeeTrump) {
                        Text(
                            text = state.trumpSuit.symbol,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (state.trumpSuit.isRed) CrimsonSuit else IvoryCard,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.isTrumpRevealed) "${state.trumpSuit.displayName} Open" else "${state.trumpSuit.displayName} Secret",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrightGold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Hidden trump",
                            tint = AntiqueGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Trump Hidden",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMutedOnDark
                        )
                    }
                }
            }
        }

        // Contract & Active Status Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val contractText = if (state.highestBid > 0) {
                val mult = if (state.bidMultiplier > 1) " (${state.bidMultiplier}x)" else ""
                "Bid: ${state.effectiveBidTarget()}/${state.ruleSet.maxPoints}$mult"
            } else {
                "Min Bid: ${state.ruleSet.minBid}/${state.ruleSet.maxPoints}"
            }
            AssistChip(
                onClick = {},
                enabled = false,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Gavel,
                        contentDescription = null,
                        tint = BrightGold,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(contractText, color = TextOnDark) },
                colors = AssistChipDefaults.assistChipColors(
                    disabledContainerColor = EmeraldSurface,
                    disabledLabelColor = TextOnDark
                ),
                border = BorderStroke(1.dp, EmeraldHighlight),
                modifier = Modifier.testTag("scoreboard_contract_chip")
            )

            if (bidderName != null) {
                AssistChip(
                    onClick = {},
                    enabled = false,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Style,
                            contentDescription = null,
                            tint = if (bidderTeam == 0) TeamAGold else TeamBRuby,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "Declarer: $bidderName",
                            color = TextOnDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        disabledContainerColor = EmeraldSurface,
                        disabledLabelColor = TextOnDark
                    ),
                    border = BorderStroke(1.dp, EmeraldHighlight)
                )
            }
        }

        // Real-Time Team Points & Seat Roster Cards (adapts to 4P 2v2 and 6P 3v3)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TeamScoreCard(
                title = if (localTeam == 0) "Team A (You)" else "Team A",
                matchScore = state.teamAMatchScore,
                targetMatchScore = state.config.targetMatchPoints,
                roundPoints = state.teamAPoints,
                maxRoundPoints = state.ruleSet.maxPoints,
                isBiddingTeam = bidderTeam == 0,
                bidTarget = if (bidderTeam == 0 && state.highestBid > 0) state.effectiveBidTarget() else null,
                seats = state.seats.filter { it.teamIndex == 0 },
                currentTurnSeat = state.currentTurnSeat,
                accentColor = TeamAGold,
                modifier = Modifier
                    .weight(1f)
                    .testTag("scoreboard_team_a_card")
            )
            TeamScoreCard(
                title = if (localTeam == 1) "Team B (You)" else "Team B",
                matchScore = state.teamBMatchScore,
                targetMatchScore = state.config.targetMatchPoints,
                roundPoints = state.teamBPoints,
                maxRoundPoints = state.ruleSet.maxPoints,
                isBiddingTeam = bidderTeam == 1,
                bidTarget = if (bidderTeam == 1 && state.highestBid > 0) state.effectiveBidTarget() else null,
                seats = state.seats.filter { it.teamIndex == 1 },
                currentTurnSeat = state.currentTurnSeat,
                accentColor = TeamBRuby,
                modifier = Modifier
                    .weight(1f)
                    .testTag("scoreboard_team_b_card")
            )
        }

        // Material 3 Segmented Toggle: Bidding, Tricks, Rounds
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Gavel,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                },
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = AntiqueGold,
                    activeContentColor = EmeraldDeep,
                    inactiveContainerColor = EmeraldSurface,
                    inactiveContentColor = TextOnDark,
                    activeBorderColor = AntiqueGold,
                    inactiveBorderColor = EmeraldHighlight
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("scoreboard_tab_bidding")
            ) {
                Text(
                    text = "Bids",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Style,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                },
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = AntiqueGold,
                    activeContentColor = EmeraldDeep,
                    inactiveContainerColor = EmeraldSurface,
                    inactiveContentColor = TextOnDark,
                    activeBorderColor = AntiqueGold,
                    inactiveBorderColor = EmeraldHighlight
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("scoreboard_tab_tricks")
            ) {
                Text(
                    text = "Tricks ($totalRecordedTricks)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SegmentedButton(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                icon = {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                },
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = AntiqueGold,
                    activeContentColor = EmeraldDeep,
                    inactiveContainerColor = EmeraldSurface,
                    inactiveContentColor = TextOnDark,
                    activeBorderColor = AntiqueGold,
                    inactiveBorderColor = EmeraldHighlight
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("scoreboard_tab_rounds")
            ) {
                Text(
                    text = "Rounds (${state.roundHistory.size})",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        when (selectedTab) {
            0 -> BiddingHistorySection(state = state, seatAvatars = seatAvatarMap)
            1 -> TrickHistorySection(
                roundGroups = roundGroups,
                ruleSet = state.ruleSet,
                seatAvatars = seatAvatarMap
            )
            else -> RoundHistorySection(roundHistory = state.roundHistory)
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun TeamScoreCard(
    title: String,
    matchScore: Int,
    targetMatchScore: Int,
    roundPoints: Int,
    maxRoundPoints: Int,
    isBiddingTeam: Boolean,
    bidTarget: Int?,
    seats: List<PlayerSeat>,
    currentTurnSeat: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val matchProgress = (matchScore.toFloat() / targetMatchScore.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val pointDenom = (bidTarget ?: maxRoundPoints).coerceAtLeast(1).toFloat()
    val pointsProgress = (roundPoints.toFloat() / pointDenom).coerceIn(0f, 1f)

    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = EmeraldDeep),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isBiddingTeam) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, accentColor)
                    ) {
                        Text(
                            text = "BIDDER",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            // Match Score + Linear Progress
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Match",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMutedOnDark
                    )
                    Text(
                        text = "$matchScore / $targetMatchScore",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextOnDark,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { matchProgress },
                    color = accentColor,
                    trackColor = EmeraldHighlight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            // Round Trick Points + Linear Progress
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (bidTarget != null) "Pts (Goal $bidTarget)" else "Round Pts",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMutedOnDark
                    )
                    Text(
                        text = "$roundPoints / $maxRoundPoints",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrightGold,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { pointsProgress },
                    color = BrightGold,
                    trackColor = EmeraldHighlight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            HorizontalDivider(color = EmeraldHighlight)

            // Players on this team (2 players in 4P, 3 players in 6P)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                seats.forEach { seat ->
                    val isTurn = seat.index == currentTurnSeat
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            AvatarBadge(
                                avatarId = seat.avatarId,
                                displayName = seat.name,
                                size = 24.dp,
                                borderColor = if (isTurn) BrightGold else accentColor.copy(alpha = 0.7f),
                                isActiveTurn = isTurn,
                                isAi = !seat.isHuman
                            )
                            Text(
                                text = seat.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isTurn) BrightGold else TextOnDark,
                                fontWeight = if (isTurn) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (seat.lastActionLabel.isNotBlank()) {
                            Text(
                                text = seat.lastActionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMutedOnDark
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BiddingHistorySection(
    state: GameState,
    seatAvatars: Map<Int, String>
) {
    val bids = state.currentRoundBids
    if (bids.isNotEmpty()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 230.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(bids) { entry ->
                BidHistoryRow(
                    entry = entry,
                    avatarId = seatAvatars[entry.seatIndex] ?: AvatarCatalog.botAvatarFor(entry.seatIndex)
                )
            }
        }
    } else {
        // Check if remote/summarized seats already hold bid labels when turn-by-turn log isn't replicated
        val seatSummaries = state.seats.filter { it.lastActionLabel.isNotBlank() }
        if (seatSummaries.isNotEmpty() || state.highestBid > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.highestBid > 0 && state.highestBidderSeat != null) {
                    val declarer = state.seats.getOrNull(state.highestBidderSeat)
                    if (declarer != null) {
                        BidHistoryRow(
                            entry = BidHistoryEntry(
                                roundNumber = state.roundNumber,
                                stage = if (state.phase == GamePhase.BIDDING_PHASE_1) 1 else 2,
                                seatIndex = declarer.index,
                                playerName = declarer.name,
                                teamIndex = declarer.teamIndex,
                                action = BidActionKind.BID,
                                amount = state.highestBid
                            ),
                            avatarId = declarer.avatarId
                        )
                    }
                }
                seatSummaries.forEach { seat ->
                    if (seat.index != state.highestBidderSeat) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldDeep,
                            border = BorderStroke(1.dp, EmeraldHighlight)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AvatarBadge(
                                        avatarId = seat.avatarId,
                                        displayName = seat.name,
                                        size = 24.dp,
                                        isAi = !seat.isHuman
                                    )
                                    Text(
                                        text = seat.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextOnDark
                                    )
                                }
                                Text(
                                    text = seat.lastActionLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextMutedOnDark
                                )
                            }
                        }
                    }
                }
            }
        } else {
            EmptyHistoryCard(
                icon = Icons.Filled.Gavel,
                title = "Bidding Round ${state.roundNumber} Starting",
                subtitle = "Phase 1 (first ${state.ruleSet.firstDealCount} cards) and Phase 2 (final ${state.ruleSet.secondDealCount} cards) bids appear here live."
            )
        }
    }
}

@Composable
private fun BidHistoryRow(
    entry: BidHistoryEntry,
    avatarId: String
) {
    val teamColor = if (entry.teamIndex == 0) TeamAGold else TeamBRuby
    val stageTag = if (entry.stage == 1) "P1" else "P2"
    val actionLabel = when (entry.action) {
        BidActionKind.BID -> "Bid ${entry.amount ?: ""}"
        BidActionKind.PASS -> "Pass"
        BidActionKind.DOUBLE -> "Double 2x"
        BidActionKind.REDOUBLE -> "Redouble 4x"
    }
    val actionColor = when (entry.action) {
        BidActionKind.BID -> BrightGold
        BidActionKind.PASS -> TextMutedOnDark
        BidActionKind.DOUBLE, BidActionKind.REDOUBLE -> TeamBRuby
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EmeraldDeep,
        border = BorderStroke(1.dp, EmeraldHighlight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AntiqueGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = stageTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = BrightGold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                AvatarBadge(
                    avatarId = avatarId,
                    displayName = entry.playerName,
                    size = 24.dp,
                    borderColor = teamColor
                )
                Text(
                    text = entry.playerName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextOnDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = actionColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = actionColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

private data class TrickRoundGroup(
    val roundNumber: Int,
    val isLive: Boolean,
    val summaryLabel: String,
    val tricks: List<TrickHistoryEntry>
)

private fun buildTrickRoundGroups(state: GameState): List<TrickRoundGroup> {
    val groups = mutableListOf<TrickRoundGroup>()
    val completedRoundsSorted = state.roundHistory.sortedBy { it.roundNumber }
    completedRoundsSorted.forEach { roundEntry ->
        if (roundEntry.tricks.isNotEmpty()) {
            groups.add(
                TrickRoundGroup(
                    roundNumber = roundEntry.roundNumber,
                    isLive = false,
                    summaryLabel = "${roundEntry.tricks.size} tricks · ${roundEntry.bidderName} (${roundEntry.trumpSuit.symbol} ${roundEntry.bidAmount})",
                    tricks = roundEntry.tricks.sortedBy { it.trickNumber }
                )
            )
        }
    }
    val alreadyArchived = completedRoundsSorted.any { it.roundNumber == state.roundNumber }
    if (!alreadyArchived && state.currentRoundTricks.isNotEmpty()) {
        groups.add(
            TrickRoundGroup(
                roundNumber = state.roundNumber,
                isLive = true,
                summaryLabel = "${state.currentRoundTricks.size}/${state.ruleSet.cardsPerPlayer} tricks · In Progress",
                tricks = state.currentRoundTricks.sortedBy { it.trickNumber }
            )
        )
    }
    return groups
}

@Composable
private fun TrickHistorySection(
    roundGroups: List<TrickRoundGroup>,
    ruleSet: RuleSet,
    seatAvatars: Map<Int, String>
) {
    if (roundGroups.isEmpty()) {
        EmptyHistoryCard(
            icon = Icons.Filled.Style,
            title = "No Completed Tricks Yet",
            subtitle = "Each completed trick will appear here in chronological order showing every card played and who won it."
        )
        return
    }

    var selectedRoundFilter by remember(roundGroups.size) { mutableIntStateOf(0) } // 0 = All rounds
    val visibleGroups = remember(roundGroups, selectedRoundFilter) {
        if (selectedRoundFilter == 0) {
            roundGroups
        } else {
            roundGroups.filter { it.roundNumber == selectedRoundFilter }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (roundGroups.size > 1) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedRoundFilter == 0,
                        onClick = { selectedRoundFilter = 0 },
                        label = { Text("All Rounds") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AntiqueGold,
                            selectedLabelColor = EmeraldDeep,
                            labelColor = TextOnDark
                        )
                    )
                }
                items(roundGroups, key = { it.roundNumber }) { group ->
                    FilterChip(
                        selected = selectedRoundFilter == group.roundNumber,
                        onClick = { selectedRoundFilter = group.roundNumber },
                        label = {
                            Text(if (group.isLive) "Round ${group.roundNumber} (Live)" else "Round ${group.roundNumber}")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AntiqueGold,
                            selectedLabelColor = EmeraldDeep,
                            labelColor = TextOnDark
                        )
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp, max = 300.dp)
                .testTag("scoreboard_tricks_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            visibleGroups.forEach { group ->
                item(key = "trick_round_header_${group.roundNumber}") {
                    TrickRoundHeaderRow(group = group)
                }
                items(
                    items = group.tricks,
                    key = { "r${it.roundNumber}_t${it.trickNumber}" }
                ) { trick ->
                    TrickHistoryCard(
                        trick = trick,
                        ruleSet = ruleSet,
                        seatAvatars = seatAvatars
                    )
                }
            }
        }
    }
}

@Composable
private fun TrickRoundHeaderRow(group: TrickRoundGroup) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (group.isLive) "Round ${group.roundNumber} · Live" else "Round ${group.roundNumber}",
            style = MaterialTheme.typography.labelLarge,
            color = BrightGold,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = group.summaryLabel,
            style = MaterialTheme.typography.labelSmall,
            color = TextMutedOnDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrickHistoryCard(
    trick: TrickHistoryEntry,
    ruleSet: RuleSet,
    seatAvatars: Map<Int, String>
) {
    val winnerTeamColor = if (trick.winnerTeam == 0) TeamAGold else TeamBRuby
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EmeraldDeep,
        border = BorderStroke(1.dp, EmeraldHighlight),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trick_history_r${trick.roundNumber}_t${trick.trickNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Trick header: Trick #, Winner, Points
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AntiqueGold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "Trick ${trick.trickNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrightGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    AvatarBadge(
                        avatarId = seatAvatars[trick.winnerSeatIndex] ?: AvatarCatalog.botAvatarFor(trick.winnerSeatIndex),
                        displayName = trick.winnerName,
                        size = 20.dp,
                        borderColor = winnerTeamColor
                    )
                    Text(
                        text = "Won by ${trick.winnerName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextOnDark,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (trick.pointsWon > 0) winnerTeamColor.copy(alpha = 0.16f) else EmeraldSurface
                ) {
                    Text(
                        text = if (trick.pointsWon > 0) "+${trick.pointsWon} pts" else "0 pts",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (trick.pointsWon > 0) winnerTeamColor else TextMutedOnDark,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            HorizontalDivider(color = EmeraldHighlight.copy(alpha = 0.65f))

            // Chronological plays in 2-column grid (left-to-right, top-to-bottom order 1..N)
            val rows = trick.plays.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                var playOrder = 1
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pair.forEach { play ->
                            val currentOrder = playOrder++
                            ChronologicalPlayTile(
                                playOrder = currentOrder,
                                play = play,
                                avatarId = seatAvatars[play.seatIndex] ?: AvatarCatalog.botAvatarFor(play.seatIndex),
                                isWinningPlay = play.seatIndex == trick.winnerSeatIndex,
                                cardPoints = play.card.points(ruleSet),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChronologicalPlayTile(
    playOrder: Int,
    play: TrickPlayRecord,
    avatarId: String,
    isWinningPlay: Boolean,
    cardPoints: Int,
    modifier: Modifier = Modifier
) {
    val teamColor = if (play.teamIndex == 0) TeamAGold else TeamBRuby
    val cardColor = if (play.card.suit.isRed) CrimsonSuit else ObsidianSuit

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (isWinningPlay) EmeraldSurface else EmeraldCardSurface.copy(alpha = 0.72f),
        border = BorderStroke(
            width = if (isWinningPlay) 1.2.dp else 1.dp,
            color = if (isWinningPlay) BrightGold.copy(alpha = 0.75f) else EmeraldHighlight
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (isWinningPlay) BrightGold else EmeraldHighlight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$playOrder",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isWinningPlay) EmeraldDeep else TextMutedOnDark
                    )
                }
                AvatarBadge(
                    avatarId = avatarId,
                    displayName = play.playerName,
                    size = 18.dp,
                    borderColor = teamColor,
                    isActiveTurn = isWinningPlay
                )
                Text(
                    text = play.playerName.removeSuffix(" (AI)"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isWinningPlay) BrightGold else TextOnDark,
                    fontWeight = if (isWinningPlay) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Compact card badge
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = IvoryCard,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isWinningPlay) BrightGold else AntiqueGold.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${play.card.rank.shortName}${play.card.suit.symbol}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = cardColor
                    )
                    if (cardPoints > 0) {
                        Text(
                            text = "($cardPoints)",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = ObsidianSuit.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundHistorySection(roundHistory: List<RoundHistoryEntry>) {
    if (roundHistory.isEmpty()) {
        EmptyHistoryCard(
            icon = Icons.Filled.EmojiEvents,
            title = "No Completed Rounds Yet",
            subtitle = "Each finished hand logs the winning bid, trump suit, card points, and match score delta."
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = 230.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(roundHistory.asReversed()) { entry ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EmeraldDeep,
                border = BorderStroke(1.dp, EmeraldHighlight)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "R${entry.roundNumber} · ${entry.bidderName} (${entry.trumpSuit.symbol} ${entry.bidAmount}" +
                                (if (entry.multiplier > 1) " · ${entry.multiplier}x" else "") + ")",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextOnDark
                        )
                        Text(
                            text = "Pts A=${entry.teamAPoints} · B=${entry.teamBPoints}  |  Match Δ A ${formatSigned(entry.matchDeltaA)} / B ${formatSigned(entry.matchDeltaB)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMutedOnDark
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = (if (entry.bidderWon) BrightGold else TeamBRuby).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (entry.bidderWon) "MADE" else "SET",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (entry.bidderWon) BrightGold else TeamBRuby,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EmeraldDeep,
        border = BorderStroke(1.dp, EmeraldHighlight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = BrightGold, modifier = Modifier.size(26.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextOnDark)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextMutedOnDark)
        }
    }
}

private fun formatSigned(value: Int): String = if (value > 0) "+$value" else "$value"

@Preview(showBackground = true, backgroundColor = 0xFF06261A)
@Composable
private fun Scoreboard4PlayerPreview() {
    Royal29Theme {
        Surface(color = EmeraldCardSurface) {
            Scoreboard(
                state = GameState(
                    matchId = "prev-29",
                    config = MatchConfig(ruleSet = RuleSet.STANDARD_29, targetMatchPoints = 6),
                    roundNumber = 2,
                    phase = GamePhase.PLAYING_TRICKS,
                    seats = listOf(
                        PlayerSeat(0, "You", 0, true, true, lastActionLabel = "Bid 19"),
                        PlayerSeat(1, "Meera (AI)", 1, false, false, lastActionLabel = "Pass"),
                        PlayerSeat(2, "Vikram (AI)", 0, false, false, lastActionLabel = "Pass"),
                        PlayerSeat(3, "Diya (AI)", 1, false, false, lastActionLabel = "Double 2x")
                    ),
                    currentTurnSeat = 0,
                    highestBid = 19,
                    highestBidderSeat = 0,
                    bidMultiplier = 2,
                    trumpSuit = Suit.SPADES,
                    isTrumpRevealed = true,
                    tricksCompleted = 4,
                    teamAPoints = 12,
                    teamBPoints = 5,
                    teamAMatchScore = 2,
                    teamBMatchScore = 1,
                    currentRoundBids = listOf(
                        BidHistoryEntry(2, 1, 1, "Meera (AI)", 1, BidActionKind.PASS),
                        BidHistoryEntry(2, 1, 2, "Vikram (AI)", 0, BidActionKind.BID, 17),
                        BidHistoryEntry(2, 2, 0, "You", 0, BidActionKind.BID, 19),
                        BidHistoryEntry(2, 2, 3, "Diya (AI)", 1, BidActionKind.DOUBLE, 19)
                    )
                ),
                localSeatIndex = 0
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF06261A)
@Composable
private fun Scoreboard6PlayerPreview() {
    Royal29Theme {
        Surface(color = EmeraldCardSurface) {
            Scoreboard(
                state = GameState(
                    matchId = "prev-32",
                    config = MatchConfig(ruleSet = RuleSet.EXPANDED_32, targetMatchPoints = 8),
                    roundNumber = 3,
                    phase = GamePhase.BIDDING_PHASE_2,
                    seats = listOf(
                        PlayerSeat(0, "You", 0, true, true, lastActionLabel = "Bid 21"),
                        PlayerSeat(1, "Meera", 1, true, false, lastActionLabel = "Pass"),
                        PlayerSeat(2, "Vikram", 0, true, false, lastActionLabel = "Pass"),
                        PlayerSeat(3, "Diya (AI)", 1, false, false, lastActionLabel = "Bid 22"),
                        PlayerSeat(4, "Kabir (AI)", 0, false, false, lastActionLabel = ""),
                        PlayerSeat(5, "Naina (AI)", 1, false, false, lastActionLabel = "Pass")
                    ),
                    currentTurnSeat = 4,
                    highestBid = 22,
                    highestBidderSeat = 3,
                    trumpSuit = Suit.HEARTS,
                    isTrumpRevealed = false,
                    teamAPoints = 0,
                    teamBPoints = 0,
                    teamAMatchScore = 3,
                    teamBMatchScore = 2,
                    currentRoundBids = listOf(
                        BidHistoryEntry(3, 1, 0, "You", 0, BidActionKind.BID, 20),
                        BidHistoryEntry(3, 1, 1, "Meera", 1, BidActionKind.PASS),
                        BidHistoryEntry(3, 2, 0, "You", 0, BidActionKind.BID, 21),
                        BidHistoryEntry(3, 2, 3, "Diya (AI)", 1, BidActionKind.BID, 22)
                    )
                ),
                localSeatIndex = 0
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF06261A)
@Composable
private fun ScoreboardTricksHistoryPreview() {
    Royal29Theme {
        Surface(color = EmeraldCardSurface) {
            val sampleTrick1 = TrickHistoryEntry(
                roundNumber = 2,
                trickNumber = 1,
                winnerSeatIndex = 2,
                winnerName = "Vikram (AI)",
                winnerTeam = 0,
                pointsWon = 4,
                plays = listOf(
                    TrickPlayRecord(0, "You", 0, PlayingCard(Suit.SPADES, Rank.TEN)),
                    TrickPlayRecord(1, "Meera (AI)", 1, PlayingCard(Suit.SPADES, Rank.SEVEN)),
                    TrickPlayRecord(2, "Vikram (AI)", 0, PlayingCard(Suit.SPADES, Rank.JACK)),
                    TrickPlayRecord(3, "Diya (AI)", 1, PlayingCard(Suit.HEARTS, Rank.QUEEN))
                )
            )
            val sampleTrick2 = TrickHistoryEntry(
                roundNumber = 2,
                trickNumber = 2,
                winnerSeatIndex = 1,
                winnerName = "Meera (AI)",
                winnerTeam = 1,
                pointsWon = 3,
                plays = listOf(
                    TrickPlayRecord(2, "Vikram (AI)", 0, PlayingCard(Suit.HEARTS, Rank.ACE)),
                    TrickPlayRecord(3, "Diya (AI)", 1, PlayingCard(Suit.HEARTS, Rank.EIGHT)),
                    TrickPlayRecord(0, "You", 0, PlayingCard(Suit.HEARTS, Rank.SEVEN)),
                    TrickPlayRecord(1, "Meera (AI)", 1, PlayingCard(Suit.HEARTS, Rank.NINE))
                )
            )
            Scoreboard(
                state = GameState(
                    matchId = "prev-tricks",
                    config = MatchConfig(ruleSet = RuleSet.STANDARD_29, targetMatchPoints = 6),
                    roundNumber = 2,
                    phase = GamePhase.PLAYING_TRICKS,
                    seats = listOf(
                        PlayerSeat(0, "You", 0, true, true),
                        PlayerSeat(1, "Meera (AI)", 1, false, false),
                        PlayerSeat(2, "Vikram (AI)", 0, false, false),
                        PlayerSeat(3, "Diya (AI)", 1, false, false)
                    ),
                    currentTurnSeat = 1,
                    highestBid = 18,
                    highestBidderSeat = 0,
                    trumpSuit = Suit.CLUBS,
                    isTrumpRevealed = true,
                    tricksCompleted = 2,
                    teamAPoints = 4,
                    teamBPoints = 3,
                    teamAMatchScore = 1,
                    teamBMatchScore = 0,
                    currentRoundTricks = listOf(sampleTrick1, sampleTrick2)
                ),
                localSeatIndex = 0,
                initialTab = 1
            )
        }
    }
}
