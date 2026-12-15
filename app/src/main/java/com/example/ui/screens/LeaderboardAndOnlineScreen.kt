package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MatchRecordEntity
import com.example.data.PlayerStatEntity
import com.example.game.AvatarCatalog
import com.example.game.MatchConfig
import com.example.game.RuleSet
import com.example.online.GoogleSignInButton
import com.example.online.LeaderboardEntryDoc
import com.example.online.OnlineRoomDoc
import com.example.online.OnlineUiState
import com.example.online.OnlineViewModel
import com.example.ui.components.AvatarBadge
import com.example.ui.components.AvatarStudioDialog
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
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardAndOnlineScreen(
    currentUser: FirebaseUser?,
    isSigningIn: Boolean,
    authErrorMessage: String?,
    draftConfig: MatchConfig,
    onlineViewModel: OnlineViewModel?,
    localLeaderboard: List<PlayerStatEntity>,
    matchHistory: List<MatchRecordEntity>,
    onSelectAvatar: (String) -> Unit,
    onGoogleSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onOpenLocalMultiplayer: () -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Online Arena, 1 = Global Board, 2 = Local Career

    Scaffold(
        containerColor = EmeraldDeep,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Online & Standings",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BrightGold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("leaderboard_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextOnDark
                        )
                    }
                },
                actions = {
                    if (currentUser != null) {
                        IconButton(
                            onClick = onSignOutClick,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "Sign out",
                                tint = BrightGold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = EmeraldDeep)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(EmeraldDeep, EmeraldTable)))
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TabPill(
                        selected = selectedTab == 0,
                        label = "Online Arena",
                        icon = { Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        testTag = "tab_online_arena",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 0 }
                    )
                    TabPill(
                        selected = selectedTab == 1,
                        label = "Global Board",
                        icon = { Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        testTag = "tab_global_leaderboard",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 1 }
                    )
                    TabPill(
                        selected = selectedTab == 2,
                        label = "Local Career",
                        icon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        testTag = "tab_local_leaderboard",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 2 }
                    )
                }

                when (selectedTab) {
                    0 -> {
                        if (currentUser == null || onlineViewModel == null) {
                            OnlineSignInGate(
                                isSigningIn = isSigningIn,
                                authErrorMessage = authErrorMessage,
                                onGoogleSignInClick = onGoogleSignInClick,
                                onOpenLocalMultiplayer = onOpenLocalMultiplayer
                            )
                        } else {
                            OnlineArenaContent(
                                currentUser = currentUser,
                                draftConfig = draftConfig,
                                onlineViewModel = onlineViewModel,
                                onSelectAvatar = onSelectAvatar
                            )
                        }
                    }
                    1 -> {
                        if (currentUser == null || onlineViewModel == null) {
                            OnlineSignInGate(
                                isSigningIn = isSigningIn,
                                authErrorMessage = authErrorMessage,
                                onGoogleSignInClick = onGoogleSignInClick,
                                onOpenLocalMultiplayer = onOpenLocalMultiplayer
                            )
                        } else {
                            GlobalLeaderboardContent(
                                currentUser = currentUser,
                                onlineViewModel = onlineViewModel
                            )
                        }
                    }
                    else -> {
                        LocalCareerContent(
                            leaderboard = localLeaderboard,
                            matchHistory = matchHistory
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPill(
    selected: Boolean,
    label: String,
    icon: @Composable () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = icon,
        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = AntiqueGold,
            selectedLabelColor = EmeraldDeep,
            selectedLeadingIconColor = EmeraldDeep,
            labelColor = TextOnDark,
            iconColor = BrightGold
        ),
        modifier = modifier.testTag(testTag)
    )
}

@Composable
private fun OnlineSignInGate(
    isSigningIn: Boolean,
    authErrorMessage: String?,
    onGoogleSignInClick: () -> Unit,
    onOpenLocalMultiplayer: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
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
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(AntiqueGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = BrightGold
                            )
                        }
                        Column {
                            Text(
                                text = "Sign In for Online Play",
                                style = MaterialTheme.typography.titleLarge,
                                color = BrightGold
                            )
                            Text(
                                text = "Central matchmaking & global leaderboards",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMutedOnDark
                            )
                        }
                    }
                    Text(
                        text = "Sign in with your Google account to create or join public 4-Player 29 and 6-Player 32 tables online, invite friends with a 6-character room code, and climb the Global Rating Leaderboard.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextOnDark
                    )
                    if (!authErrorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TeamBRuby.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, TeamBRuby)
                        ) {
                            Text(
                                text = authErrorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextOnDark,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    GoogleSignInButton(
                        isLoading = isSigningIn,
                        onClick = onGoogleSignInClick
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldSurface),
                border = BorderStroke(1.dp, EmeraldHighlight)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Playing Nearby Without Internet?",
                        style = MaterialTheme.typography.titleSmall,
                        color = BrightGold
                    )
                    Text(
                        text = "Local Wi-Fi and Bluetooth multiplayer work completely offline with no sign-in required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedOnDark
                    )
                    OutlinedButton(
                        onClick = onOpenLocalMultiplayer,
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Wifi, contentDescription = null, tint = BrightGold, modifier = Modifier.size(18.dp))
                        Text("  Open Local Wi-Fi & Bluetooth", color = TextOnDark)
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineArenaContent(
    currentUser: FirebaseUser,
    draftConfig: MatchConfig,
    onlineViewModel: OnlineViewModel,
    onSelectAvatar: (String) -> Unit
) {
    val activeRoom by onlineViewModel.activeRoom.collectAsStateWithLifecycle()
    val publicRoomsState by onlineViewModel.publicWaitingRooms.collectAsStateWithLifecycle()
    val isBusy by onlineViewModel.isBusy.collectAsStateWithLifecycle()
    val statusBanner by onlineViewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedRuleSet by remember(draftConfig.ruleSet) { mutableStateOf(draftConfig.ruleSet) }
    var publicRoomToggle by remember { mutableStateOf(true) }
    var roomCodeInput by remember { mutableStateOf("") }
    var showAvatarStudio by remember { mutableStateOf(false) }

    val resolvedPlayerName = currentUser.displayName?.takeIf { it.isNotBlank() } ?: draftConfig.playerName

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EmeraldSurface,
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        AvatarBadge(
                            avatarId = draftConfig.avatarId,
                            displayName = resolvedPlayerName,
                            size = 42.dp,
                            isActiveTurn = true
                        )
                        Column {
                            Text(
                                text = resolvedPlayerName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextOnDark
                            )
                            Text(
                                text = "Online Cloud Connected",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMutedOnDark
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showAvatarStudio = true },
                        border = BorderStroke(1.dp, AntiqueGold),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("arena_customize_avatar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = BrightGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(" Avatar", color = BrightGold)
                    }
                }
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
                        text = statusBanner ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrightGold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }
        }

        val currentRoom = activeRoom
        if (currentRoom != null && currentRoom.status == "WAITING") {
            item {
                ActiveOnlineWaitingRoomCard(
                    room = currentRoom,
                    isHost = currentRoom.hostId == currentUser.uid,
                    onStartMatch = { onlineViewModel.startHostedOnlineMatch(draftConfig.aiDifficulty) },
                    onLeaveRoom = { onlineViewModel.leaveOnlineRoom() }
                )
            }
        } else {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                    border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Matchmaking & Room Setup",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrightGold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RuleSet.entries.forEach { rule ->
                                FilterChip(
                                    selected = selectedRuleSet == rule,
                                    onClick = { selectedRuleSet = rule },
                                    label = { Text(rule.shortTitle) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AntiqueGold,
                                        selectedLabelColor = EmeraldDeep,
                                        labelColor = TextOnDark
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Public Table Listing",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextOnDark
                                )
                                Text(
                                    text = if (publicRoomToggle) "Visible in Quick Match & Open Tables" else "Private (Join by 6-char room code only)",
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
                                        ruleSet = selectedRuleSet,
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
                                    .testTag("online_quick_match_button")
                            ) {
                                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Quick Match", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    onlineViewModel.createOnlineRoom(
                                        ruleSet = selectedRuleSet,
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
                                    .testTag("online_create_room_button")
                            ) {
                                Icon(Icons.Filled.AddCircleOutline, contentDescription = null, tint = BrightGold, modifier = Modifier.size(18.dp))
                                Text(" Create Room", color = TextOnDark)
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
                                label = { Text("Room Code") },
                                placeholder = { Text("e.g. K7M2P9") },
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
                                    .testTag("online_room_code_input")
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
                                    .testTag("online_join_code_button")
                            ) {
                                Text("Join")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Open Public Tables",
                    style = MaterialTheme.typography.titleMedium,
                    color = BrightGold
                )
            }

            when (val roomsState = publicRoomsState) {
                OnlineUiState.Loading -> {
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
                        ErrorBannerCard(roomsState.message)
                    }
                }
                is OnlineUiState.Success -> {
                    val rooms = roomsState.data
                    if (rooms.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                                border = BorderStroke(1.dp, EmeraldHighlight)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "No Open Tables Right Now",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextOnDark
                                    )
                                    Text(
                                        text = "Tap Quick Match or Create Room above to open a 4P-29 or 6P-32 table.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMutedOnDark
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(rooms, key = { _, r -> r.roomCode }) { _, room ->
                            PublicRoomCard(
                                room = room,
                                isBusy = isBusy,
                                onJoin = { onlineViewModel.joinRoomByCode(room.roomCode) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAvatarStudio) {
        AvatarStudioDialog(
            playerName = resolvedPlayerName,
            currentAvatarId = draftConfig.avatarId,
            onSelectAvatar = onSelectAvatar,
            onDismiss = { showAvatarStudio = false }
        )
    }
}

@Composable
private fun ActiveOnlineWaitingRoomCard(
    room: OnlineRoomDoc,
    isHost: Boolean,
    onStartMatch: () -> Unit,
    onLeaveRoom: () -> Unit
) {
    val maxSeats = room.maxPlayers.toInt().coerceAtLeast(4)
    val ruleLabel = if (room.ruleSetName == RuleSet.EXPANDED_32.name) "Expanded 32 · 6 Players" else "Standard 29 · 4 Players"

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
        border = BorderStroke(1.5.dp, AntiqueGold)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Room Code: ${room.roomCode}",
                        style = MaterialTheme.typography.titleLarge,
                        color = BrightGold
                    )
                    Text(
                        text = "$ruleLabel · Target ${room.targetMatchPoints} pts",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedOnDark
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = AntiqueGold.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, AntiqueGold)
                ) {
                    Text(
                        text = "${room.memberUids.size}/$maxSeats Human",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrightGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = EmeraldHighlight)

            (0 until maxSeats).forEach { idx ->
                val seatName = room.seatNames.getOrNull(idx) ?: "Empty Seat (Auto-AI on Deal)"
                val seatAvatar = room.seatAvatars.getOrNull(idx)?.takeIf { it.isNotBlank() }
                    ?: AvatarCatalog.botAvatarFor(idx)
                val teamLabel = if (idx % 2 == 0) "Team A" else "Team B"
                val occupied = idx < room.seatUids.size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        AvatarBadge(
                            avatarId = seatAvatar,
                            displayName = seatName,
                            size = 28.dp,
                            borderColor = if (idx % 2 == 0) TeamAGold else TeamBRuby,
                            isActiveTurn = occupied && idx == 0,
                            isAi = !occupied
                        )
                        Text(
                            text = "Seat ${idx + 1} · $seatName",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (occupied) TextOnDark else TextMutedOnDark
                        )
                    }
                    Text(
                        text = teamLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (idx % 2 == 0) TeamAGold else TeamBRuby
                    )
                }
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
                        .testTag("online_start_match_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text(" Deal & Start Match (AI fills open seats)", fontWeight = FontWeight.Bold)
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
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Leave Room", color = TextOnDark)
            }
        }
    }
}

