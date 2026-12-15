package com.example.multiplayer

import android.content.Context
import com.example.game.GameState
import com.example.game.MatchConfig
import com.example.game.RuleSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class LobbyUiState(
    val transportType: TransportType = TransportType.WIFI_LAN,
    val isHost: Boolean = false,
    val status: TransportStatus = TransportStatus.Idle,
    val ruleSet: RuleSet = RuleSet.STANDARD_29,
    val targetMatchPoints: Int = 6,
    val discoveredEndpoints: List<DiscoveredEndpoint> = emptyList(),
    val connectedPeers: List<ConnectedPeer> = emptyList(),
    val localSeatIndex: Int = 0,
    val hostName: String = ""
)

class MultiplayerSessionManager(context: Context) {

    private val wifiTransport = WifiLanTransport(context)
    val bluetoothTransport = BluetoothTransport(context)

    private var activeTransport: LocalTransport? = null
    private val localPeerId = UUID.randomUUID().toString().take(8)

    private val _lobbyState = MutableStateFlow(LobbyUiState())
    val lobbyState: StateFlow<LobbyUiState> = _lobbyState.asStateFlow()

    var onRemoteGameStateReceived: ((GameState, Int) -> Unit)? = null
    var onRemoteActionReceived: ((seatIndex: Int, action: NetworkPacket) -> Unit)? = null

    fun selectTransport(type: TransportType) {
        stopSession()
        _lobbyState.update {
            it.copy(
                transportType = type,
                status = TransportStatus.Idle,
                discoveredEndpoints = emptyList(),
                connectedPeers = emptyList()
            )
        }
    }

    fun updateHostConfig(ruleSet: RuleSet, targetPoints: Int) {
        _lobbyState.update { it.copy(ruleSet = ruleSet, targetMatchPoints = targetPoints) }
        if (_lobbyState.value.isHost) {
            broadcastLobby()
        }
    }

    fun startHosting(config: MatchConfig, transportType: TransportType) {
        stopSession()
        val transport: LocalTransport = when (transportType) {
            TransportType.WIFI_LAN -> wifiTransport
            TransportType.BLUETOOTH -> bluetoothTransport
        }
        activeTransport = transport
        _lobbyState.value = LobbyUiState(
            transportType = transportType,
            isHost = true,
            status = TransportStatus.Hosting("Starting..."),
            ruleSet = config.ruleSet,
            targetMatchPoints = config.targetMatchPoints,
            localSeatIndex = 0,
            hostName = config.playerName
        )

        transport.startHosting(
            hostPlayerName = config.playerName,
            maxRemotePeers = config.ruleSet.playerCount - 1,
            onPeerConnected = { _ -> },
            onPacketReceived = { peerId, packet ->
                handlePacketFromClient(peerId, packet)
            },
            onPeerDisconnected = { peerId ->
                _lobbyState.update { state ->
                    state.copy(connectedPeers = state.connectedPeers.filterNot { it.peerId == peerId })
                }
                broadcastLobby()
            },
            onStatusChanged = { status ->
                _lobbyState.update { it.copy(status = status) }
            }
        )
    }

    fun startDiscovery(transportType: TransportType) {
        activeTransport?.stopDiscovery()
        val transport: LocalTransport = when (transportType) {
            TransportType.WIFI_LAN -> wifiTransport
            TransportType.BLUETOOTH -> bluetoothTransport
        }
        activeTransport = transport
        _lobbyState.update {
            it.copy(
                transportType = transportType,
                isHost = false,
                discoveredEndpoints = emptyList()
            )
        }

        transport.startDiscovery(
            onEndpointFound = { endpoint ->
                _lobbyState.update { state ->
                    val updatedList = mergeDiscoveredEndpoints(state.discoveredEndpoints, endpoint)
                    state.copy(discoveredEndpoints = updatedList)
                }
            },
            onEndpointLost = { id ->
                _lobbyState.update { state ->
                    state.copy(discoveredEndpoints = state.discoveredEndpoints.filterNot { it.id == id })
                }
            },
            onStatusChanged = { status ->
                _lobbyState.update { it.copy(status = status) }
            }
        )
    }

    fun connectToEndpoint(endpoint: DiscoveredEndpoint, localPlayerName: String) {
        val transport: LocalTransport = when (endpoint.transportType) {
            TransportType.WIFI_LAN -> wifiTransport
            TransportType.BLUETOOTH -> bluetoothTransport
        }
        activeTransport = transport
        _lobbyState.update {
            it.copy(
                transportType = endpoint.transportType,
                isHost = false,
                hostName = endpoint.name
            )
        }

        transport.connectToEndpoint(
            endpoint = endpoint,
            localPlayerName = localPlayerName,
            localPeerId = localPeerId,
            onPacketReceived = { packet ->
                handlePacketFromHost(packet)
            },
            onDisconnected = { reason ->
                _lobbyState.update { it.copy(status = TransportStatus.Error(reason)) }
            },
            onStatusChanged = { status ->
                _lobbyState.update { it.copy(status = status) }
            }
        )
    }

    fun connectManualWifiIp(hostIp: String, port: Int, localPlayerName: String) {
        val endpoint = DiscoveredEndpoint(
            id = "$hostIp:$port",
            name = "Table @ $hostIp",
            detail = "$hostIp:$port",
            transportType = TransportType.WIFI_LAN,
            hostAddress = hostIp.trim(),
            port = port
        )
        connectToEndpoint(endpoint, localPlayerName)
    }

