package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.GameSoundEffect
import com.example.audio.rememberGameSoundEngine
import com.example.game.BidActionKind
import com.example.game.CardBackDesign
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.PlayerSeat
import com.example.game.PlayingCard as CardModel
import com.example.game.RuleSet
import com.example.game.Suit
import com.example.game.TableFeltTheme
import com.example.ui.components.AvatarBadge
import com.example.ui.components.CardAnimationState
import com.example.ui.components.CardBackView
import com.example.ui.components.LocalCardBackDesign
import com.example.ui.components.PlayingCard
import com.example.ui.components.Scoreboard
import com.example.ui.components.SuitPill
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrimsonSuit
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.FeltPalette
import com.example.ui.theme.IvoryCard
import com.example.ui.theme.ObsidianSuit
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBRuby
import com.example.ui.theme.TextMutedOnDark
import com.example.ui.theme.TextOnDark
import com.example.ui.theme.toPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private class TableAudioTracker(
    var initialized: Boolean = false,
    var roundNumber: Int = 0,
    var phase: GamePhase? = null,
    var bidsCount: Int = 0,
    var trickSize: Int = 0,
    var trickPendingResolution: Boolean = false,
    var lastCelebratedTrickNumber: Int = 0,
    var isTrumpRevealed: Boolean = false,
    var dealerSeat: Int = -1
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameTableScreen(
    state: GameState,
    localSeatIndex: Int,
    isRemoteClient: Boolean,
    onlineStatusBanner: String? = null,
    onDismissStatusBanner: () -> Unit = {},
    soundEnabled: Boolean = true,
    onToggleSound: () -> Unit = {},
    tableFeltTheme: TableFeltTheme = TableFeltTheme.EMERALD_BAIZE,
    cardBackDesign: CardBackDesign = CardBackDesign.EMERALD_LATTICE,
    onBid: (Int) -> Unit,
    onPass: () -> Unit,
    onDouble: () -> Unit,
    onSelectTrump: (Suit) -> Unit,
    onRevealTrump: () -> Unit,
    onPlayCard: (CardModel) -> Unit,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onLeaveTable: () -> Unit
) {
    var showLeaveDialog by remember { mutableStateOf(false) }
    var showScoreboardSheet by remember { mutableStateOf(false) }
    val soundEngine = rememberGameSoundEngine(enabled = soundEnabled)
    val soundScope = rememberCoroutineScope()
    val audioTracker = remember(state.matchId) { TableAudioTracker() }
    val felt = remember(tableFeltTheme) { tableFeltTheme.toPalette() }

    LaunchedEffect(state) {
        if (!audioTracker.initialized) {
            audioTracker.initialized = true
            audioTracker.roundNumber = state.roundNumber
            audioTracker.phase = state.phase
            audioTracker.bidsCount = state.currentRoundBids.size
            audioTracker.trickSize = state.currentTrick.size
            audioTracker.trickPendingResolution = state.trickPendingResolution
            audioTracker.lastCelebratedTrickNumber = state.tricksCompleted
            audioTracker.isTrumpRevealed = state.isTrumpRevealed
            audioTracker.dealerSeat = state.dealerSeat

            if (state.phase == GamePhase.BIDDING_PHASE_1 &&
                state.currentRoundBids.isEmpty() &&
                state.currentTrick.isEmpty() &&
                state.tricksCompleted == 0
            ) {
                val ticks = state.ruleSet.firstDealCount.coerceAtMost(4)
                soundScope.launch {
                    repeat(ticks) { idx ->
                        soundEngine?.play(
                            effect = GameSoundEffect.CARD_DEAL,
                            rate = 0.95f + idx * 0.04f,
                            volumeScale = 0.78f
                        )
                        delay(72L)
                    }
                }
            }
            return@LaunchedEffect
        }

        val roundChanged = state.roundNumber != audioTracker.roundNumber
        val redealInPhase1 = !roundChanged &&
            state.phase == GamePhase.BIDDING_PHASE_1 &&
            state.dealerSeat != audioTracker.dealerSeat &&
            state.currentRoundBids.isEmpty()
        val enteredPhase2Deal = !roundChanged &&
            audioTracker.phase == GamePhase.CHOOSING_TRUMP_1 &&
            state.phase == GamePhase.BIDDING_PHASE_2

        if (roundChanged || redealInPhase1) {
            audioTracker.bidsCount = 0
            audioTracker.trickSize = 0
            audioTracker.trickPendingResolution = false
            audioTracker.lastCelebratedTrickNumber = 0
            audioTracker.isTrumpRevealed = state.isTrumpRevealed
        }

        val dealCount = when {
            roundChanged || redealInPhase1 -> state.ruleSet.firstDealCount
            enteredPhase2Deal -> state.ruleSet.secondDealCount
            else -> 0
        }
        if (dealCount > 0) {
            val ticks = dealCount.coerceAtMost(4)
            soundScope.launch {
                repeat(ticks) { idx ->
                    soundEngine?.play(
                        effect = GameSoundEffect.CARD_DEAL,
                        rate = 0.95f + idx * 0.04f,
                        volumeScale = 0.78f
                    )
                    delay(72L)
                }
            }
        }

        // Bidding cues
        if (state.currentRoundBids.size > audioTracker.bidsCount) {
            val latestBid = state.currentRoundBids.lastOrNull()
            when (latestBid?.action) {
                BidActionKind.BID -> soundEngine?.play(GameSoundEffect.BID_PLACED)
                BidActionKind.PASS -> soundEngine?.play(GameSoundEffect.BID_PASS)
                BidActionKind.DOUBLE, BidActionKind.REDOUBLE -> soundEngine?.play(GameSoundEffect.BID_DOUBLE)
                null -> Unit
            }
        }

        // Hidden trump reveal or Phase 2 trump lock-in cue
        if (!audioTracker.isTrumpRevealed && state.isTrumpRevealed) {
            soundEngine?.play(GameSoundEffect.TRUMP_REVEAL)
        } else if (audioTracker.phase == GamePhase.CHOOSING_TRUMP_2 && state.phase == GamePhase.PLAYING_TRICKS) {
            soundEngine?.play(GameSoundEffect.TRUMP_REVEAL, rate = 0.92f, volumeScale = 0.75f)
        }

        // Card play cue
        if (state.currentTrick.size > audioTracker.trickSize) {
            soundEngine?.play(
                effect = GameSoundEffect.CARD_PLAY,
                rate = 0.96f + (state.currentTrick.size % 3) * 0.04f
            )
        }

        // Trick won cue (slightly offset after final card lands)
        val newlyPendingTrick = !audioTracker.trickPendingResolution &&
            state.trickPendingResolution &&
            (state.tricksCompleted + 1) > audioTracker.lastCelebratedTrickNumber
        val jumpedToResolvedTrick = state.tricksCompleted > audioTracker.lastCelebratedTrickNumber
        if (newlyPendingTrick || jumpedToResolvedTrick) {
            audioTracker.lastCelebratedTrickNumber = if (newlyPendingTrick) {
                state.tricksCompleted + 1
            } else {
                state.tricksCompleted
            }
            val localTeam = state.seats.getOrNull(localSeatIndex)?.teamIndex ?: 0
            val winnerTeam = state.lastTrickWinnerSeat?.let { state.seats.getOrNull(it)?.teamIndex }
            val effect = if (winnerTeam == localTeam) {
                GameSoundEffect.TRICK_WON_TEAM
            } else {
                GameSoundEffect.TRICK_WON_OPPONENT
            }
            soundScope.launch {
                delay(150L)
                soundEngine?.play(effect)
            }
        }

        // Round / match completion cue
        val wasComplete = audioTracker.phase == GamePhase.ROUND_COMPLETE ||
            audioTracker.phase == GamePhase.MATCH_COMPLETE
        val isNowComplete = state.phase == GamePhase.ROUND_COMPLETE ||
            state.phase == GamePhase.MATCH_COMPLETE
        if (!wasComplete && isNowComplete) {
            val localTeam = state.seats.getOrNull(localSeatIndex)?.teamIndex ?: 0
            val latestRound = state.roundHistory.lastOrNull()
            val wonRound = if (state.phase == GamePhase.MATCH_COMPLETE) {
                state.winningTeam == localTeam
            } else if (localTeam == 0) {
                (latestRound?.matchDeltaA ?: 0) > 0
            } else {
                (latestRound?.matchDeltaB ?: 0) > 0
            }
            soundScope.launch {
                delay(220L)
                soundEngine?.play(if (wonRound) GameSoundEffect.ROUND_WON else GameSoundEffect.ROUND_END)
            }
        }

        audioTracker.roundNumber = state.roundNumber
        audioTracker.phase = state.phase
        audioTracker.bidsCount = state.currentRoundBids.size
        audioTracker.trickSize = state.currentTrick.size
        audioTracker.trickPendingResolution = state.trickPendingResolution
        audioTracker.isTrumpRevealed = state.isTrumpRevealed
        audioTracker.dealerSeat = state.dealerSeat
    }

    BackHandler {
        showLeaveDialog = true
    }

    val minBid = state.minLegalBid()
    var selectedBidAmount by remember(state.highestBid, state.roundNumber, state.phase) {
        mutableIntStateOf(minBid)
    }
    LaunchedEffect(minBid) {
        if (selectedBidAmount < minBid) selectedBidAmount = minBid
    }

    val localSeat = state.seats.getOrNull(localSeatIndex)
    val isLocalTurn = state.currentTurnSeat == localSeatIndex && !state.trickPendingResolution
    val legalCards = remember(state, localSeatIndex) {
        state.legalCardsForSeat(localSeatIndex).toSet()
    }

    CompositionLocalProvider(LocalCardBackDesign provides cardBackDesign) {
        Scaffold(
            containerColor = felt.deep,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(felt.surface, felt.table, felt.deep),
                                center = Offset(size.width / 2f, size.height * 0.45f),
                                radius = size.maxDimension * 0.72f
                            )
                        )
                        // Subtle parlor gold table rail
                        val inset = 10.dp.toPx()
                        drawRoundRect(
                            color = felt.railAccent.copy(alpha = 0.18f),
                            topLeft = Offset(inset, inset),
                            size = androidx.compose.ui.geometry.Size(
                                size.width - inset * 2,
                                size.height - inset * 2
                            ),
                            cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Top Live Score & Contract HUD
                    TableHudBar(
                        state = state,
                        localSeatIndex = localSeatIndex,
                        felt = felt,
                        soundEnabled = soundEnabled,
                        onToggleSound = onToggleSound,
                        onOpenScoreboard = { showScoreboardSheet = true },
                        onLeaveClick = { showLeaveDialog = true }
                    )

                    // Status Strip
                    Surface(
                        color = felt.deep.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, felt.highlight),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = state.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextOnDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }

                    if (!onlineStatusBanner.isNullOrBlank()) {
                        Surface(
                            onClick = onDismissStatusBanner,
                            color = TeamBRuby.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, TeamBRuby.copy(alpha = 0.8f)),
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "$onlineStatusBanner (Tap to dismiss)",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextOnDark,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Center Felt Arena (Seats + Played Trick Cards)
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        val width = maxWidth
                        val height = maxHeight
                        val playerCount = state.ruleSet.playerCount

                        // Render opponent seats around upper/side arc (localSeat is always anchored at bottom!)
                        state.seats.forEach { seat ->
                            if (seat.index != localSeatIndex) {
                                val relativeIdx = (seat.index - localSeatIndex + playerCount) % playerCount
                                val (xFrac, yFrac) = seatNormalizedPosition(relativeIdx, playerCount)
                                val seatBoxW = 106.dp
                                val seatBoxH = 62.dp
                                val xPos = (width - seatBoxW) * xFrac
                                val yPos = (height - seatBoxH) * yFrac

                                OpponentSeatChip(
                                    seat = seat,
                                    felt = felt,
                                    isDealer = state.dealerSeat == seat.index,
                                    isTurn = state.currentTurnSeat == seat.index &&
                                        state.phase != GamePhase.ROUND_COMPLETE &&
                                        state.phase != GamePhase.MATCH_COMPLETE,
                                    isBidder = state.highestBidderSeat == seat.index,
                                    modifier = Modifier.offset(x = xPos, y = yPos)
                                )
                            }
                        }

                        // Center Trick Felt Ring
                        CenterTrickArena(
                            state = state,
                            localSeatIndex = localSeatIndex,
                            felt = felt,
                            cardBackDesign = cardBackDesign,
                            maxWidth = width,
                            maxHeight = height,
                            modifier = Modifier.align(Alignment.Center)
                        )

                        // Round / Match Summary Overlay inside arena
                        if (state.phase == GamePhase.ROUND_COMPLETE || state.phase == GamePhase.MATCH_COMPLETE) {
                            RoundOrMatchOverlay(
                                state = state,
                                localSeatIndex = localSeatIndex,
                                isRemoteClient = isRemoteClient,
                                onNextRound = onNextRound,
                                onRematch = onRematch,
                                onLeave = onLeaveTable,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(12.dp)
                            )
                        }
                    }

                    // Contextual Action Dock (Bidding / Hidden Trump Choice / Reveal Trump)
                    AnimatedVisibility(
                        visible = isLocalTurn && state.phase != GamePhase.ROUND_COMPLETE && state.phase != GamePhase.MATCH_COMPLETE
                    ) {
                        ActionControlDock(
                            state = state,
                            localSeatIndex = localSeatIndex,
                            felt = felt,
                            selectedBidAmount = selectedBidAmount,
                            onAdjustBid = { delta ->
                                val next = (selectedBidAmount + delta).coerceIn(minBid, state.ruleSet.maxPoints)
                                selectedBidAmount = next
                            },
                            onBid = { onBid(selectedBidAmount) },
                            onPass = onPass,
                            onDouble = onDouble,
                            onSelectTrump = onSelectTrump,
                            onRevealTrump = onRevealTrump
                        )
                    }

                    // Local Player Footer + Hand Fan
                    if (localSeat != null) {
                        LocalPlayerHandSection(
                            seat = localSeat,
                            ruleSet = state.ruleSet,
                            felt = felt,
                            cardBackDesign = cardBackDesign,
                            isDealer = state.dealerSeat == localSeatIndex,
                            isTurn = isLocalTurn && state.phase == GamePhase.PLAYING_TRICKS,
                            isBidder = state.highestBidderSeat == localSeatIndex,
                            legalCards = legalCards,
                            onCardClick = onPlayCard
                        )
                    }
                }
            }
        }
    }

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            containerColor = EmeraldCardSurface,
            titleContentColor = BrightGold,
            textContentColor = TextOnDark,
            title = { Text("Leave Table?") },
            text = { Text("Current round progress will end if you exit the table now.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeaveDialog = false
                        onLeaveTable()
                    },
                    modifier = Modifier.testTag("confirm_leave_button")
                ) {
                    Text("Leave", color = TeamBRuby)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) {
                    Text("Stay", color = BrightGold)
                }
            }
        )
    }

    if (showScoreboardSheet) {
        ModalBottomSheet(
            onDismissRequest = { showScoreboardSheet = false },
            containerColor = EmeraldCardSurface,
            contentColor = TextOnDark
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Scoreboard(
                    state = state,
                    localSeatIndex = localSeatIndex
                )
            }
        }
    }
}

