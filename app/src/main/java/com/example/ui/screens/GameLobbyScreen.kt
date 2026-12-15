package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.AvatarCatalog
import com.example.game.MatchConfig
import com.example.game.RuleSet
import com.example.online.GoogleSignInButton
import com.example.online.OnlineRoomDoc
import com.example.online.OnlineUiState
import com.example.online.OnlineViewModel
import com.example.ui.components.AvatarStudioDialog
import com.example.ui.components.ConnectionStatus
import com.example.ui.components.PlayerAvatar
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldTable
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBRuby
import com.example.ui.theme.TextMutedOnDark
import com.example.ui.theme.TextOnDark
import com.google.firebase.auth.FirebaseUser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameLobby(
    currentUser: FirebaseUser?,
    isSigningIn: Boolean,
    authErrorMessage: String?,
    draftConfig: MatchConfig,
    onlineViewModel: OnlineViewModel?,
    onSelectRuleSet: (RuleSet) -> Unit,
    onSelectAvatar: (String) -> Unit,
    onGoogleSignInClick: () -> Unit,
    onOpenLocalMultiplayer: () -> Unit,
    onBack: () -> Unit
) {
    var selectedMode by remember(draftConfig.ruleSet) { mutableStateOf(draftConfig.ruleSet) }
    var filterBySelectedMode by remember { mutableStateOf(true) }
    var publicRoomToggle by remember { mutableStateOf(true) }
    var roomCodeInput by remember { mutableStateOf("") }
    var showAvatarStudio by remember { mutableStateOf(false) }

    val activeRoom = onlineViewModel?.activeRoom?.collectAsStateWithLifecycle()?.value
    val publicRoomsState = onlineViewModel?.publicWaitingRooms?.collectAsStateWithLifecycle()?.value
    val isBusy = onlineViewModel?.isBusy?.collectAsStateWithLifecycle()?.value ?: false
    val statusBanner = onlineViewModel?.statusBanner?.collectAsStateWithLifecycle()?.value

    Scaffold(
        containerColor = EmeraldDeep,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Wanderlust29 Game Lobby",
                            style = MaterialTheme.typography.titleLarge,
                            color = BrightGold
                        )
                        Text(
                            text = "Choose 4-Player 29 or 6-Player 32 & join live online matches",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMutedOnDark
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("lobby_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextOnDark
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = EmeraldDeep)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(EmeraldDeep, EmeraldTable, EmeraldDeep)))
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = "1. Select Game Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = BrightGold
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LobbyModeCard(
                            title = "4-Player 29",
                            playersBadge = "4 SEATS · 2v2",
                            details = "32 cards (4+4 deal)\nJ=3  9=2  A=1  10=1",
                            icon = Icons.Filled.Style,
                            selected = selectedMode == RuleSet.STANDARD_29,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_4p_card"),
                            onClick = {
                                selectedMode = RuleSet.STANDARD_29
                                onSelectRuleSet(RuleSet.STANDARD_29)
                            }
                        )
                        LobbyModeCard(
                            title = "6-Player 32",
                            playersBadge = "6 SEATS · 3v3",
                            details = "36 cards (4+2 deal)\n8 = +1 pt below 10 & A",
                            icon = Icons.Filled.Groups,
                            selected = selectedMode == RuleSet.EXPANDED_32,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_6p_card"),
                            onClick = {
                                selectedMode = RuleSet.EXPANDED_32
                                onSelectRuleSet(RuleSet.EXPANDED_32)
                            }
                        )
                    }
                }

                if (!statusBanner.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldCardSurface,
                            border = BorderStroke(1.dp, AntiqueGold)
                        ) {
                            Text(
                                text = statusBanner,
                                style = MaterialTheme.typography.bodySmall,
                                color = BrightGold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }
                }

                if (currentUser == null || onlineViewModel == null) {
                    item {
                        LobbyAuthPromptCard(
                            isSigningIn = isSigningIn,
                            authErrorMessage = authErrorMessage,
                            onGoogleSignInClick = onGoogleSignInClick,
                            onOpenLocalMultiplayer = onOpenLocalMultiplayer
                        )
                    }
                } else {
                    item {
                        PlayerAvatar(
                            username = currentUser.displayName?.takeIf { it.isNotBlank() }
                                ?: draftConfig.playerName,
                            connectionStatus = if (activeRoom != null) {
                                ConnectionStatus.CONNECTED
                            } else {
                                ConnectionStatus.WAITING
                            },
                            avatarId = draftConfig.avatarId,
                            isHost = activeRoom?.hostId == currentUser.uid,
                            subtitle = if (activeRoom != null) {
                                "In online room ${activeRoom.roomCode}"
                            } else {
                                "Ready for ${selectedMode.shortTitle} matchmaking"
                            },
                            actionLabel = "Avatar",
                            actionTestTag = "lobby_customize_avatar_button",
                            onActionClick = { showAvatarStudio = true }
                        )
                    }

                    item {
                        AnimatedVisibility(
                            visible = activeRoom != null && activeRoom.status == "WAITING",
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            if (activeRoom != null) {
                                LobbyWaitingTableCard(
                                    room = activeRoom,
                                    isHost = activeRoom.hostId == currentUser.uid,
                                    onStartMatch = {
                                        onlineViewModel.startHostedOnlineMatch(draftConfig.aiDifficulty)
                                    },
                                    onLeaveRoom = { onlineViewModel.leaveOnlineRoom() }
                                )
                            }
                        }
                    }

                    if (activeRoom == null || activeRoom.status != "WAITING") {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                                border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.6f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "2. Start or Join (${selectedMode.shortTitle})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = BrightGold
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Public Match Listing",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextOnDark
                                            )
                                            Text(
                                                text = if (publicRoomToggle) {
                                                    "Other players can discover & join from the lobby"
                                                } else {
                                                    "Private room (friends join via 6-char room code)"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextMutedOnDark
                                            )
                                        }
                                        Switch(
                                            checked = publicRoomToggle,
                                            onCheckedChange = { publicRoomToggle = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = EmeraldDeep,
                                                checkedTrackColor = AntiqueGold
                                            )
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                onlineViewModel.quickMatch(
                                                    ruleSet = selectedMode,
                                                    targetMatchPoints = draftConfig.targetMatchPoints,
                                                    pairBonusEnabled = draftConfig.pairBonusEnabled
                                                )
                                            },
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = AntiqueGold,
                                                contentColor = EmeraldDeep
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("lobby_quick_match_button")
                                        ) {
                                            Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Text(" Quick Match", fontWeight = FontWeight.Bold)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                onlineViewModel.createOnlineRoom(
                                                    ruleSet = selectedMode,
                                                    targetMatchPoints = draftConfig.targetMatchPoints,
                                                    pairBonusEnabled = draftConfig.pairBonusEnabled,
                                                    publicRoom = publicRoomToggle
                                                )
                                            },
                                            enabled = !isBusy,
                                            border = BorderStroke(1.2.dp, AntiqueGold),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("lobby_create_room_button")
                                        ) {
                                            Icon(Icons.Filled.AddCircleOutline, contentDescription = null, tint = BrightGold, modifier = Modifier.size(18.dp))
                                            Text(" Host Table", color = TextOnDark)
                                        }
                                    }

                                    HorizontalDivider(color = EmeraldHighlight)

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = roomCodeInput,
                                            onValueChange = { roomCodeInput = it.uppercase().take(8) },
                                            label = { Text("Enter Room Code") },
                                            placeholder = { Text("e.g. W29K8A") },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = AntiqueGold,
                                                unfocusedBorderColor = EmeraldHighlight,
                                                focusedTextColor = TextOnDark,
                                                unfocusedTextColor = TextOnDark,
                                                focusedLabelColor = BrightGold,
                                                unfocusedLabelColor = TextMutedOnDark
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("lobby_room_code_input")
                                        )
                                        Button(
                                            onClick = { onlineViewModel.joinRoomByCode(roomCodeInput) },
                                            enabled = !isBusy && roomCodeInput.trim().length >= 4,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = EmeraldSurface,
                                                contentColor = BrightGold
                                            ),
                                            border = BorderStroke(1.dp, AntiqueGold),
                                            modifier = Modifier
                                                .heightIn(min = 52.dp)
                                                .testTag("lobby_join_code_button")
                                        ) {
                                            Text("Join")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Available Online Matches",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrightGold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = filterBySelectedMode,
                                    onClick = { filterBySelectedMode = true },
                                    label = {
                                        Text(
                                            if (selectedMode == RuleSet.STANDARD_29) "4P Only" else "6P Only",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AntiqueGold,
                                        selectedLabelColor = EmeraldDeep,
                                        labelColor = TextOnDark
                                    ),
                                    modifier = Modifier.testTag("lobby_filter_selected_chip")
                                )
                                FilterChip(
                                    selected = !filterBySelectedMode,
                                    onClick = { filterBySelectedMode = false },
                                    label = { Text("All", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AntiqueGold,
                                        selectedLabelColor = EmeraldDeep,
                                        labelColor = TextOnDark
                                    ),
                                    modifier = Modifier.testTag("lobby_filter_all_chip")
                                )
                            }
                        }
                    }

                    when (publicRoomsState) {
                        null, OnlineUiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = BrightGold)
                                }
                            }
                        }
                        is OnlineUiState.Error -> {
                            item {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                                    border = BorderStroke(1.dp, TeamBRuby)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = TeamBRuby)
                                        Text(
                                            text = publicRoomsState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextOnDark
                                        )
                                    }
                                }
                            }
                        }
                        is OnlineUiState.Success -> {
                            val filteredRooms = publicRoomsState.data.filter { room ->
                                !filterBySelectedMode || room.ruleSetName == selectedMode.name
                            }
                            if (filteredRooms.isEmpty()) {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                                        border = BorderStroke(1.dp, EmeraldHighlight)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Public,
                                                contentDescription = null,
                                                tint = BrightGold,
                                                modifier = Modifier.size(30.dp)
                                            )
                                            Text(
                                                text = if (filterBySelectedMode) {
                                                    "No Open ${selectedMode.shortTitle} Matches"
                                                } else {
                                                    "No Open Online Matches Right Now"
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextOnDark
                                            )
                                            Text(
                                                text = "Tap Quick Match or Host Table above to open a room for friends and online players.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextMutedOnDark
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(filteredRooms, key = { it.roomCode }) { room ->
                                    OnlineMatchCard(
                                        room = room,
                                        isCurrentMember = currentUser.uid in room.memberUids,
                                        isBusy = isBusy,
                                        onJoin = { onlineViewModel.joinRoomByCode(room.roomCode) }
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }

    if (showAvatarStudio) {
        val displayPlayerName = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: draftConfig.playerName
        AvatarStudioDialog(
            playerName = displayPlayerName,
            currentAvatarId = draftConfig.avatarId,
            onSelectAvatar = { newId -> onSelectAvatar(newId) },
            onDismiss = { showAvatarStudio = false }
        )
    }
}

@Composable
private fun LobbyModeCard(
    title: String,
    playersBadge: String,
    details: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) EmeraldSurface else EmeraldCardSurface
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) BrightGold else EmeraldHighlight
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AntiqueGold.copy(alpha = if (selected) 0.28f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = BrightGold, modifier = Modifier.size(20.dp))
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selected mode",
                        tint = BrightGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) BrightGold else TextOnDark,
                fontWeight = FontWeight.Bold
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = AntiqueGold.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f))
            ) {
                Text(
                    text = playersBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = BrightGold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = TextMutedOnDark
            )
        }
    }
}

