package com.example.multiplayer

enum class TransportType(val label: String) {
    WIFI_LAN("Local Wi-Fi"),
    BLUETOOTH("Bluetooth")
}

data class DiscoveredEndpoint(
    val id: String,
    val name: String,
    val detail: String,
    val transportType: TransportType,
    val hostAddress: String = "",
    val port: Int = 0,
    val bluetoothAddress: String = "",
    val isActiveNearby: Boolean = false,
    val isBleGatt: Boolean = false
)

data class ConnectedPeer(
    val peerId: String,
    val name: String,
    val seatIndex: Int
)

sealed interface TransportStatus {
    data object Idle : TransportStatus
    data class Hosting(val addressLabel: String) : TransportStatus
    data object Discovering : TransportStatus
    data class DiscoveryComplete(val activeFoundCount: Int) : TransportStatus
    data class Connecting(val targetLabel: String) : TransportStatus
    data class Connected(val hostLabel: String) : TransportStatus
    data class Error(val message: String) : TransportStatus
}

interface LocalTransport {
    fun startHosting(
        hostPlayerName: String,
        maxRemotePeers: Int,
        onPeerConnected: (peerId: String) -> Unit,
        onPacketReceived: (peerId: String, packet: NetworkPacket) -> Unit,
        onPeerDisconnected: (peerId: String) -> Unit,
        onStatusChanged: (TransportStatus) -> Unit
    )

    fun startDiscovery(
        onEndpointFound: (DiscoveredEndpoint) -> Unit,
        onEndpointLost: (String) -> Unit,
        onStatusChanged: (TransportStatus) -> Unit
    )

    fun stopDiscovery()

    fun connectToEndpoint(
        endpoint: DiscoveredEndpoint,
        localPlayerName: String,
        localPeerId: String,
        onPacketReceived: (NetworkPacket) -> Unit,
        onDisconnected: (String) -> Unit,
        onStatusChanged: (TransportStatus) -> Unit
    )

    fun sendToPeer(peerId: String, packet: NetworkPacket)

    fun sendToAllPeers(packet: NetworkPacket)

    fun sendToHost(packet: NetworkPacket)

    fun closeAll()
}
