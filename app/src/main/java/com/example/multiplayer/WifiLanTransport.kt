package com.example.multiplayer

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class WifiLanTransport(private val context: Context) : LocalTransport {

    companion object {
        private const val TAG = "WifiLanTransport"
        private const val SERVICE_TYPE = "_royal29._tcp."
    }

    private val nsdManager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private val peerWriters = ConcurrentHashMap<String, BufferedWriter>()
    private val peerSockets = ConcurrentHashMap<String, Socket>()

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var acceptJob: Job? = null

    override fun startHosting(
        hostPlayerName: String,
        maxRemotePeers: Int,
        onPeerConnected: (peerId: String) -> Unit,
        onPacketReceived: (peerId: String, packet: NetworkPacket) -> Unit,
        onPeerDisconnected: (peerId: String) -> Unit,
        onStatusChanged: (TransportStatus) -> Unit
    ) {
        closeAll()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        acceptJob = scope.launch {
            try {
                val server = ServerSocket(0)
                serverSocket = server
                val port = server.localPort
                val localIp = findLocalIpv4Address() ?: "0.0.0.0"
                registerNsdService("Wanderlust29-$hostPlayerName", port)
                onStatusChanged(TransportStatus.Hosting("$localIp:$port"))

                while (isActive && !server.isClosed) {
                    val socket = server.accept()
                    if (peerSockets.size >= maxRemotePeers) {
                        socket.close()
                        continue
                    }
                    val peerId = UUID.randomUUID().toString().take(8)
                    val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                    peerSockets[peerId] = socket
                    peerWriters[peerId] = writer
                    onPeerConnected(peerId)

                    launch {
                        readLoop(
                            socket = socket,
                            onLine = { line ->
                                MultiplayerCodec.decode(line)?.let { packet ->
                                    onPacketReceived(peerId, packet)
                                }
                            },
                            onDisconnect = {
                                peerSockets.remove(peerId)
                                peerWriters.remove(peerId)
                                onPeerDisconnected(peerId)
                            }
                        )
                    }
                }
            } catch (e: Exception) {
                if (scope.isActive) {
                    Log.w(TAG, "Host socket closed or error: ${e.message}")
                    onStatusChanged(TransportStatus.Error(e.localizedMessage ?: "Wi-Fi host stopped"))
                }
            }
        }
    }

    override fun startDiscovery(
        onEndpointFound: (DiscoveredEndpoint) -> Unit,
        onEndpointLost: (String) -> Unit,
        onStatusChanged: (TransportStatus) -> Unit
    ) {
        stopDiscovery()
        onStatusChanged(TransportStatus.Discovering)
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}

            override fun onServiceFound(service: NsdServiceInfo) {
                if (!service.serviceType.contains("royal29")) return
                try {
                    @Suppress("DEPRECATION")
                    nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                            Log.w(TAG, "NSD resolve failed: $errorCode")
                        }

                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val host = serviceInfo.host?.hostAddress ?: return
                            val port = serviceInfo.port
                            onEndpointFound(
                                DiscoveredEndpoint(
                                    id = serviceInfo.serviceName,
                                    name = serviceInfo.serviceName.removePrefix("Wanderlust29-"),
                                    detail = "$host:$port",
                                    transportType = TransportType.WIFI_LAN,
                                    hostAddress = host,
                                    port = port,
                                    isActiveNearby = true
                                )
                            )
                        }
                    })
                } catch (e: Exception) {
                    Log.w(TAG, "Resolve error: ${e.message}")
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                onEndpointLost(service.serviceName)
            }

            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                onStatusChanged(TransportStatus.Error("Wi-Fi discovery failed (code $errorCode). Use direct IP below."))
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        discoveryListener = listener
        try {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            onStatusChanged(TransportStatus.Error(e.localizedMessage ?: "Unable to start Wi-Fi discovery"))
        }
    }

    override fun stopDiscovery() {
        discoveryListener?.let { listener ->
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
    }

    override fun connectToEndpoint(
        endpoint: DiscoveredEndpoint,
        localPlayerName: String,
        localPeerId: String,
        onPacketReceived: (NetworkPacket) -> Unit,
        onDisconnected: (String) -> Unit,
        onStatusChanged: (TransportStatus) -> Unit
    ) {
        closeAll()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        onStatusChanged(TransportStatus.Connecting("${endpoint.hostAddress}:${endpoint.port}"))

        scope.launch {
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(endpoint.hostAddress, endpoint.port), 6000)
                clientSocket = socket
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                clientWriter = writer
                onStatusChanged(TransportStatus.Connected(endpoint.name))

                sendToHost(
                    NetworkPacket(
                        type = "JOIN_REQUEST",
                        peerId = localPeerId,
                        playerName = localPlayerName
                    )
                )

                readLoop(
                    socket = socket,
                    onLine = { line ->
                        MultiplayerCodec.decode(line)?.let(onPacketReceived)
                    },
                    onDisconnect = {
                        onDisconnected("Host disconnected")
                    }
                )
            } catch (e: Exception) {
                onStatusChanged(TransportStatus.Error(e.localizedMessage ?: "Could not connect to ${endpoint.hostAddress}"))
                onDisconnected(e.localizedMessage ?: "Connection failed")
            }
        }
    }

    override fun sendToPeer(peerId: String, packet: NetworkPacket) {
        val writer = peerWriters[peerId] ?: return
        val json = MultiplayerCodec.encode(packet)
        scope.launch {
            runCatching {
                synchronized(writer) {
                    writer.write(json)
                    writer.newLine()
                    writer.flush()
                }
            }
        }
    }

    override fun sendToAllPeers(packet: NetworkPacket) {
        val json = MultiplayerCodec.encode(packet)
        peerWriters.values.forEach { writer ->
            scope.launch {
                runCatching {
                    synchronized(writer) {
                        writer.write(json)
                        writer.newLine()
                        writer.flush()
                    }
                }
            }
        }
    }

    override fun sendToHost(packet: NetworkPacket) {
        val writer = clientWriter ?: return
        val json = MultiplayerCodec.encode(packet)
        scope.launch {
            runCatching {
                synchronized(writer) {
                    writer.write(json)
                    writer.newLine()
                    writer.flush()
                }
            }
        }
    }

    override fun closeAll() {
        stopDiscovery()
        registrationListener?.let { listener ->
            runCatching { nsdManager.unregisterService(listener) }
        }
        registrationListener = null
        acceptJob?.cancel()
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientWriter = null
        peerSockets.values.forEach { runCatching { it.close() } }
        peerSockets.clear()
        peerWriters.clear()
        scope.cancel()
    }

    private fun registerNsdService(serviceName: String, port: Int) {
        val info = NsdServiceInfo().apply {
            this.serviceName = serviceName
            this.serviceType = SERVICE_TYPE
            this.port = port
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) {}
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.w(TAG, "NSD registration failed: $errorCode")
            }
            override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        runCatching { nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    private fun readLoop(
        socket: Socket,
        onLine: (String) -> Unit,
        onDisconnect: () -> Unit
    ) {
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            while (!socket.isClosed) {
                val line = reader.readLine() ?: break
                if (line.isNotBlank()) onLine(line)
            }
        } catch (_: Exception) {
        } finally {
            runCatching { socket.close() }
            onDisconnect()
        }
    }

    private fun findLocalIpv4Address(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        }.getOrNull()
    }
}