@Composable
private fun LobbyAuthPromptCard(
    isSigningIn: Boolean,
    authErrorMessage: String?,
    onGoogleSignInClick: () -> Unit,
    onOpenLocalMultiplayer: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
        border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = BrightGold)
                Text(
                    text = "Sign In to Browse & Join Online Matches",
                    style = MaterialTheme.typography.titleMedium,
                    color = BrightGold
                )
            }
            Text(
                text = "Online matchmaking and live cloud tables require Google Sign-In. Once signed in, you can browse open 4-player and 6-player tables or host your own match.",
                style = MaterialTheme.typography.bodySmall,
                color = TextOnDark
            )
            if (!authErrorMessage.isNullOrBlank()) {
                Text(
                    text = authErrorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = TeamBRuby
                )
            }
            GoogleSignInButton(
                isLoading = isSigningIn,
                onClick = onGoogleSignInClick
            )
            OutlinedButton(
                onClick = onOpenLocalMultiplayer,
                border = BorderStroke(1.dp, EmeraldHighlight),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Wifi, contentDescription = null, tint = BrightGold, modifier = Modifier.size(18.dp))
                Text("  Or Play Offline via Wi-Fi / Bluetooth", color = TextOnDark)
            }
        }
    }
}

@Composable
private fun LobbyWaitingTableCard(
    room: OnlineRoomDoc,
    isHost: Boolean,
    onStartMatch: () -> Unit,
    onLeaveRoom: () -> Unit
) {
    val maxSeats = room.maxPlayers.toInt().coerceAtLeast(4)
    val ruleTitle = if (room.ruleSetName == RuleSet.EXPANDED_32.name) {
        "6-Player Expanded 32"
    } else {
        "4-Player Standard 29"
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldSurface),
        border = BorderStroke(1.5.dp, AntiqueGold)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Table Ready · ${room.roomCode}",
                        style = MaterialTheme.typography.titleLarge,
                        color = BrightGold
                    )
                    Text(
                        text = "$ruleTitle · ${room.targetMatchPoints}-pt Rubber",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedOnDark
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = AntiqueGold.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, AntiqueGold)
                ) {
                    Text(
                        text = "${room.memberUids.size}/$maxSeats Seated",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrightGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = EmeraldHighlight)

            (0 until maxSeats).forEach { idx ->
                val occupied = idx < room.seatUids.size
                val seatName = room.seatNames.getOrNull(idx) ?: "AI Bot (Auto-fill)"
                val seatAvatar = room.seatAvatars.getOrNull(idx)?.takeIf { it.isNotBlank() }
                    ?: AvatarCatalog.botAvatarFor(idx)
                val teamLabel = if (idx % 2 == 0) "Team A" else "Team B"
                val teamAccent = if (idx % 2 == 0) TeamAGold else TeamBRuby
                PlayerAvatar(
                    username = seatName,
                    connectionStatus = if (occupied) ConnectionStatus.CONNECTED else ConnectionStatus.AI_BOT,
                    avatarId = seatAvatar,
                    avatarSize = 40.dp,
                    isHost = idx == 0,
                    isAi = !occupied,
                    subtitle = "Seat ${idx + 1} · $teamLabel",
                    accentColor = teamAccent
                )
            }

            if (isHost) {
                Button(
                    onClick = onStartMatch,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AntiqueGold,
                        contentColor = EmeraldDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("lobby_deal_start_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text(" Deal & Start Match", fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = "Waiting for ${room.hostName} to deal the cards...",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrightGold
                )
            }

            OutlinedButton(
                onClick = onLeaveRoom,
                border = BorderStroke(1.dp, TeamBRuby),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Leave Table", color = TextOnDark)
            }
        }
    }
}