@Composable
private fun PublicRoomCard(
    room: OnlineRoomDoc,
    isBusy: Boolean,
    onJoin: () -> Unit
) {
    val ruleLabel = if (room.ruleSetName == RuleSet.EXPANDED_32.name) "6P-32" else "4P-29"
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
        border = BorderStroke(1.dp, EmeraldHighlight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(AntiqueGold.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Group, contentDescription = null, tint = BrightGold)
                }
                Column {
                    Text(
                        text = "${room.hostName}'s Table (${room.roomCode})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextOnDark
                    )
                    Text(
                        text = "$ruleLabel · ${room.memberUids.size}/${room.maxPlayers} players · Target ${room.targetMatchPoints} pts",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedOnDark
                    )
                }
            }
            Button(
                onClick = onJoin,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AntiqueGold,
                    contentColor = EmeraldDeep
                )
            ) {
                Text("Join", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun GlobalLeaderboardContent(
    currentUser: FirebaseUser,
    onlineViewModel: OnlineViewModel
) {
    val boardState by onlineViewModel.globalLeaderboard.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldSurface),
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_trophy_emblem),
                        contentDescription = stringResource(R.string.cd_trophy_emblem),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column {
                        Text(
                            text = "Global Wanderlust29 Rankings",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrightGold
                        )
                        Text(
                            text = "Verified online 4P-29 & 6P-32 skill ratings across all players.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMutedOnDark
                        )
                    }
                }
            }
        }

        when (val state = boardState) {
            OnlineUiState.Loading -> {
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
                item { ErrorBannerCard(state.message) }
            }
            is OnlineUiState.Success -> {
                val entries = state.data
                if (entries.isEmpty()) {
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
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = BrightGold)
                                Text(
                                    text = "Season Standings Initializing",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextOnDark
                                )
                                Text(
                                    text = "Play an online match to post the first ranked score!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMutedOnDark
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(entries, key = { _, item -> item.userId }) { index, entry ->
                        GlobalLeaderboardRow(
                            rank = index + 1,
                            entry = entry,
                            isCurrentUser = entry.userId == currentUser.uid
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobalLeaderboardRow(
    rank: Int,
    entry: LeaderboardEntryDoc,
    isCurrentUser: Boolean
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentUser) EmeraldSurface else EmeraldCardSurface
        ),
        border = BorderStroke(
            width = if (rank == 1 || isCurrentUser) 1.5.dp else 1.dp,
            color = if (rank == 1 || isCurrentUser) AntiqueGold else EmeraldHighlight
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(AntiqueGold.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrightGold
                    )
                }
                AvatarBadge(
                    avatarId = entry.avatarId,
                    displayName = entry.displayName,
                    size = 34.dp,
                    borderColor = if (isCurrentUser) BrightGold else null,
                    isActiveTurn = rank == 1
                )
                Column {
                    Text(
                        text = if (isCurrentUser) "${entry.displayName} (You)" else entry.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextOnDark
                    )
                    Text(
                        text = "${entry.matchesWon}/${entry.matchesPlayed} Wins · Best Bid ${entry.highestBidWon} · ${entry.totalMatchPoints} pts",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedOnDark
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${entry.rating}",
                    style = MaterialTheme.typography.titleMedium,
                    color = BrightGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "RATING",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMutedOnDark
                )
            }
        }
    }
}

@Composable
private fun ErrorBannerCard(message: String) {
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
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = TextOnDark)
        }
    }
}

