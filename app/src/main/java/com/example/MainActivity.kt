package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.game.RuleSet
import com.example.online.GoogleAuthManager
import com.example.online.OnlineViewModel
import com.example.ui.Royal29ViewModel
import com.example.ui.components.LocalCardBackDesign
import com.example.ui.screens.GameLobby
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardAndOnlineScreen
import com.example.ui.screens.LocalMultiplayerLobbyScreen
import com.example.ui.screens.MatchSetupScreen
import com.example.ui.screens.RulesGuideScreen
import com.example.ui.theme.Royal29Theme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val SETUP = "setup"
    const val GAME_LOBBY = "game_lobby"
    const val MULTIPLAYER = "multiplayer"
    const val TABLE = "table"
    const val LEADERBOARD = "leaderboard"
    const val RULES = "rules"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Royal29Theme {
                Royal29App()
            }
        }
    }
}

@Composable
fun Royal29App(viewModel: Royal29ViewModel = viewModel()) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val scope = rememberCoroutineScope()

    var firstFrameRendered by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        firstFrameRendered = true
    }

    DisposableEffect(firstFrameRendered) {
        if (!firstFrameRendered) {
            onDispose { }
        } else {
            currentUser = Firebase.auth.currentUser
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                if (auth.currentUser != null) {
                    authErrorMessage = null
                }
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose {
                Firebase.auth.removeAuthStateListener(listener)
            }
        }
    }

    LaunchedEffect(firstFrameRendered) {
        if (firstFrameRendered && Firebase.auth.currentUser == null) {
            currentUser = GoogleAuthManager.attemptAutoSignIn(context)
        }
    }

    val config by viewModel.draftConfig.collectAsStateWithLifecycle()

    // Strict Auth-Gated Isolation: OnlineViewModel and all Firestore listeners exist ONLY while signed in
    val onlineViewModel: OnlineViewModel? = currentUser?.let { signedInUser ->
        key(signedInUser.uid) {
            viewModel<OnlineViewModel>(
                key = "online_${signedInUser.uid}",
                factory = OnlineViewModel.Factory(
                    application = application,
                    user = signedInUser,
                    playerDisplayName = config.playerName,
                    playerAvatarId = config.avatarId
                )
            )
        }
    }

    LaunchedEffect(onlineViewModel, config.playerName, config.avatarId) {
        onlineViewModel?.syncPlayerProfile(config.playerName, config.avatarId)
    }

    val navController = rememberNavController()
    val offlineGameState by viewModel.gameState.collectAsStateWithLifecycle()
    val offlineLocalSeat by viewModel.localSeatIndex.collectAsStateWithLifecycle()
    val offlineIsRemote by viewModel.isRemoteClient.collectAsStateWithLifecycle()
    val lobbyState by viewModel.lobbyState.collectAsStateWithLifecycle()
    val leaderboard by viewModel.localLeaderboard.collectAsStateWithLifecycle()
    val matchHistory by viewModel.matchHistory.collectAsStateWithLifecycle()
    val shouldNavigateOffline by viewModel.shouldNavigateToTable.collectAsStateWithLifecycle()

    val onlineGameState = onlineViewModel?.onlineGameState?.collectAsStateWithLifecycle()?.value
    val onlineLocalSeat = onlineViewModel?.localSeatIndex?.collectAsStateWithLifecycle()?.value ?: 0
    val onlineIsRemote = onlineViewModel?.isRemoteGuest?.collectAsStateWithLifecycle()?.value ?: false
    val onlineStatusBanner = onlineViewModel?.statusBanner?.collectAsStateWithLifecycle()?.value
    val shouldNavigateOnline = onlineViewModel?.shouldNavigateToTable?.collectAsStateWithLifecycle()?.value ?: false

    LaunchedEffect(shouldNavigateOffline) {
        if (shouldNavigateOffline) {
            viewModel.consumeNavigateToTable()
            navController.navigate(Routes.TABLE) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(shouldNavigateOnline) {
        if (shouldNavigateOnline && onlineViewModel != null) {
            onlineViewModel.consumeNavigateToTable()
            navController.navigate(Routes.TABLE) {
                launchSingleTop = true
            }
        }
    }

    CompositionLocalProvider(LocalCardBackDesign provides config.cardBackDesign) {
        NavHost(
            navController = navController,
            startDestination = Routes.HOME
        ) {
        composable(Routes.HOME) {
            HomeScreen(
                config = config,
                topStat = leaderboard.firstOrNull { it.playerName == config.playerName } ?: leaderboard.firstOrNull(),
                onQuickPlay29 = {
                    onlineViewModel?.leaveOnlineRoom()
                    viewModel.startQuickSoloMatch(RuleSet.STANDARD_29)
                    navController.navigate(Routes.TABLE)
                },
                onQuickPlay32 = {
                    onlineViewModel?.leaveOnlineRoom()
                    viewModel.startQuickSoloMatch(RuleSet.EXPANDED_32)
                    navController.navigate(Routes.TABLE)
                },
                onOpenSetup = { navController.navigate(Routes.SETUP) },
                onOpenGameLobby = { navController.navigate(Routes.GAME_LOBBY) },
                onOpenMultiplayer = { navController.navigate(Routes.MULTIPLAYER) },
                onOpenLeaderboard = { navController.navigate(Routes.LEADERBOARD) },
                onOpenRules = { navController.navigate(Routes.RULES) }
            )
        }

        composable(Routes.GAME_LOBBY) {
            GameLobby(
                currentUser = currentUser,
                isSigningIn = isSigningIn,
                authErrorMessage = authErrorMessage,
                draftConfig = config,
                onlineViewModel = onlineViewModel,
                onSelectRuleSet = { ruleSet ->
                    viewModel.updateDraftConfig { it.copy(ruleSet = ruleSet) }
                },
                onSelectAvatar = { avatarId ->
                    viewModel.updateDraftConfig { it.copy(avatarId = avatarId) }
                },
                onGoogleSignInClick = {
                    if (isSigningIn) return@GameLobby
                    scope.launch {
                        isSigningIn = true
                        authErrorMessage = null
                        val result = GoogleAuthManager.signInWithGoogleButton(context)
                        result.onFailure { err ->
                            authErrorMessage = GoogleAuthManager.formatSignInFailure(err)
                        }
                        isSigningIn = false
                    }
                },
                onOpenLocalMultiplayer = {
                    navController.navigate(Routes.MULTIPLAYER) {
                        popUpTo(Routes.HOME)
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETUP) {
            MatchSetupScreen(
                config = config,
                onUpdateConfig = { viewModel.updateDraftConfig(it) },
                onStartMatch = {
                    onlineViewModel?.leaveOnlineRoom()
                    viewModel.startSoloMatch()
                    navController.navigate(Routes.TABLE) {
                        popUpTo(Routes.HOME)
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.MULTIPLAYER) {
            LocalMultiplayerLobbyScreen(
                lobbyState = lobbyState,
                playerName = config.playerName,
                hasBluetoothPermissions = viewModel.sessionManager.bluetoothTransport.hasRequiredPermissions(),
                onCheckBluetoothPermissions = {
                    viewModel.sessionManager.bluetoothTransport.hasRequiredPermissions()
                },
                requiredBluetoothPermissions = viewModel.sessionManager.bluetoothTransport.requiredPermissions(),
                isBluetoothDiscoverable = viewModel.sessionManager.bluetoothTransport.isDiscoverable(),
                onCreateDiscoverableIntent = {
                    viewModel.sessionManager.bluetoothTransport.createDiscoverableIntent()
                },
                onSelectTransport = { viewModel.sessionManager.selectTransport(it) },
                onHostConfigChanged = { rule, pts -> viewModel.updateHostLobbyConfig(rule, pts) },
                onStartHosting = { viewModel.startHostingLobby(it) },
                onStartDiscovery = { viewModel.startDiscoveryLobby(it) },
                onConnectEndpoint = { viewModel.connectToEndpoint(it) },
                onConnectManualIp = { ip, port -> viewModel.connectManualWifi(ip, port) },
                onStartHostedMatch = {
                    onlineViewModel?.leaveOnlineRoom()
                    viewModel.startHostedMultiplayerMatch()
                },
                onStopSession = { viewModel.sessionManager.stopSession() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.TABLE) {
            if (onlineGameState != null && onlineViewModel != null) {
                GameTableScreen(
                    state = onlineGameState,
                    localSeatIndex = onlineLocalSeat,
                    isRemoteClient = onlineIsRemote,
                    onlineStatusBanner = onlineStatusBanner,
                    onDismissStatusBanner = { onlineViewModel.clearBanner() },
                    soundEnabled = config.soundEnabled,
                    onToggleSound = {
                        viewModel.updateDraftConfig { it.copy(soundEnabled = !it.soundEnabled) }
                    },
                    tableFeltTheme = config.tableFeltTheme,
                    cardBackDesign = config.cardBackDesign,
                    onBid = { onlineViewModel.onBidClicked(it) },
                    onPass = { onlineViewModel.onPassClicked() },
                    onDouble = { onlineViewModel.onDoubleClicked() },
                    onSelectTrump = { onlineViewModel.onSelectTrumpClicked(it) },
                    onRevealTrump = { onlineViewModel.onRevealTrumpClicked() },
                    onPlayCard = { onlineViewModel.onPlayCardClicked(it) },
                    onNextRound = { onlineViewModel.onNextRoundClicked() },
                    onRematch = {
                        onlineViewModel.onLeaveOrRematchCompletedOnlineMatch()
                        navController.popBackStack(Routes.LEADERBOARD, inclusive = false)
                    },
                    onLeaveTable = {
                        onlineViewModel.leaveOnlineRoom()
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    }
                )
            } else if (offlineGameState != null) {
                GameTableScreen(
                    state = offlineGameState!!,
                    localSeatIndex = offlineLocalSeat,
                    isRemoteClient = offlineIsRemote,
                    soundEnabled = config.soundEnabled,
                    onToggleSound = {
                        viewModel.updateDraftConfig { it.copy(soundEnabled = !it.soundEnabled) }
                    },
                    tableFeltTheme = config.tableFeltTheme,
                    cardBackDesign = config.cardBackDesign,
                    onBid = { viewModel.onBidClicked(it) },
                    onPass = { viewModel.onPassClicked() },
                    onDouble = { viewModel.onDoubleClicked() },
                    onSelectTrump = { viewModel.onSelectTrumpClicked(it) },
                    onRevealTrump = { viewModel.onRevealTrumpClicked() },
                    onPlayCard = { viewModel.onPlayCardClicked(it) },
                    onNextRound = { viewModel.onNextRoundClicked() },
                    onRematch = { viewModel.onRematchClicked() },
                    onLeaveTable = {
                        viewModel.leaveMatch()
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            }
        }

        composable(Routes.LEADERBOARD) {
            LeaderboardAndOnlineScreen(
                currentUser = currentUser,
                isSigningIn = isSigningIn,
                authErrorMessage = authErrorMessage,
                draftConfig = config,
                onlineViewModel = onlineViewModel,
                localLeaderboard = leaderboard,
                matchHistory = matchHistory,
                onSelectAvatar = { avatarId ->
                    viewModel.updateDraftConfig { it.copy(avatarId = avatarId) }
                },
                onGoogleSignInClick = {
                    if (isSigningIn) return@LeaderboardAndOnlineScreen
                    scope.launch {
                        isSigningIn = true
                        authErrorMessage = null
                        val result = GoogleAuthManager.signInWithGoogleButton(context)
                        result.onFailure { err ->
                            authErrorMessage = GoogleAuthManager.formatSignInFailure(err)
                        }
                        isSigningIn = false
                    }
                },
                onSignOutClick = {
                    scope.launch {
                        onlineViewModel?.leaveOnlineRoom()
                        GoogleAuthManager.signOut(context)
                    }
                },
                onOpenLocalMultiplayer = {
                    navController.navigate(Routes.MULTIPLAYER) {
                        popUpTo(Routes.HOME)
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.RULES) {
            RulesGuideScreen(
                onBack = { navController.popBackStack() }
            )
        }
        }
    }
}
