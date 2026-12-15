package com.example.online

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.Royal29Database
import com.example.data.StatsRepository
import com.example.game.AiDifficulty
import com.example.game.AvatarCatalog
import com.example.game.ConnectivityMode
import com.example.game.GameAi
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.MatchConfig
import com.example.game.PlayingCard
import com.example.game.RuleSet
import com.example.game.Suit
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface OnlineUiState<out T> {
    data object Loading : OnlineUiState<Nothing>
    data class Success<T>(val data: T) : OnlineUiState<T>
    data class Error(val message: String) : OnlineUiState<Nothing>
}

class OnlineViewModel(
    application: Application,
    private val user: FirebaseUser,
    initialDisplayName: String,
    initialAvatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID
) : ViewModel() {

    private val repo = OnlineRepository.create(application)
    private val statsRepo = StatsRepository(Royal29Database.getInstance(application).matchDao())
    private var currentDisplayName: String = initialDisplayName
    private var currentAvatarId: String = AvatarCatalog.sanitizeId(initialAvatarId)

    val globalLeaderboard: StateFlow<OnlineUiState<List<LeaderboardEntryDoc>>> =
        repo.observeGlobalLeaderboard()
            .map<List<LeaderboardEntryDoc>, OnlineUiState<List<LeaderboardEntryDoc>>> {
                OnlineUiState.Success(it)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(OnlineUiState.Error(e.message ?: "Unable to load global leaderboard."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), OnlineUiState.Loading)

    val publicWaitingRooms: StateFlow<OnlineUiState<List<OnlineRoomDoc>>> =
        repo.observePublicWaitingRooms()
            .map<List<OnlineRoomDoc>, OnlineUiState<List<OnlineRoomDoc>>> {
                OnlineUiState.Success(it)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(OnlineUiState.Error(e.message ?: "Unable to load public tables."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), OnlineUiState.Loading)

    private val _activeRoomCode = MutableStateFlow<String?>(null)
    val activeRoomCode: StateFlow<String?> = _activeRoomCode.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _activeRoom = MutableStateFlow<OnlineRoomDoc?>(null)
    val activeRoom: StateFlow<OnlineRoomDoc?> = _activeRoom.asStateFlow()

    private val _hostAuthoritativeState = MutableStateFlow<GameState?>(null)
    private val _guestSyncedState = MutableStateFlow<GameState?>(null)

    private val _onlineGameState = MutableStateFlow<GameState?>(null)
    val onlineGameState: StateFlow<GameState?> = _onlineGameState.asStateFlow()

    private val _localSeatIndex = MutableStateFlow(0)
    val localSeatIndex: StateFlow<Int> = _localSeatIndex.asStateFlow()

    private val _isRemoteGuest = MutableStateFlow(false)
    val isRemoteGuest: StateFlow<Boolean> = _isRemoteGuest.asStateFlow()

    private val _shouldNavigateToTable = MutableStateFlow(false)
    val shouldNavigateToTable: StateFlow<Boolean> = _shouldNavigateToTable.asStateFlow()

    private var automationJob: Job? = null
    private val hostPublishChannel = Channel<Unit>(Channel.CONFLATED)
    private val processedActionIds = mutableSetOf<String>()
    private val recordedRoomCodes = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            repo.ensureLeaderboardProfile(user, currentDisplayName, currentAvatarId)
        }

        // Serialized single-writer publisher loop so Firestore batches never commit out-of-order
        viewModelScope.launch {
            for (trigger in hostPublishChannel) {
                val room = _activeRoom.value ?: continue
                val state = _hostAuthoritativeState.value ?: continue
                if (room.hostId != user.uid) continue

                var result = repo.publishHostGameState(room, state)
                if (result.isFailure) {
                    delay(450L)
                    val retryRoom = _activeRoom.value
                    val retryState = _hostAuthoritativeState.value
                    if (retryRoom != null && retryState != null && retryRoom.roomCode == room.roomCode) {
                        result = repo.publishHostGameState(retryRoom, retryState)
                    }
                }
                result.onFailure { err ->
                    _statusBanner.value = err.message ?: "Syncing table state failed. Check connection."
                }
            }
        }

        // Observe active room & seat hand for guests (and room status for host)
        viewModelScope.launch {
            @Suppress("OPT_IN_USAGE")
            _activeRoomCode.flatMapLatest { code ->
                if (code == null) {
                    flowOf(null to null)
                } else {
                    combine(
                        repo.observeRoom(code),
                        repo.observeSeatHand(code, user.uid)
                    ) { room, hand -> room to hand }
                }
            }.catch { e ->
                if (e is CancellationException) throw e
                _statusBanner.value = e.message ?: "Room sync interrupted."
            }.collect { (room, seatHand) ->
                _activeRoom.value = room
                if (room == null) {
                    if (_onlineGameState.value != null) {
                        _onlineGameState.value = null
                    }
                    return@collect
                }
                val isHost = room.hostId == user.uid
                val mySeat = room.seatUids.indexOf(user.uid).coerceAtLeast(0)
                _localSeatIndex.value = mySeat
                _isRemoteGuest.value = !isHost

                if (!isHost && (room.status == "PLAYING" || room.status == "FINISHED")) {
                    val wasNull = _guestSyncedState.value == null
                    val mapped = repo.toRemoteGameState(room, seatHand, user.uid)
                    _guestSyncedState.value = mapped
                    _onlineGameState.value = mapped
                    if (wasNull) {
                        _shouldNavigateToTable.value = true
                    }
                    maybeRecordFinishedMatch(room.roomCode, mapped, mySeat)
                }
            }
        }

        // Host-only listener for guest actions on the active room
        viewModelScope.launch {
            @Suppress("OPT_IN_USAGE")
            _activeRoom
                .map { room -> if (room != null && room.hostId == user.uid) room.roomCode else null }
                .distinctUntilChanged()
                .flatMapLatest { code ->
                    if (code == null) {
                        flowOf(emptyList())
                    } else {
                        repo.observeRoomActions(code, user.uid)
                    }
                }.catch { e ->
                    if (e is CancellationException) throw e
                    if (_activeRoom.value?.hostId == user.uid) {
                        _statusBanner.value = e.message
                    }
                }.collect { actions ->
                    val room = _activeRoom.value ?: return@collect
                    if (room.hostId != user.uid) return@collect
                    if (_hostAuthoritativeState.value == null) return@collect
                    for (action in actions) {
                        if (action.id.isBlank() || !processedActionIds.add(action.id)) continue
                        val expectedUid = room.seatUids.getOrNull(action.seatIndex.toInt())
                        if (expectedUid == action.senderUid) {
                            applyGuestActionAsHost(action.seatIndex.toInt(), action)
                        }
                        viewModelScope.launch {
                            repo.deleteProcessedAction(room.roomCode, action.id)
                        }
                    }
                }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun consumeNavigateToTable() {
        _shouldNavigateToTable.value = false
    }

    fun syncPlayerProfile(displayName: String, avatarId: String) {
        val nextName = displayName.trim().ifBlank { currentDisplayName }
        val nextAvatar = AvatarCatalog.sanitizeId(avatarId)
        if (nextName == currentDisplayName && nextAvatar == currentAvatarId) return
        currentDisplayName = nextName
        currentAvatarId = nextAvatar
        viewModelScope.launch {
            repo.ensureLeaderboardProfile(user, nextName, nextAvatar)
            val waitingRoom = _activeRoom.value
            if (waitingRoom != null && waitingRoom.status == "WAITING") {
                repo.updateWaitingRoomMemberProfile(user, waitingRoom.roomCode, nextName, nextAvatar)
            }
        }
    }

    fun createOnlineRoom(
        ruleSet: RuleSet,
        targetMatchPoints: Int,
        pairBonusEnabled: Boolean,
        publicRoom: Boolean
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _statusBanner.value = null
            val res = repo.createRoom(
                user = user,
                fallbackName = currentDisplayName,
                avatarId = currentAvatarId,
                ruleSet = ruleSet,
                targetMatchPoints = targetMatchPoints,
                pairBonusEnabled = pairBonusEnabled,
                publicRoom = publicRoom
            )
            res.onSuccess { room ->
                processedActionIds.clear()
                _activeRoom.value = room
                _activeRoomCode.value = room.roomCode
                _statusBanner.value = "Room ${room.roomCode} ready. Share the code or deal with AI fill!"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Failed to create room."
            }
            _isBusy.value = false
        }
    }

    fun quickMatch(
        ruleSet: RuleSet,
        targetMatchPoints: Int,
        pairBonusEnabled: Boolean
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _statusBanner.value = null
            val res = repo.quickMatchOrCreate(
                user = user,
                fallbackName = currentDisplayName,
                avatarId = currentAvatarId,
                ruleSet = ruleSet,
                targetMatchPoints = targetMatchPoints,
                pairBonusEnabled = pairBonusEnabled
            )
            res.onSuccess { room ->
                processedActionIds.clear()
                _activeRoom.value = room
                _activeRoomCode.value = room.roomCode
                _statusBanner.value = if (room.hostId == user.uid) {
                    "Created public table ${room.roomCode}. Waiting for players or tap Deal & Start."
                } else {
                    "Joined ${room.hostName}'s table (${room.roomCode})!"
                }
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Quick match failed."
            }
            _isBusy.value = false
        }
    }

    fun joinRoomByCode(rawCode: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _statusBanner.value = null
            val res = repo.joinRoomByCode(user, currentDisplayName, currentAvatarId, rawCode)
            res.onSuccess { room ->
                processedActionIds.clear()
                _activeRoom.value = room
                _activeRoomCode.value = room.roomCode
                _statusBanner.value = "Joined table ${room.roomCode}!"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Could not join room."
            }
            _isBusy.value = false
        }
    }

    fun leaveOnlineRoom() {
        automationJob?.cancel()
        val room = _activeRoom.value
        _activeRoomCode.value = null
        _activeRoom.value = null
        _hostAuthoritativeState.value = null
        _guestSyncedState.value = null
        _onlineGameState.value = null
        _isRemoteGuest.value = false
        processedActionIds.clear()
        if (room != null && room.status == "WAITING") {
            viewModelScope.launch {
                repo.leaveWaitingRoom(user, room)
            }
        }
    }

    fun startHostedOnlineMatch(aiDifficulty: AiDifficulty = AiDifficulty.SHARP) {
        val room = _activeRoom.value ?: return
        if (room.hostId != user.uid || room.status != "WAITING") return
        val ruleSet = RuleSet.entries.firstOrNull { it.name == room.ruleSetName } ?: RuleSet.STANDARD_29
        val hostAvatar = room.seatAvatars.firstOrNull()?.takeIf { it.isNotBlank() } ?: currentAvatarId
        val config = MatchConfig(
            ruleSet = ruleSet,
            targetMatchPoints = room.targetMatchPoints.toInt(),
            pairBonusEnabled = room.pairBonusEnabled,
            aiDifficulty = aiDifficulty,
            playerName = room.seatNames.firstOrNull() ?: currentDisplayName,
            connectivityMode = ConnectivityMode.ONLINE_CLOUD,
            avatarId = hostAvatar
        )
        val guestPeers = room.seatUids.drop(1).zip(room.seatNames.drop(1))
        val guestAvatars = room.seatUids.drop(1).mapIndexedNotNull { idx, uid ->
            room.seatAvatars.getOrNull(idx + 1)?.takeIf { it.isNotBlank() }?.let { uid to it }
        }.toMap()
        val seats = GameEngine.createSeats(
            ruleSet = ruleSet,
            localPlayerName = config.playerName,
            humanPeers = guestPeers,
            localAvatarId = hostAvatar,
            humanPeerAvatars = guestAvatars
        )
        val initial = GameEngine.startNewMatch(config, seats)
        processedActionIds.clear()
        recordedRoomCodes.remove(room.roomCode)
        _isRemoteGuest.value = false
        _localSeatIndex.value = 0
        commitHostState(initial)
        _shouldNavigateToTable.value = true
    }

    // --- Table Actions (Host executes directly; Guest submits signed action doc) ---

    fun onBidClicked(amount: Int) = dispatchAction("BID", intValue = amount) { state, seat ->
        GameEngine.submitBid(state, seat, amount)
    }

    fun onPassClicked() = dispatchAction("PASS") { state, seat ->
        GameEngine.submitBid(state, seat, null)
    }

    fun onDoubleClicked() = dispatchAction("DOUBLE") { state, seat ->
        GameEngine.submitDouble(state, seat)
    }

    fun onSelectTrumpClicked(suit: Suit) =
        dispatchAction("SELECT_TRUMP", stringValue = suit.code) { state, seat ->
            GameEngine.selectTrump(state, seat, suit)
        }

    fun onRevealTrumpClicked() = dispatchAction("REVEAL_TRUMP") { state, seat ->
        GameEngine.revealTrump(state, seat)
    }

    fun onPlayCardClicked(card: PlayingCard) =
        dispatchAction("PLAY_CARD", stringValue = card.id) { state, seat ->
            GameEngine.playCard(state, seat, card)
        }

    fun onNextRoundClicked() = dispatchAction("NEXT_ROUND") { state, _ ->
        if (state.phase == GamePhase.ROUND_COMPLETE) GameEngine.startNextRound(state) else state
    }

    fun onLeaveOrRematchCompletedOnlineMatch() {
        leaveOnlineRoom()
    }

    private inline fun dispatchAction(
        actionType: String,
        intValue: Int = -1,
        stringValue: String = "",
        hostTransform: (GameState, Int) -> GameState
    ) {
        val room = _activeRoom.value ?: return
        val mySeat = _localSeatIndex.value
        if (room.hostId != user.uid) {
            viewModelScope.launch {
                val res = repo.submitGuestAction(user, room, mySeat, actionType, intValue, stringValue)
                res.onFailure { err ->
                    _statusBanner.value = err.message ?: "Action failed to send. Tap again."
                }
            }
            return
        }
        val current = _hostAuthoritativeState.value ?: return
        val next = hostTransform(current, mySeat)
        if (next != current) {
            commitHostState(next)
        }
    }

    private fun applyGuestActionAsHost(seatIndex: Int, action: RoomActionDoc) {
        val current = _hostAuthoritativeState.value ?: return
        val next = when (action.actionType) {
            "BID" -> if (action.intValue > 0) GameEngine.submitBid(current, seatIndex, action.intValue.toInt()) else current
            "PASS" -> GameEngine.submitBid(current, seatIndex, null)
            "DOUBLE" -> GameEngine.submitDouble(current, seatIndex)
            "SELECT_TRUMP" -> {
                val suit = Suit.fromCode(action.stringValue)
                GameEngine.selectTrump(current, seatIndex, suit)
            }
            "REVEAL_TRUMP" -> GameEngine.revealTrump(current, seatIndex)
            "PLAY_CARD" -> {
                val card = PlayingCard.fromId(action.stringValue)
                if (card != null) GameEngine.playCard(current, seatIndex, card) else current
            }
            "NEXT_ROUND" -> {
                if (current.phase == GamePhase.ROUND_COMPLETE) GameEngine.startNextRound(current) else current
            }
            else -> current
        }
        if (next != current) {
            commitHostState(next)
        }
    }

    private fun commitHostState(newState: GameState) {
        _hostAuthoritativeState.value = newState
        _onlineGameState.value = newState
        val room = _activeRoom.value
        if (room != null) {
            hostPublishChannel.trySend(Unit)
            maybeRecordFinishedMatch(room.roomCode, newState, 0)
        }
        scheduleAutomationIfNeeded(newState)
    }

    private fun scheduleAutomationIfNeeded(state: GameState) {
        automationJob?.cancel()
        val room = _activeRoom.value ?: return
        if (room.hostId != user.uid) return

        if (state.trickPendingResolution) {
            automationJob = viewModelScope.launch {
                delay(1100L)
                val latest = _hostAuthoritativeState.value ?: return@launch
                if (latest.trickPendingResolution) {
                    val resolved = GameEngine.resolveCompletedTrick(latest)
                    if (resolved != latest) {
                        commitHostState(resolved)
                    }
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

        automationJob = viewModelScope.launch {
            delay(650L)
            val latest = _hostAuthoritativeState.value ?: return@launch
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
            if (next != latest) {
                commitHostState(next)
            }
        }
    }

    private fun maybeRecordFinishedMatch(roomCode: String, state: GameState, localSeat: Int) {
        if (state.phase != GamePhase.MATCH_COMPLETE) return
        if (!recordedRoomCodes.add(roomCode)) return

        val myTeam = state.seats.getOrNull(localSeat)?.teamIndex ?: 0
        val won = state.winningTeam == myTeam
        val myScore = if (myTeam == 0) state.teamAMatchScore else state.teamBMatchScore
        val bestWonBid = state.roundHistory
            .filter { it.bidderTeam == myTeam && it.bidderWon }
            .maxOfOrNull { it.bidAmount }
            ?: if (won && state.highestBidderSeat != null &&
                state.seats.getOrNull(state.highestBidderSeat)?.teamIndex == myTeam
            ) state.highestBid else 0

        viewModelScope.launch {
            statsRepo.recordCompletedMatch(state, localSeat)
            repo.recordOnlineMatchResult(
                user = user,
                fallbackName = currentDisplayName,
                avatarId = currentAvatarId,
                won = won,
                matchPointsEarned = myScore.coerceAtLeast(0),
                highestBidWon = bestWonBid
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        automationJob?.cancel()
        hostPublishChannel.close()
    }

    class Factory(
        private val application: Application,
        private val user: FirebaseUser,
        private val playerDisplayName: String,
        private val playerAvatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OnlineViewModel(application, user, playerDisplayName, playerAvatarId) as T
        }
    }
}