@Composable
private fun LocalCareerContent(
    leaderboard: List<PlayerStatEntity>,
    matchHistory: List<MatchRecordEntity>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldSurface),
                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_trophy_emblem),
                        contentDescription = stringResource(R.string.cd_trophy_emblem),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column {
                        Text(
                            text = "On-Device Hall of Fame",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrightGold
                        )
                        Text(
                            text = "Offline Solo AI, Wi-Fi, Bluetooth & Online matches saved on device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMutedOnDark
                        )
                    }
                }
            }
        }

        if (leaderboard.isEmpty()) {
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
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = BrightGold,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No Completed Matches Yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextOnDark
                        )
                        Text(
                            text = "Complete a 4-player 29 or 6-player 32 match to record your stats here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMutedOnDark
                        )
                    }
                }
            }
        } else {
            itemsIndexed(leaderboard, key = { _, stat -> stat.playerName }) { index, stat ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                    border = BorderStroke(1.dp, if (index == 0) AntiqueGold else EmeraldHighlight)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(AntiqueGold.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrightGold
                                )
                            }
                            Column {
                                Text(
                                    text = stat.playerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextOnDark
                                )
                                Text(
                                    text = "${stat.matchesWon}/${stat.matchesPlayed} Wins · Best Bid ${stat.highestBidWon} · Best Streak ${stat.bestStreak}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMutedOnDark
                                )
                            }
                        }
                        Text(
                            text = "${stat.totalMatchPoints} pts",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrightGold
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Recent Match Log",
                    style = MaterialTheme.typography.titleMedium,
                    color = BrightGold
                )
            }

            itemsIndexed(matchHistory, key = { _, m -> m.id }) { _, rec ->
                val dateStr = remember(rec.playedAtEpochMs) {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(Date(rec.playedAtEpochMs))
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldCardSurface,
                    border = BorderStroke(1.dp, EmeraldHighlight)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${rec.ruleSetName.replace("_", " ")} · ${rec.connectivityModeName.replace("_", " ")}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextOnDark
                            )
                            Text(
                                text = "Score A ${rec.teamAScore} - B ${rec.teamBScore} · ${rec.roundsPlayed} rounds · $dateStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMutedOnDark
                            )
                        }
                        Text(
                            text = if (rec.userWon) "WIN" else "LOSS",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (rec.userWon) TeamAGold else TeamBRuby
                        )
                    }
                }
            }
        }
    }
}