@Composable
private fun OnlineMatchCard(
    room: OnlineRoomDoc,
    isCurrentMember: Boolean,
    isBusy: Boolean,
    onJoin: () -> Unit
) {
    val is6P = room.ruleSetName == RuleSet.EXPANDED_32.name
    val modeBadge = if (is6P) "6P · 32" else "4P · 29"
    val maxSeats = room.maxPlayers.toInt().coerceAtLeast(4)
    val isFull = room.memberUids.size >= maxSeats

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
        border = BorderStroke(1.dp, if (isCurrentMember) AntiqueGold else EmeraldHighlight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${room.hostName}'s Table",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextOnDark
                    )
                    Text(
                        text = "Code ${room.roomCode} · Target ${room.targetMatchPoints} pts · ${if (room.pairBonusEnabled) "Pair Bonus" else "No Pair Bonus"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedOnDark
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = AntiqueGold.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "$modeBadge  ·  ${room.memberUids.size}/$maxSeats",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrightGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Seated: ${room.seatNames.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMutedOnDark,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onJoin,
                    enabled = !isBusy && (!isFull || isCurrentMember),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AntiqueGold,
                        contentColor = EmeraldDeep
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("join_room_${room.roomCode}_button")
                ) {
                    Text(
                        text = when {
                            isCurrentMember -> "Resume"
                            isFull -> "Full"
                            else -> "Join Match"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