    fun broadcastGameState(state: GameState) {
        val transport = activeTransport ?: return
        val peers = _lobbyState.value.connectedPeers
        peers.forEach { peer ->
            val snapshot = MultiplayerCodec.toSnapshot(state, peer.seatIndex)
            transport.sendToPeer(
                peer.peerId,
                NetworkPacket(type = "GAME_STATE_SYNC", snapshot = snapshot)
            )
        }
    }

    fun sendPlayerActionToHost(
        seatIndex: Int,
        actionType: String,
        intValue: Int? = null,
        stringValue: String? = null
    ) {
        activeTransport?.sendToHost(
            NetworkPacket(
                type = "PLAYER_ACTION",
                assignedSeatIndex = seatIndex,
                actionType = actionType,
                intValue = intValue,
                stringValue = stringValue
            )
        )
    }

    private fun handlePacketFromClient(peerId: String, packet: NetworkPacket) {
        when (packet.type) {
            "JOIN_REQUEST" -> {
                val playerName = packet.playerName?.ifBlank { "Friend" } ?: "Friend"
                val currentPeers = _lobbyState.value.connectedPeers
                val maxPlayers = _lobbyState.value.ruleSet.playerCount
                val usedSeats = currentPeers.map { it.seatIndex }.toSet()
                val nextSeat = (1 until maxPlayers).firstOrNull { it !in usedSeats } ?: return

                val newPeer = ConnectedPeer(peerId = peerId, name = playerName, seatIndex = nextSeat)
                _lobbyState.update { it.copy(connectedPeers = it.connectedPeers + newPeer) }

                activeTransport?.sendToPeer(
                    peerId,
                    NetworkPacket(
                        type = "JOIN_ACK",
                        peerId = peerId,
                        assignedSeatIndex = nextSeat,
                        ruleSetName = _lobbyState.value.ruleSet.name,
                        targetMatchPoints = _lobbyState.value.targetMatchPoints
                    )
                )
                broadcastLobby()
            }
            "PLAYER_ACTION" -> {
                val seat = _lobbyState.value.connectedPeers.firstOrNull { it.peerId == peerId }?.seatIndex
                    ?: packet.assignedSeatIndex
                    ?: return
                onRemoteActionReceived?.invoke(seat, packet)
            }
        }
    }

    private fun handlePacketFromHost(packet: NetworkPacket) {
        when (packet.type) {
            "JOIN_ACK" -> {
                val assigned = packet.assignedSeatIndex ?: 1
                val ruleSet = RuleSet.entries.firstOrNull { it.name == packet.ruleSetName }
                    ?: RuleSet.STANDARD_29
                _lobbyState.update {
                    it.copy(
                        localSeatIndex = assigned,
                        ruleSet = ruleSet,
                        targetMatchPoints = packet.targetMatchPoints ?: 6
                    )
                }
            }
            "LOBBY_UPDATE" -> {
                val ruleSet = RuleSet.entries.firstOrNull { it.name == packet.ruleSetName }
                    ?: _lobbyState.value.ruleSet
                val peers = packet.lobbyPeers?.map {
                    ConnectedPeer(it.peerId, it.name, it.seatIndex)
                } ?: emptyList()
                _lobbyState.update {
                    it.copy(
                        ruleSet = ruleSet,
                        targetMatchPoints = packet.targetMatchPoints ?: it.targetMatchPoints,
                        connectedPeers = peers,
                        hostName = packet.playerName ?: it.hostName
                    )
                }
            }
            "GAME_STATE_SYNC" -> {
                val snap = packet.snapshot ?: return
                val gameState = MultiplayerCodec.fromSnapshot(snap)
                onRemoteGameStateReceived?.invoke(gameState, snap.recipientSeatIndex)
            }
        }
    }

    private fun broadcastLobby() {
        val state = _lobbyState.value
        val packet = NetworkPacket(
            type = "LOBBY_UPDATE",
            playerName = state.hostName,
            ruleSetName = state.ruleSet.name,
            targetMatchPoints = state.targetMatchPoints,
            lobbyPeers = state.connectedPeers.map { LobbyPeerDto(it.peerId, it.name, it.seatIndex) }
        )
        activeTransport?.sendToAllPeers(packet)
    }

    fun stopSession() {
        wifiTransport.closeAll()
        bluetoothTransport.closeAll()
        activeTransport = null
        _lobbyState.update {
            it.copy(
                isHost = false,
                status = TransportStatus.Idle,
                discoveredEndpoints = emptyList(),
                connectedPeers = emptyList(),
                localSeatIndex = 0
            )
        }
    }

    companion object {
        private const val FALLBACK_BT_NAME = "Nearby Bluetooth Device"

        internal fun isPlaceholderBtName(name: String): Boolean {
            return name == FALLBACK_BT_NAME ||
                name.startsWith("Nearby Phone (") ||
                name.startsWith("Bluetooth Device (") ||
                name.startsWith("Paired Device")
        }

        internal fun mergeDiscoveredEndpoints(
            current: List<DiscoveredEndpoint>,
            incoming: DiscoveredEndpoint
        ): List<DiscoveredEndpoint> {
            val existing = current.firstOrNull { it.id == incoming.id }
            val merged = when {
                existing?.isActiveNearby == true && !incoming.isActiveNearby -> existing
                existing != null &&
                    existing.isActiveNearby == incoming.isActiveNearby &&
                    isPlaceholderBtName(incoming.name) &&
                    !isPlaceholderBtName(existing.name) -> incoming.copy(name = existing.name)
                else -> incoming
            }
            return (current.filterNot { it.id == incoming.id } + merged)
                .sortedWith(
                    compareByDescending<DiscoveredEndpoint> { it.isBleGatt }
                        .thenByDescending { it.isActiveNearby }
                )
        }
    }
}
