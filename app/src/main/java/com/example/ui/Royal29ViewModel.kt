package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MatchRecordEntity
import com.example.data.PlayerStatEntity
import com.example.data.Royal29Database
import com.example.data.StatsRepository
import com.example.data.UserPreferencesRepository
import com.example.game.ConnectivityMode
import com.example.game.GameAi
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.MatchConfig
import com.example.game.PlayingCard
import com.example.game.RuleSet
import com.example.game.Suit
import com.example.multiplayer.DiscoveredEndpoint
import com.example.multiplayer.LobbyUiState
import com.example.multiplayer.MultiplayerSessionManager
import com.example.multiplayer.NetworkPacket
import com.example.multiplayer.TransportType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class Royal29ViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = UserPreferencesRepository(application)
    private val statsRepo = StatsRepository(Royal29Database.getInstance(application).matchDao())
    val sessionManager = MultiplayerSessionManager(application)

    val savedConfig: StateFlow<MatchConfig> = prefsRepo.matchConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), MatchConfig())

    val matchHistory: StateFlow<List<MatchRecordEntity>> = statsRepo.matchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val localLeaderboard: StateFlow<List<PlayerStatEntity>> = statsRepo.localLeaderboard
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lobbyState: StateFlow<LobbyUiState> = sessionManager.lobbyState

    private val _draftConfig = MutableStateFlow(MatchConfig())
    val draftConfig: StateFlow<MatchConfig> = _draftConfig.asStateFlow()

    private val _gameState = MutableStateFlow<GameState?>(null)
    val gameState: StateFlow<GameState?> = _gameState.asStateFlow()

    private val _localSeatIndex = MutableStateFlow(0)
    val localSeatIndex: StateFlow<Int> = _localSeatIndex.asStateFlow()

    private val _isRemoteClient = MutableStateFlow(false)
    val isRemoteClient: StateFlow<Boolean> = _isRemoteClient.asStateFlow()

    private val _shouldNavigateToTable = MutableStateFlow(false)
    val shouldNavigateToTable: StateFlow<Boolean> = _shouldNavigateToTable.asStateFlow()

    private var turnLoopJob: Job? = null
    private var recordedMatchId: String? = null

    init {
        viewModelScope.launch {
            prefsRepo.matchConfigFlow.collect { loaded ->
                _draftConfig.value = loaded
            }
        }

        sessionManager.onRemoteGameStateReceived = { remoteState, seatIndex ->
            _isRemoteClient.value = true
            _localSeatIndex.value = seatIndex
            _gameState.value = remoteState
            _shouldNavigateToTable.value = true
            maybeRecordCompletedMatch(remoteState, seatIndex)
        }

        sessionManager.onRemoteActionReceived = { seatIndex, packet ->
            viewModelScope.launch {
                applyRemoteAction(seatIndex, packet)
            }
        }
    }

    fun consumeNavigateToTable() {
        _shouldNavigateToTable.value = false
    }

    fun updateDraftConfig(transform: (MatchConfig) -> MatchConfig) {
        val updated = transform(_draftConfig.value)
        _draftConfig.value = updated
        viewModelScope.launch {
            prefsRepo.saveConfig(updated)
        }
    }

    fun startQuickSoloMatch(ruleSet: RuleSet) {
        val config = _draftConfig.value.copy(
            ruleSet = ruleSet,
            connectivityMode = ConnectivityMode.SOLO_AI
        )
        updateDraftConfig { config }
        startSoloMatch(config)
    }

    fun startSoloMatch(config: MatchConfig = _draftConfig.value) {
        sessionManager.stopSession()
        _isRemoteClient.value = false
        _localSeatIndex.value = 0
        recordedMatchId = null
        val soloConfig = config.copy(connectivityMode = ConnectivityMode.SOLO_AI)
        val seats = GameEngine.createSeats(
            ruleSet = soloConfig.ruleSet,
            localPlayerName = soloConfig.playerName,
            localAvatarId = soloConfig.avatarId
        )
        val initialState = GameEngine.startNewMatch(soloConfig, seats)
        commitAuthoritativeState(initialState)
    }

    fun startHostedMultiplayerMatch() {
        val lobby = sessionManager.lobbyState.value
        val mode = when (lobby.transportType) {
            TransportType.WIFI_LAN -> ConnectivityMode.WIFI_LAN
            TransportType.BLUETOOTH -> ConnectivityMode.BLUETOOTH
        }
        val config = _draftConfig.value.copy(
            ruleSet = lobby.ruleSet,
            targetMatchPoints = lobby.targetMatchPoints,
            connectivityMode = mode
        )
        _isRemoteClient.value = false
        _localSeatIndex.value = 0
        recordedMatchId = null
        val peerPairs = lobby.connectedPeers.sortedBy { it.seatIndex }.map { it.peerId to it.name }
        val seats = GameEngine.createSeats(
            ruleSet = config.ruleSet,
            localPlayerName = config.playerName,
            humanPeers = peerPairs,
            localAvatarId = config.avatarId
        )
        val initialState = GameEngine.startNewMatch(config, seats)
        commitAuthoritativeState(initialState)
        _shouldNavigateToTable.value = true
    }

    fun startHostingLobby(transportType: TransportType) {
        val config = _draftConfig.value
        sessionManager.startHosting(config, transportType)
    }

    fun startDiscoveryLobby(transportType: TransportType) {
        sessionManager.startDiscovery(transportType)
    }

    fun connectToEndpoint(endpoint: DiscoveredEndpoint) {
        sessionManager.connectToEndpoint(endpoint, _draftConfig.value.playerName)
    }

    fun connectManualWifi(ip: String, port: Int) {
        sessionManager.connectManualWifiIp(ip, port, _draftConfig.value.playerName)
    }

    fun updateHostLobbyConfig(ruleSet: RuleSet, targetPoints: Int) {
        updateDraftConfig { it.copy(ruleSet = ruleSet, targetMatchPoints = targetPoints) }
        sessionManager.updateHostConfig(ruleSet, targetPoints)
    }

    fun leaveMatch() {
        turnLoopJob?.cancel()
        _gameState.value = null
        _isRemoteClient.value = false
        sessionManager.stopSession()
    }

    // --- Local User Actions ---

    fun onBidClicked(amount: Int) {
        val seat = _localSeatIndex.value
        if (_isRemoteClient.value) {
            sessionManager.sendPlayerActionToHost(seat, "BID", intValue = amount)
            return
        }
        val current = _gameState.value ?: return
        commitAuthoritativeState(GameEngine.submitBid(current, seat, amount))
    }

    fun onPassClicked() {
        val seat = _localSeatIndex.value
        if (_isRemoteClient.value) {
            sessionManager.sendPlayerActionToHost(seat, "PASS")
            return
        }
        val current = _gameState.value ?: return
        commitAuthoritativeState(GameEngine.submitBid(current, seat, null))
    }

    fun onDoubleClicked() {
        val seat = _localSeatIndex.value
        if (_isRemoteClient.value) {
            sessionManager.sendPlayerActionToHost(seat, "DOUBLE")
            return
        }
        val current = _gameState.value ?: return
        commitAuthoritativeState(GameEngine.submitDouble(current, seat))
    }

    fun onSelectTrumpClicked(suit: Suit) {
        val seat = _localSeatIndex.value
        if (_isRemoteClient.value) {
            sessionManager.sendPlayerActionToHost(seat, "SELECT_TRUMP", stringValue = suit.code)
            return
        }
        val current = _gameState.value ?: return
        commitAuthoritativeState(GameEngine.selectTrump(current, seat, suit))
    }

    fun onRevealTrumpClicked() {
        val seat = _localSeatIndex.value
        if (_isRemoteClient.value) {
            sessionManager.sendPlayerActionToHost(seat, "REVEAL_TRUMP")
            return
        }
        val current = _gameState.value ?: return
        commitAuthoritativeState(GameEngine.revealTrump(current, seat))
    }

    fun onPlayCardClicked(card: PlayingCard) {
        val seat = _localSeatIndex.value
        if (_isRemoteClient.value) {
            sessionManager.sendPlayerActionToHost(seat, "PLAY_CARD", stringValue = card.id)
            return
        }
        val current = _gameState.value ?: return
        commitAuthoritativeState(GameEngine.playCard(current, seat, card))
    }

    fun onNextRoundClicked() {
        if (_isRemoteClient.value) {
            sessionManager.sendPlayerActionToHost(_localSeatIndex.value, "NEXT_ROUND")
            return
        }
        val current = _gameState.value ?: return
        commitAuthoritativeState(GameEngine.startNextRound(current))
    }

    fun onRematchClicked() {
        if (_isRemoteClient.value) {
            sessionManager.sendPlayerActionToHost(_localSeatIndex.value, "REMATCH")
            return
        }
        val current = _gameState.value ?: return
        recordedMatchId = null
        val freshSeats = current.seats.map {
            it.copy(hand = emptyList(), hasPassedPhase1 = false, hasPassedPhase2 = false, lastActionLabel = "")
        }
        commitAuthoritativeState(GameEngine.startNewMatch(current.config, freshSeats))
    }

    private fun applyRemoteAction(seatIndex: Int, packet: NetworkPacket) {
        if (_isRemoteClient.value) return
        val current = _gameState.value ?: return
        val next = when (packet.actionType) {
            "BID" -> packet.intValue?.let { GameEngine.submitBid(current, seatIndex, it) } ?: current
            "PASS" -> GameEngine.submitBid(current, seatIndex, null)
            "DOUBLE" -> GameEngine.submitDouble(current, seatIndex)
            "SELECT_TRUMP" -> {
                val suit = packet.stringValue?.let { Suit.fromCode(it) } ?: Suit.SPADES
                GameEngine.selectTrump(current, seatIndex, suit)
            }
            "REVEAL_TRUMP" -> GameEngine.revealTrump(current, seatIndex)
            "PLAY_CARD" -> {
                val card = packet.stringValue?.let { PlayingCard.fromId(it) }
                if (card != null) GameEngine.playCard(current, seatIndex, card) else current
            }
            "NEXT_ROUND" -> {
                if (current.phase == GamePhase.ROUND_COMPLETE) GameEngine.startNextRound(current) else current
            }
            "REMATCH" -> {
                if (current.phase == GamePhase.MATCH_COMPLETE) {
                    recordedMatchId = null
                    val freshSeats = current.seats.map {
                        it.copy(hand = emptyList(), hasPassedPhase1 = false, hasPassedPhase2 = false, lastActionLabel = "")
                    }
                    GameEngine.startNewMatch(current.config, freshSeats)
                } else current
            }
            else -> current
        }
        if (next != current) {
            commitAuthoritativeState(next)
        }
    }

    private fun commitAuthoritativeState(newState: GameState) {
        _gameState.value = newState
        if (newState.config.connectivityMode == ConnectivityMode.WIFI_LAN ||
            newState.config.connectivityMode == ConnectivityMode.BLUETOOTH
        ) {
            sessionManager.broadcastGameState(newState)
        }
        maybeRecordCompletedMatch(newState, _localSeatIndex.value)
        scheduleAutomationIfNeeded(newState)
    }

    private fun scheduleAutomationIfNeeded(state: GameState) {
        turnLoopJob?.cancel()
        if (_isRemoteClient.value) return

        if (state.trickPendingResolution) {
            turnLoopJob = viewModelScope.launch {
                delay(1100L)
                val latest = _gameState.value ?: return@launch
                if (latest.trickPendingResolution) {
                    commitAuthoritativeState(GameEngine.resolveCompletedTrick(latest))
                }
            }
            return
        }

        val activePhase = state.phase in listOf(
            GamePhase.BIDDING_PHASE_1,
            GamePhase.CHOOSING_TRUMP_1,
            GamePhase.BIDDING_PHASE_2,
            GamePhase.CHOOSING_TRUMP_2,
            GamePhase.PLAYING_TRICKS
        )
        if (!activePhase) return

        val seat = state.currentSeat() ?: return
        if (seat.isHuman) return

        turnLoopJob = viewModelScope.launch {
            delay(650L)
            val latest = _gameState.value ?: return@launch
            if (latest.trickPendingResolution || latest.currentTurnSeat != seat.index) return@launch

            val next = when (latest.phase) {
                GamePhase.BIDDING_PHASE_1 -> {
                    val bid = GameAi.chooseBid(latest, seat.index)
                    GameEngine.submitBid(latest, seat.index, bid)
                }
                GamePhase.BIDDING_PHASE_2 -> {
                    if (GameAi.shouldDouble(latest, seat.index)) {
                        GameEngine.submitDouble(latest, seat.index)
                    } else {
                        val bid = GameAi.chooseBid(latest, seat.index)
                        GameEngine.submitBid(latest, seat.index, bid)
                    }
                }
                GamePhase.CHOOSING_TRUMP_1, GamePhase.CHOOSING_TRUMP_2 -> {
                    val trump = GameAi.chooseBestTrumpSuit(seat.hand, latest.ruleSet)
                    GameEngine.selectTrump(latest, seat.index, trump)
                }
                GamePhase.PLAYING_TRICKS -> {
                    var working = latest
                    if (GameAi.shouldRevealTrump(working, seat.index)) {
                        working = GameEngine.revealTrump(working, seat.index)
                    }
                    val card = GameAi.chooseCardToPlay(working, seat.index)
                    GameEngine.playCard(working, seat.index, card)
                }
                else -> latest
            }
            commitAuthoritativeState(next)
        }
    }

    private fun maybeRecordCompletedMatch(state: GameState, localSeatIndex: Int) {
        if (state.phase == GamePhase.MATCH_COMPLETE && recordedMatchId != state.matchId) {
            recordedMatchId = state.matchId
            viewModelScope.launch {
                statsRepo.recordCompletedMatch(state, localSeatIndex)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sessionManager.stopSession()
    }
}
