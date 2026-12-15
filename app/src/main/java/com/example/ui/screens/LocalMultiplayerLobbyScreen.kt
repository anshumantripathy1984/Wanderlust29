package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.game.RuleSet
import com.example.multiplayer.DiscoveredEndpoint
import com.example.multiplayer.LobbyUiState
import com.example.multiplayer.TransportStatus
import com.example.multiplayer.TransportType
import com.example.ui.components.ConnectionStatus
import com.example.ui.components.PlayerAvatar
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrimsonAccent
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldTable
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBRuby
import com.example.ui.theme.TextMutedOnDark
import com.example.ui.theme.TextOnDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalMultiplayerLobbyScreen(
    lobbyState: LobbyUiState,
    playerName: String,
    hasBluetoothPermissions: Boolean,
    onCheckBluetoothPermissions: () -> Boolean,
    requiredBluetoothPermissions: Array<String>,
    isBluetoothDiscoverable: Boolean,
    onCreateDiscoverableIntent: () -> Intent,
    onSelectTransport: (TransportType) -> Unit,
    onHostConfigChanged: (RuleSet, Int) -> Unit,
    onStartHosting: (TransportType) -> Unit,
    onStartDiscovery: (TransportType) -> Unit,
    onConnectEndpoint: (DiscoveredEndpoint) -> Unit,
    onConnectManualIp: (String, Int) -> Unit,
    onStartHostedMatch: () -> Unit,
    onStopSession: () -> Unit,
    onBack: () -> Unit
) {
    var selectedTabIsHost by remember { mutableStateOf(true) }
    var manualIp by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("") }
    var permissionDeniedNote by remember { mutableStateOf(false) }
    var btPermissionsGranted by remember(hasBluetoothPermissions) { mutableStateOf(hasBluetoothPermissions) }
    var discoverableGranted by remember(lobbyState.isHost, lobbyState.transportType, isBluetoothDiscoverable) {
        mutableStateOf(isBluetoothDiscoverable)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                btPermissionsGranted = onCheckBluetoothPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val btDiscoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        discoverableGranted = result.resultCode > 0 || isBluetoothDiscoverable
    }

    var pendingBtAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.all { it } || onCheckBluetoothPermissions()
        btPermissionsGranted = granted
        if (granted) {
            permissionDeniedNote = false
            pendingBtAction?.invoke()
        } else {
            permissionDeniedNote = true
        }
        pendingBtAction = null
    }

    fun runWithTransportPermissions(type: TransportType, action: () -> Unit) {
        val liveGranted = if (type == TransportType.BLUETOOTH) {
            onCheckBluetoothPermissions().also { btPermissionsGranted = it }
        } else {
            true
        }
        if (type == TransportType.BLUETOOTH && !liveGranted) {
            pendingBtAction = action
            btPermissionLauncher.launch(requiredBluetoothPermissions)
        } else {
            permissionDeniedNote = false
            action()
        }
    }

    LaunchedEffect(selectedTabIsHost, lobbyState.transportType, btPermissionsGranted) {
        if (!selectedTabIsHost &&
            lobbyState.transportType == TransportType.BLUETOOTH &&
            btPermissionsGranted &&
            lobbyState.status is TransportStatus.Idle
        ) {
            onStartDiscovery(TransportType.BLUETOOTH)
        }
    }

    Scaffold(
        containerColor = EmeraldDeep,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Offline Local Play",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BrightGold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            onStopSession()
                            onBack()
                        },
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
                .background(Brush.verticalGradient(listOf(EmeraldDeep, EmeraldTable)))
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    // Connectivity type selector (Local Wi-Fi vs Bluetooth)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TransportType.entries.forEach { type ->
                            val selected = lobbyState.transportType == type
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectTransport(type) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (type == TransportType.WIFI_LAN) Icons.Filled.Wifi else Icons.Filled.Bluetooth,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                label = { Text(type.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AntiqueGold,
                                    selectedLabelColor = EmeraldDeep,
                                    selectedLeadingIconColor = EmeraldDeep,
                                    labelColor = TextOnDark,
                                    iconColor = BrightGold
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("transport_${type.name}")
                            )
                        }
                    }
                }

                item {
                    // Host vs Join selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = selectedTabIsHost,
                            onClick = { selectedTabIsHost = true },
                            label = { Text("Host Table") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldHighlight,
                                selectedLabelColor = BrightGold,
                                labelColor = TextMutedOnDark
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_host_table")
                        )
                        FilterChip(
                            selected = !selectedTabIsHost,
                            onClick = { selectedTabIsHost = false },
                            label = { Text("Join Table") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldHighlight,
                                selectedLabelColor = BrightGold,
                                labelColor = TextMutedOnDark
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_join_table")
                        )
                    }
                }

                if (permissionDeniedNote) {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = CrimsonAccent.copy(alpha = 0.2f)),
                            border = BorderStroke(1.dp, CrimsonAccent)
                        ) {
                            Text(
                                text = "Bluetooth permissions were denied. Grant Nearby/Bluetooth permissions or switch to Local Wi-Fi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextOnDark,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                item {
                    // Status banner
                    val statusText = when (val st = lobbyState.status) {
                        TransportStatus.Idle -> "Ready — no internet connection required."
                        is TransportStatus.Hosting -> "Hosting table at ${st.addressLabel}"
                        TransportStatus.Discovering -> "Scanning nearby ${lobbyState.transportType.label} tables..."
                        is TransportStatus.DiscoveryComplete -> if (st.activeFoundCount == 0) {
                            "Scan finished · No active nearby Bluetooth hosts detected. Make sure the host phone opened a Bluetooth table (or Location is ON in quick settings) and tap Scan again."
                        } else {
                            "Scan complete · Found ${st.activeFoundCount} active nearby Bluetooth device(s)."
                        }
                        is TransportStatus.Connecting -> "Connecting to ${st.targetLabel}..."
                        is TransportStatus.Connected -> "Connected to ${st.hostLabel}! Waiting for host to deal..."
                        is TransportStatus.Error -> st.message
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (lobbyState.status is TransportStatus.Error) {
                            CrimsonAccent.copy(alpha = 0.18f)
                        } else {
                            EmeraldSurface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (lobbyState.status is TransportStatus.Error) CrimsonAccent else AntiqueGold.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextOnDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        )
                    }
                }

                if (selectedTabIsHost) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                            border = BorderStroke(1.dp, EmeraldHighlight)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Table Rule Configuration",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BrightGold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RuleSet.entries.forEach { rule ->
                                        val selected = lobbyState.ruleSet == rule
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onHostConfigChanged(rule, lobbyState.targetMatchPoints) },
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

                                if (!lobbyState.isHost) {
                                    Button(
                                        onClick = {
                                            runWithTransportPermissions(lobbyState.transportType) {
                                                onStartHosting(lobbyState.transportType)
                                                if (lobbyState.transportType == TransportType.BLUETOOTH && !isBluetoothDiscoverable) {
                                                    btDiscoverableLauncher.launch(onCreateDiscoverableIntent())
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AntiqueGold,
                                            contentColor = EmeraldDeep
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("start_hosting_button")
                                    ) {
                                        Text("Open ${lobbyState.transportType.label} Table")
                                    }
                                } else {
                                    if (lobbyState.transportType == TransportType.BLUETOOTH) {
                                        OutlinedButton(
                                            onClick = {
                                                runWithTransportPermissions(TransportType.BLUETOOTH) {
                                                    btDiscoverableLauncher.launch(onCreateDiscoverableIntent())
                                                }
                                            },
                                            border = BorderStroke(1.dp, AntiqueGold),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("bt_discoverable_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Bluetooth,
                                                contentDescription = null,
                                                tint = BrightGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (discoverableGranted) {
                                                    "  Phone Discoverable (Refresh 5 min)"
                                                } else {
                                                    "  Make Phone Discoverable (5 min)"
                                                },
                                                color = BrightGold
                                            )
                                        }
                                        Text(
                                            text = if (discoverableGranted) {
                                                "Visible to nearby Bluetooth scans. Keep this screen open while friends join."
                                            } else {
                                                "Allow the Android Bluetooth visibility prompt so unpaired nearby friends can find your table."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMutedOnDark
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onStopSession,
                                        border = BorderStroke(1.dp, CrimsonAccent),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Close Table", color = TeamBRuby)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        // Seat roster
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                            border = BorderStroke(1.dp, EmeraldHighlight)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Table Seats (${1 + lobbyState.connectedPeers.size}/${lobbyState.ruleSet.playerCount} Humans · Empty seats filled by AI)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BrightGold
                                )
                                val count = lobbyState.ruleSet.playerCount
                                for (seatIdx in 0 until count) {
                                    val teamLabel = if (seatIdx % 2 == 0) "Team A" else "Team B"
                                    val teamColor = if (seatIdx % 2 == 0) TeamAGold else TeamBRuby
                                    val peer = lobbyState.connectedPeers.firstOrNull { it.seatIndex == seatIdx }
                                    val seatTitle = when {
                                        seatIdx == 0 -> playerName
                                        peer != null -> peer.name
                                        else -> "AI Bot (Auto-fill)"
                                    }
                                    val isHuman = seatIdx == 0 || peer != null
                                    val connStatus = when {
                                        seatIdx == 0 && lobbyState.isHost -> ConnectionStatus.CONNECTED
                                        seatIdx == 0 && lobbyState.status is TransportStatus.Connecting -> ConnectionStatus.CONNECTING
                                        seatIdx == 0 -> ConnectionStatus.WAITING
                                        peer != null -> ConnectionStatus.CONNECTED
                                        else -> ConnectionStatus.AI_BOT
                                    }

                                    PlayerAvatar(
                                        username = seatTitle,
                                        connectionStatus = connStatus,
                                        avatarSize = 40.dp,
                                        isHost = seatIdx == 0,
                                        isAi = !isHuman,
                                        subtitle = "Seat ${seatIdx + 1} · $teamLabel",
                                        accentColor = teamColor
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = onStartHostedMatch,
                                    enabled = lobbyState.isHost,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AntiqueGold,
                                        contentColor = EmeraldDeep
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("launch_multiplayer_match_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Text("  Deal & Start Match")
                                }
                            }
                        }
                    }
                } else {
                    // Join Table Tab
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Nearby Tables",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrightGold
                            )
                            OutlinedButton(
                                onClick = {
                                    runWithTransportPermissions(lobbyState.transportType) {
                                        onStartDiscovery(lobbyState.transportType)
                                    }
                                },
                                border = BorderStroke(1.dp, AntiqueGold),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("scan_tables_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = BrightGold, modifier = Modifier.size(16.dp))
                                Text(" Scan", color = BrightGold)
                            }
                        }
                    }

                    if (lobbyState.discoveredEndpoints.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                                border = BorderStroke(1.dp, EmeraldHighlight)
                            ) {
                                Text(
                                    text = if (lobbyState.transportType == TransportType.WIFI_LAN) {
                                        "Tap Scan to discover tables on your Wi-Fi or Hotspot, or enter the Host IP & Port below."
                                    } else {
                                        "Tap Scan to search for nearby active Bluetooth hosts and paired devices. Make sure Bluetooth is ON and the host phone tapped 'Make Phone Discoverable'."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMutedOnDark,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(lobbyState.discoveredEndpoints, key = { it.id }) { endpoint ->
                            Card(
                                onClick = {
                                    runWithTransportPermissions(endpoint.transportType) {
                                        onConnectEndpoint(endpoint)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (endpoint.isActiveNearby) EmeraldSurface else EmeraldCardSurface
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (endpoint.isActiveNearby) BrightGold else EmeraldHighlight
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = endpoint.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextOnDark
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = if (endpoint.isActiveNearby) {
                                                    AntiqueGold.copy(alpha = 0.25f)
                                                } else {
                                                    EmeraldHighlight.copy(alpha = 0.5f)
                                                }
                                            ) {
                                                Text(
                                                    text = if (endpoint.isActiveNearby) "ACTIVE" else "PAIRED",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (endpoint.isActiveNearby) BrightGold else TextMutedOnDark,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = endpoint.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMutedOnDark
                                        )
                                    }
                                    Text(
                                        text = "JOIN",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BrightGold
                                    )
                                }
                            }
                        }
                    }

                    if (lobbyState.transportType == TransportType.WIFI_LAN) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                                border = BorderStroke(1.dp, EmeraldHighlight)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Direct Wi-Fi IP Connection",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = BrightGold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = manualIp,
                                            onValueChange = { manualIp = it },
                                            label = { Text("Host IP") },
                                            placeholder = { Text("192.168.1.10") },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = AntiqueGold,
                                                unfocusedBorderColor = EmeraldHighlight,
                                                focusedTextColor = TextOnDark,
                                                unfocusedTextColor = TextOnDark
                                            ),
                                            modifier = Modifier.weight(2f)
                                        )
                                        OutlinedTextField(
                                            value = manualPort,
                                            onValueChange = { manualPort = it.filter { ch -> ch.isDigit() } },
                                            label = { Text("Port") },
                                            placeholder = { Text("41234") },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = AntiqueGold,
                                                unfocusedBorderColor = EmeraldHighlight,
                                                focusedTextColor = TextOnDark,
                                                unfocusedTextColor = TextOnDark
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val portNum = manualPort.toIntOrNull() ?: return@Button
                                            if (manualIp.isNotBlank()) {
                                                onConnectManualIp(manualIp, portNum)
                                            }
                                        },
                                        enabled = manualIp.isNotBlank() && (manualPort.toIntOrNull() ?: 0) > 0,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AntiqueGold,
                                            contentColor = EmeraldDeep
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Connect to IP")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