@Composable
private fun TableHudBar(
    state: GameState,
    localSeatIndex: Int,
    felt: FeltPalette,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onOpenScoreboard: () -> Unit,
    onLeaveClick: () -> Unit
) {
    val myTeam = state.seats.getOrNull(localSeatIndex)?.teamIndex ?: 0
    val targetBid = if (state.highestBid > 0) "${state.effectiveBidTarget()}" else "--"
    val canSeeTrump = state.isTrumpRevealed || state.highestBidderSeat == localSeatIndex

    Surface(
        color = felt.deep.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, felt.highlight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onLeaveClick,
                modifier = Modifier.testTag("leave_table_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = stringResource(R.string.cd_leave_match),
                    tint = TextMutedOnDark
                )
            }

            // Team Scores Pill (tap to open full Scoreboard)
            Surface(
                onClick = onOpenScoreboard,
                color = Color.Transparent,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("hud_scores_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    TeamScorePill(
                        label = if (myTeam == 0) "TEAM A (YOU)" else "TEAM A",
                        matchScore = state.teamAMatchScore,
                        roundPoints = state.teamAPoints,
                        targetMatch = state.config.targetMatchPoints,
                        accent = TeamAGold
                    )
                    Text(
                        text = "vs",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMutedOnDark
                    )
                    TeamScorePill(
                        label = if (myTeam == 1) "TEAM B (YOU)" else "TEAM B",
                        matchScore = state.teamBMatchScore,
                        roundPoints = state.teamBPoints,
                        targetMatch = state.config.targetMatchPoints,
                        accent = TeamBRuby
                    )
                }
            }

            // Contract & Trump Indicator + Sound Toggle + Scoreboard
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = felt.surface,
                    border = BorderStroke(1.dp, felt.railAccent.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (state.trumpSuit != null && canSeeTrump) {
                            val suit = state.trumpSuit
                            Text(
                                text = suit.symbol,
                                color = if (suit.isRed) CrimsonSuit else IvoryCard,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Hidden trump",
                                tint = AntiqueGold,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = if (state.bidMultiplier > 1) "$targetBid (${state.bidMultiplier}x)" else targetBid,
                            style = MaterialTheme.typography.labelMedium,
                            color = BrightGold
                        )
                    }
                }

                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.testTag("sound_toggle_button")
                ) {
                    Icon(
                        imageVector = if (soundEnabled) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.AutoMirrored.Filled.VolumeOff
                        },
                        contentDescription = stringResource(
                            if (soundEnabled) R.string.cd_sound_on else R.string.cd_sound_off
                        ),
                        tint = if (soundEnabled) BrightGold else TextMutedOnDark
                    )
                }

                IconButton(
                    onClick = onOpenScoreboard,
                    modifier = Modifier.testTag("scoreboard_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Leaderboard,
                        contentDescription = stringResource(R.string.cd_scoreboard),
                        tint = BrightGold
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamScorePill(
    label: String,
    matchScore: Int,
    roundPoints: Int,
    targetMatch: Int,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontSize = 9.sp
        )
        Text(
            text = "$matchScore/$targetMatch  ($roundPoints pts)",
            style = MaterialTheme.typography.labelMedium,
            color = TextOnDark,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun OpponentSeatChip(
    seat: PlayerSeat,
    felt: FeltPalette,
    isDealer: Boolean,
    isTurn: Boolean,
    isBidder: Boolean,
    modifier: Modifier = Modifier
) {
    val teamColor = if (seat.teamIndex == 0) TeamAGold else TeamBRuby
    Surface(
        modifier = modifier.width(106.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (isTurn) felt.highlight else felt.deep.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (isTurn) 2.dp else 1.dp,
            color = if (isTurn) BrightGold else teamColor.copy(alpha = 0.65f)
        ),
        shadowElevation = if (isTurn) 8.dp else 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AvatarBadge(
                    avatarId = seat.avatarId,
                    displayName = seat.name,
                    size = 22.dp,
                    borderColor = teamColor,
                    isActiveTurn = isTurn,
                    isAi = !seat.isHuman
                )
                Text(
                    text = seat.name.removeSuffix(" (AI)"),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextOnDark,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isDealer) {
                    Text(
                        text = "D",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrightGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            val subText = when {
                seat.lastActionLabel.isNotBlank() -> seat.lastActionLabel
                isBidder -> "Declarer"
                else -> "${seat.remoteCardCount ?: seat.hand.size} cards"
            }
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall,
                color = if (seat.lastActionLabel.isNotBlank()) BrightGold else TextMutedOnDark,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CenterTrickArena(
    state: GameState,
    localSeatIndex: Int,
    felt: FeltPalette,
    cardBackDesign: CardBackDesign,
    maxWidth: Dp,
    maxHeight: Dp,
    modifier: Modifier = Modifier
) {
    val arenaSize = minOf(maxWidth * 0.64f, maxHeight * 0.56f, 230.dp)
    Box(
        modifier = modifier
            .size(arenaSize)
            .clip(CircleShape)
            .background(felt.deep.copy(alpha = 0.35f))
            .border(1.dp, felt.railAccent.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (state.currentTrick.isEmpty()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.phase == GamePhase.PLAYING_TRICKS) {
                    Text(
                        text = "Trick ${state.tricksCompleted + 1}/${state.ruleSet.cardsPerPlayer}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMutedOnDark
                    )
                } else {
                    CardBackView(
                        width = 40.dp,
                        height = 56.dp,
                        cardBackDesign = cardBackDesign
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.ruleSet.shortTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = BrightGold
                    )
                }
            }
        } else {
            val playerCount = state.ruleSet.playerCount
            val density = LocalDensity.current
            state.currentTrick.forEach { trickCard ->
                val rel = (trickCard.seatIndex - localSeatIndex + playerCount) % playerCount
                val angleDeg = 90.0 + (360.0 / playerCount) * rel
                val rad = angleDeg * PI / 180.0
                val radius = arenaSize * 0.26f
                val dx = (cos(rad) * radius.value).dp
                val dy = (sin(rad) * radius.value).dp
                val originPx = with(density) {
                    Offset(
                        x = (cos(rad) * 110.0).toFloat().dp.toPx(),
                        y = (sin(rad) * 110.0).toFloat().dp.toPx()
                    )
                }
                val isWinner = state.trickPendingResolution && state.lastTrickWinnerSeat == trickCard.seatIndex

                PlayingCard(
                    rank = trickCard.card.rank,
                    suit = trickCard.card.suit,
                    faceUp = true,
                    animationState = CardAnimationState.PLAYED,
                    playOriginOffset = originPx,
                    points = null,
                    width = 52.dp,
                    height = 76.dp,
                    isHighlighted = isWinner,
                    cardBackDesign = cardBackDesign,
                    modifier = Modifier.offset(x = dx, y = dy)
                )
            }
        }
    }
}

@Composable
private fun ActionControlDock(
    state: GameState,
    localSeatIndex: Int,
    felt: FeltPalette,
    selectedBidAmount: Int,
    onAdjustBid: (Int) -> Unit,
    onBid: () -> Unit,
    onPass: () -> Unit,
    onDouble: () -> Unit,
    onSelectTrump: (Suit) -> Unit,
    onRevealTrump: () -> Unit
) {
    Surface(
        color = felt.deep.copy(alpha = 0.92f),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, felt.railAccent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        when (state.phase) {
            GamePhase.BIDDING_PHASE_1, GamePhase.BIDDING_PHASE_2 -> {
                val canBid = state.canSeatBid(localSeatIndex)
                val canDouble = state.canSeatDouble(localSeatIndex)
                val minBid = state.minLegalBid()

                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (state.phase == GamePhase.BIDDING_PHASE_1) {
                            "Phase 1 Bidding (4 Cards Dealt) · Current: ${if (state.highestBid == 0) "None" else state.highestBid}"
                        } else {
                            "Final Bidding Round · Current: ${state.highestBid} (${state.bidMultiplier}x)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = BrightGold,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canBid) {
                            IconButton(
                                onClick = { onAdjustBid(-1) },
                                enabled = selectedBidAmount > minBid,
                                modifier = Modifier.testTag("bid_minus_button")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease bid", tint = BrightGold)
                            }
                            Button(
                                onClick = onBid,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AntiqueGold,
                                    contentColor = EmeraldDeep
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("place_bid_button")
                            ) {
                                Text("Bid $selectedBidAmount")
                            }
                            IconButton(
                                onClick = { onAdjustBid(1) },
                                enabled = selectedBidAmount < state.ruleSet.maxPoints,
                                modifier = Modifier.testTag("bid_plus_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase bid", tint = BrightGold)
                            }
                        }

                        if (canDouble) {
                            OutlinedButton(
                                onClick = onDouble,
                                border = BorderStroke(1.dp, TeamBRuby),
                                modifier = Modifier.testTag("double_bid_button")
                            ) {
                                Text(
                                    text = if (state.bidMultiplier == 1) "Double 2x" else "Redouble 4x",
                                    color = TeamBRuby
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onPass,
                            border = BorderStroke(1.dp, EmeraldHighlight),
                            modifier = Modifier.testTag("pass_bid_button")
                        ) {
                            Text("Pass", color = TextOnDark)
                        }
                    }
                }
            }

            GamePhase.CHOOSING_TRUMP_1, GamePhase.CHOOSING_TRUMP_2 -> {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Choose Hidden Trump Suit (Contract: ${state.highestBid})",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrightGold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Suit.entries.forEach { suit ->
                            Button(
                                onClick = { onSelectTrump(suit) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = IvoryCard,
                                    contentColor = if (suit.isRed) CrimsonSuit else ObsidianSuit
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("trump_suit_${suit.code}")
                            ) {
                                Text(
                                    text = "${suit.symbol} ${suit.displayName}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            GamePhase.PLAYING_TRICKS -> {
                if (state.canRevealTrump(localSeatIndex)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "No cards of led suit — reveal hidden trump?",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMutedOnDark,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onRevealTrump,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AntiqueGold,
                                contentColor = EmeraldDeep
                            ),
                            modifier = Modifier.testTag("reveal_trump_button")
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("  Reveal Trump")
                        }
                    }
                }
            }

            else -> Unit
        }
    }
}

@Composable
private fun LocalPlayerHandSection(
    seat: PlayerSeat,
    ruleSet: RuleSet,
    felt: FeltPalette,
    cardBackDesign: CardBackDesign,
    isDealer: Boolean,
    isTurn: Boolean,
    isBidder: Boolean,
    legalCards: Set<CardModel>,
    onCardClick: (CardModel) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(felt.deep.copy(alpha = 0.78f))
            .padding(top = 6.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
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
                    borderColor = if (seat.teamIndex == 0) TeamAGold else TeamBRuby,
                    isActiveTurn = isTurn
                )
                Text(
                    text = seat.name + if (isDealer) " (Dealer)" else "",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isTurn) BrightGold else TextOnDark
                )
                if (isBidder) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AntiqueGold.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, AntiqueGold)
                    ) {
                        Text(
                            text = "DECLARER",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrightGold,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = if (isTurn) "Your turn — tap a card" else "${seat.hand.size} cards",
                style = MaterialTheme.typography.labelSmall,
                color = if (isTurn) BrightGold else TextMutedOnDark
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy((-8).dp)
        ) {
            itemsIndexed(seat.hand, key = { _, card -> card.id }) { index, card ->
                val playable = isTurn && card in legalCards
                val dimmed = isTurn && card !in legalCards
                PlayingCard(
                    rank = card.rank,
                    suit = card.suit,
                    faceUp = true,
                    animationState = CardAnimationState.DEALING,
                    dealIndex = index,
                    points = card.points(ruleSet),
                    cardBackDesign = cardBackDesign,
                    width = 66.dp,
                    height = 96.dp,
                    isPlayable = playable,
                    isDimmed = dimmed,
                    onClick = if (playable) {
                        { onCardClick(card) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun RoundOrMatchOverlay(
    state: GameState,
    localSeatIndex: Int,
    isRemoteClient: Boolean,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latest = state.roundHistory.lastOrNull()
    val isMatchDone = state.phase == GamePhase.MATCH_COMPLETE
    val localTeam = state.seats.getOrNull(localSeatIndex)?.teamIndex ?: 0
    val userWonMatch = state.winningTeam == localTeam

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
        border = BorderStroke(2.dp, AntiqueGold),
        elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isMatchDone) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = BrightGold,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = if (userWonMatch) "Victory! Match Won" else "Match Complete",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BrightGold
                )
            } else {
                Text(
                    text = "Round ${state.roundNumber} Complete",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BrightGold
                )
            }

            if (latest != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SuitPill(suit = latest.trumpSuit, label = "Trump")
                    Text(
                        text = "Bid ${latest.bidAmount} (Target ${latest.effectiveTarget})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextOnDark
                    )
                }
                Text(
                    text = if (latest.bidderWon) {
                        "${latest.bidderName} made the contract!"
                    } else {
                        "${latest.bidderName} was set!"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (latest.bidderWon) BrightGold else TeamBRuby,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TEAM A", style = MaterialTheme.typography.labelSmall, color = TeamAGold)
                        Text("${latest.teamAPoints} card pts", style = MaterialTheme.typography.bodySmall, color = TextMutedOnDark)
                        Text("Match: ${state.teamAMatchScore}", style = MaterialTheme.typography.titleMedium, color = TextOnDark)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TEAM B", style = MaterialTheme.typography.labelSmall, color = TeamBRuby)
                        Text("${latest.teamBPoints} card pts", style = MaterialTheme.typography.bodySmall, color = TextMutedOnDark)
                        Text("Match: ${state.teamBMatchScore}", style = MaterialTheme.typography.titleMedium, color = TextOnDark)
                    }
                }
            }

            if (!isRemoteClient) {
                Button(
                    onClick = if (isMatchDone) onRematch else onNextRound,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AntiqueGold,
                        contentColor = EmeraldDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (isMatchDone) "rematch_button" else "next_round_button")
                ) {
                    Text(if (isMatchDone) stringResource(R.string.action_play_again) else stringResource(R.string.action_next_round))
                }
            } else {
                Text(
                    text = "Waiting for Host to deal...",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMutedOnDark
                )
            }

            OutlinedButton(
                onClick = onLeave,
                border = BorderStroke(1.dp, EmeraldHighlight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Exit to Lobby", color = TextOnDark)
            }
        }
    }
}


private fun seatNormalizedPosition(relativeIdx: Int, playerCount: Int): Pair<Float, Float> {
    // 0 is bottom (local user). Return (xFraction, yFraction) for opponents around top/sides.
    return if (playerCount == 4) {
        when (relativeIdx) {
            1 -> 0.02f to 0.46f // Left
            2 -> 0.50f to 0.02f // Top (Partner)
            3 -> 0.98f to 0.46f // Right
            else -> 0.5f to 0.5f
        }
    } else {
        // 6-player oval positions
        when (relativeIdx) {
            1 -> 0.02f to 0.66f // Bottom-Left
            2 -> 0.02f to 0.22f // Top-Left
            3 -> 0.50f to 0.02f // Top-Center
            4 -> 0.98f to 0.22f // Top-Right
            5 -> 0.98f to 0.66f // Bottom-Right
            else -> 0.5f to 0.5f
        }
    }
}
