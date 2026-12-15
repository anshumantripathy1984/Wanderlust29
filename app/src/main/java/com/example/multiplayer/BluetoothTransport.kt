package com.example.multiplayer

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class BluetoothTransport(private val context: Context) : LocalTransport {

    companion object {
        private const val TAG = "BluetoothTransport"
        private const val SERVICE_NAME = "Wanderlust29Table"
        private val APP_UUID: UUID = UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a66")
    }

    private val bluetoothManager =
        context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: BluetoothServerSocket? = null
    private var clientSocket: BluetoothSocket? = null
    private var clientWriter: BufferedWriter? = null
    private val peerSockets = ConcurrentHashMap<String, BluetoothSocket>()
    private val peerWriters = ConcurrentHashMap<String, BufferedWriter>()
    private var acceptJob: Job? = null
    private var discoveryReceiver: BroadcastReceiver? = null

    fun hasRequiredPermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun isDiscoverable(): Boolean {
        if (!hasRequiredPermissions()) return false
        return runCatching {
            adapter?.scanMode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE
        }.getOrDefault(false)
    }

    fun createDiscoverableIntent(durationSeconds: Int = 300): Intent {
        return Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, durationSeconds)
        }
    }

    @SuppressLint("MissingPermission")
    override fun startHosting(
        hostPlayerName: String,
        maxRemotePeers: Int,
        onPeerConnected: (peerId: String) -> Unit,
        onPacketReceived: (peerId: String, packet: NetworkPacket) -> Unit,
        onPeerDisconnected: (peerId: String) -> Unit,
        onStatusChanged: (TransportStatus) -> Unit
    ) {
        if (adapter == null || !adapter.isEnabled) {
            onStatusChanged(TransportStatus.Error("Bluetooth is turned off or unavailable on this device."))
            return
        }
        if (!hasRequiredPermissions()) {
            onStatusChanged(TransportStatus.Error("Bluetooth permissions are required to host."))
            return
        }
        closeAll()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        acceptJob = scope.launch {
            try {
                val server = adapter.listenUsingRfcommWithServiceRecord(SERVICE_NAME, APP_UUID)
                serverSocket = server
                val deviceName = runCatching { adapter.name }.getOrNull() ?: hostPlayerName
                onStatusChanged(TransportStatus.Hosting("Bluetooth: $deviceName"))

                while (isActive) {
                    val socket = server.accept() ?: break
                    if (peerSockets.size >= maxRemotePeers) {
                        runCatching { socket.close() }
                        continue
                    }
                    val peerId = UUID.randomUUID().toString().take(8)
                    val writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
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
            } catch (e: SecurityException) {
                onStatusChanged(TransportStatus.Error("Bluetooth permission denied."))
            } catch (e: Exception) {
                if (scope.isActive) {
                    Log.w(TAG, "Bluetooth host ended: ${e.message}")
                    onStatusChanged(TransportStatus.Error(e.localizedMessage ?: "Bluetooth host stopped"))
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun startDiscovery(
        onEndpointFound: (DiscoveredEndpoint) -> Unit,
        onEndpointLost: (String) -> Unit,
        onStatusChanged: (TransportStatus) -> Unit
    ) {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            onStatusChanged(TransportStatus.Error("Bluetooth is turned off or unavailable."))
            return
        }
        if (!hasRequiredPermissions()) {
            onStatusChanged(TransportStatus.Error("Bluetooth permissions are required to scan."))
            return
        }
        stopDiscovery()
        onStatusChanged(TransportStatus.Discovering)

        val bondedAddresses = ConcurrentHashMap.newKeySet<String>()
        val activeScannedAddresses = ConcurrentHashMap.newKeySet<String>()

        // Emit already-paired devices below live scanned results
        runCatching {
            btAdapter.bondedDevices?.forEach { device ->
                bondedAddresses.add(device.address)
                val devName = device.name?.takeIf { it.isNotBlank() } ?: "Paired Device"
                onEndpointFound(
                    DiscoveredEndpoint(
                        id = device.address,
                        name = devName,
                        detail = "Previously paired · ${device.address}",
                        transportType = TransportType.BLUETOOTH,
                        bluetoothAddress = device.address,
                        isActiveNearby = false
                    )
                )
            }
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND,
                    BluetoothDevice.ACTION_NAME_CHANGED -> {
                        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        if (device != null && hasRequiredPermissions()) {
                            activeScannedAddresses.add(device.address)
                            val extraName = intent.getStringExtra(BluetoothDevice.EXTRA_NAME)?.takeIf { it.isNotBlank() }
                            val devName = extraName
                                ?: runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                                ?: "Nearby Bluetooth Device"
                            val isPaired = device.address in bondedAddresses ||
                                runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
                            val detailText = if (isPaired) {
                                "Active Nearby (Paired) · ${device.address}"
                            } else {
                                "Active Nearby · ${device.address}"
                            }
                            onEndpointFound(
                                DiscoveredEndpoint(
                                    id = device.address,
                                    name = devName,
                                    detail = detailText,
                                    transportType = TransportType.BLUETOOTH,
                                    bluetoothAddress = device.address,
                                    isActiveNearby = true
                                )
                            )
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        onStatusChanged(TransportStatus.DiscoveryComplete(activeScannedAddresses.size))
                    }
                }
            }
        }
        discoveryReceiver = receiver
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_NAME_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        // System Bluetooth broadcasts originate from com.android.bluetooth, so RECEIVER_EXPORTED is required on Android 13+
        ContextCompat.registerReceiver(
            context.applicationContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        runCatching {
            if (btAdapter.isDiscovering) {
                btAdapter.cancelDiscovery()
            }
        }
        val started = runCatching { btAdapter.startDiscovery() }.getOrDefault(false)
        if (!started) {
            Log.w(TAG, "BluetoothAdapter.startDiscovery() returned false")
            onStatusChanged(
                TransportStatus.Error(
                    "Could not start live Bluetooth scan. Ensure Bluetooth (and Location on Android 11 or older) is turned ON, then tap Scan again."
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    override fun stopDiscovery() {
        discoveryReceiver?.let { receiver ->
            runCatching { context.applicationContext.unregisterReceiver(receiver) }
        }
        discoveryReceiver = null
        if (hasRequiredPermissions()) {
            runCatching { adapter?.cancelDiscovery() }
        }
    }

    @SuppressLint("MissingPermission")
    override fun connectToEndpoint(
        endpoint: DiscoveredEndpoint,
        localPlayerName: String,
        localPeerId: String,
        onPacketReceived: (NetworkPacket) -> Unit,
        onDisconnected: (String) -> Unit,
        onStatusChanged: (TransportStatus) -> Unit
    ) {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            onStatusChanged(TransportStatus.Error("Bluetooth is turned off."))
            return
        }
        if (!hasRequiredPermissions()) {
            onStatusChanged(TransportStatus.Error("Bluetooth permission required."))
            return
        }
        closeAll()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        onStatusChanged(TransportStatus.Connecting(endpoint.name))

        scope.launch {
            try {
                runCatching { btAdapter.cancelDiscovery() }
                val device = btAdapter.getRemoteDevice(endpoint.bluetoothAddress)
                val socket = device.createRfcommSocketToServiceRecord(APP_UUID)
                socket.connect()
                clientSocket = socket
                val writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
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
            } catch (e: SecurityException) {
                onStatusChanged(TransportStatus.Error("Bluetooth permission denied."))
                onDisconnected("Permission denied")
            } catch (e: Exception) {
                onStatusChanged(TransportStatus.Error(e.localizedMessage ?: "Bluetooth connection failed"))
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

    private fun readLoop(
        socket: BluetoothSocket,
        onLine: (String) -> Unit,
        onDisconnect: () -> Unit
    ) {
        try {
            val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
            while (socket.isConnected) {
                val line = reader.readLine() ?: break
                if (line.isNotBlank()) onLine(line)
            }
        } catch (_: Exception) {
        } finally {
            runCatching { socket.close() }
            onDisconnect()
        }
    }
}
