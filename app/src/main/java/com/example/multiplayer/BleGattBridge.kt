package com.example.multiplayer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@SuppressLint("MissingPermission")
internal class BleGattBridge(
    private val context: Context,
    private val bluetoothManager: BluetoothManager?,
    private val adapter: BluetoothAdapter?,
    private val hasPermissions: () -> Boolean
) {
    companion object {
        private const val TAG = "BleGattBridge"
        val SERVICE_UUID: UUID = UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a66")
        // 16-bit Service Data UUID (only 4 bytes overhead) so UTF-8 host player name fits cleanly in 31-byte scanResponse
        val NAME_SERVICE_UUID: UUID = UUID.fromString("0000FE29-0000-1000-8000-00805F9B34FB")
        val CHAR_NOTIFY_UUID: UUID = UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a67")
        val CHAR_WRITE_UUID: UUID = UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a68")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private var advertiser: BluetoothLeAdvertiser? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private var gattServer: BluetoothGattServer? = null
    private var notifyCharacteristic: BluetoothGattCharacteristic? = null

    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private val discoveredBleAddresses = ConcurrentHashMap.newKeySet<String>()

    private val addressToPeerId = ConcurrentHashMap<String, String>()
    private val peerDevices = ConcurrentHashMap<String, BluetoothDevice>()
    private val peerMtu = ConcurrentHashMap<String, Int>()
    private val peerRecvBuffers = ConcurrentHashMap<String, StringBuilder>()
    private val peerWriteMutexes = ConcurrentHashMap<String, Mutex>()
    private val notificationAcks = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    private var clientGatt: BluetoothGatt? = null
    private var clientWriteChar: BluetoothGattCharacteristic? = null
    private var clientMtu: Int = 23
    private val clientWriteMutex = Mutex()
    private var clientWriteAck: CompletableDeferred<Unit>? = null
    private val clientRecvBuffer = StringBuilder()

    val discoveredCount: Int
        get() = discoveredBleAddresses.size

    fun startHosting(
        hostPlayerName: String,
        maxRemotePeers: Int,
        scope: CoroutineScope,
        onPeerConnected: (String) -> Unit,
        onPacketReceived: (String, NetworkPacket) -> Unit,
        onPeerDisconnected: (String) -> Unit
    ) {
        val btAdapter = adapter ?: return
        val manager = bluetoothManager ?: return
        if (!btAdapter.isEnabled || !hasPermissions()) return

        stopHosting()

        val serverCallback = object : BluetoothGattServerCallback() {
            override fun onConnectionStateChange(device: BluetoothDevice?, status: Int, newState: Int) {
                val dev = device ?: return
                if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    val peerId = addressToPeerId.remove(dev.address) ?: return
                    peerDevices.remove(peerId)
                    peerMtu.remove(dev.address)
                    peerRecvBuffers.remove(dev.address)
                    peerWriteMutexes.remove(peerId)
                    notificationAcks.remove(dev.address)?.complete(Unit)
                    onPeerDisconnected(peerId)
                }
            }

            override fun onMtuChanged(device: BluetoothDevice?, mtu: Int) {
                val dev = device ?: return
                peerMtu[dev.address] = mtu.coerceAtLeast(23)
            }

            override fun onDescriptorWriteRequest(
                device: BluetoothDevice?,
                requestId: Int,
                descriptor: BluetoothGattDescriptor?,
                preparedWrite: Boolean,
                responseNeeded: Boolean,
                offset: Int,
                value: ByteArray?
            ) {
                val dev = device ?: return
                if (descriptor?.uuid == CCCD_UUID) {
                    val isEnabling = value?.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == true
                    if (isEnabling && addressToPeerId[dev.address] == null) {
                        if (peerDevices.size >= maxRemotePeers) {
                            if (responseNeeded) {
                                gattServer?.sendResponse(dev, requestId, BluetoothGatt.GATT_FAILURE, 0, null)
                            }
                            return
                        }
                        val peerId = UUID.randomUUID().toString().take(8)
                        addressToPeerId[dev.address] = peerId
                        peerDevices[peerId] = dev
                        peerWriteMutexes[peerId] = Mutex()
                        onPeerConnected(peerId)
                    }
                    if (responseNeeded) {
                        gattServer?.sendResponse(dev, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
                    }
                } else if (responseNeeded) {
                    gattServer?.sendResponse(dev, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, 0, null)
                }
            }

            override fun onCharacteristicWriteRequest(
                device: BluetoothDevice?,
                requestId: Int,
                characteristic: BluetoothGattCharacteristic?,
                preparedWrite: Boolean,
                responseNeeded: Boolean,
                offset: Int,
                value: ByteArray?
            ) {
                val dev = device ?: return
                if (characteristic?.uuid == CHAR_WRITE_UUID && value != null) {
                    if (responseNeeded) {
                        gattServer?.sendResponse(dev, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
                    }
                    val peerId = addressToPeerId[dev.address] ?: run {
                        if (peerDevices.size >= maxRemotePeers) return
                        val created = UUID.randomUUID().toString().take(8)
                        addressToPeerId[dev.address] = created
                        peerDevices[created] = dev
                        peerWriteMutexes[created] = Mutex()
                        onPeerConnected(created)
                        created
                    }
                    val buf = peerRecvBuffers.getOrPut(dev.address) { StringBuilder() }
                    drainLines(buf, value) { line ->
                        MultiplayerCodec.decode(line)?.let { packet ->
                            onPacketReceived(peerId, packet)
                        }
                    }
                } else if (responseNeeded) {
                    gattServer?.sendResponse(dev, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, 0, null)
                }
            }

            override fun onNotificationSent(device: BluetoothDevice?, status: Int) {
                val addr = device?.address ?: return
                notificationAcks.remove(addr)?.complete(Unit)
            }
        }

        val server = runCatching {
            manager.openGattServer(context.applicationContext, serverCallback)
        }.getOrNull() ?: return
        gattServer = server

        val notifyChar = BluetoothGattCharacteristic(
            CHAR_NOTIFY_UUID,
            BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ
        )
        val cccd = BluetoothGattDescriptor(
            CCCD_UUID,
            BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE
        )
        notifyChar.addDescriptor(cccd)
        notifyCharacteristic = notifyChar

        val writeChar = BluetoothGattCharacteristic(
            CHAR_WRITE_UUID,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_WRITE
        )

        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY).apply {
            addCharacteristic(notifyChar)
            addCharacteristic(writeChar)
        }
        server.addService(service)

        val bleAdvertiser = btAdapter.bluetoothLeAdvertiser ?: return
        advertiser = bleAdvertiser

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .build()

        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()

        val nameBytes = hostPlayerName.trim().ifBlank { "Wanderlust29" }
            .encodeToByteArray()
            .let { if (it.size > 20) it.copyOf(20) else it }
        val scanResponse = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceData(ParcelUuid(NAME_SERVICE_UUID), nameBytes)
            .build()

        val primaryOnlyCallback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
                Log.d(TAG, "BLE primary-only hosting advertisement started")
            }

            override fun onStartFailure(errorCode: Int) {
                Log.w(TAG, "BLE primary-only hosting advertisement failed: $errorCode")
            }
        }

        val advCallback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
                Log.d(TAG, "BLE hosting advertisement started for $hostPlayerName")
            }

            override fun onStartFailure(errorCode: Int) {
                Log.w(TAG, "BLE hosting advertisement failed ($errorCode), retrying without scanResponse")
                if (errorCode == ADVERTISE_FAILED_DATA_TOO_LARGE && hasPermissions()) {
                    advertiseCallback = primaryOnlyCallback
                    runCatching {
                        bleAdvertiser.startAdvertising(settings, data, primaryOnlyCallback)
                    }
                }
            }
        }
        advertiseCallback = advCallback
        runCatching {
            bleAdvertiser.startAdvertising(settings, data, scanResponse, advCallback)
        }
    }

    fun startScanning(
        onBleEndpointFound: (DiscoveredEndpoint) -> Unit,
        onBleScanFailed: ((Int) -> Unit)? = null
    ) {
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled || !hasPermissions()) return

        stopScanning()
        discoveredBleAddresses.clear()

        val bleScanner = btAdapter.bluetoothLeScanner ?: return
        scanner = bleScanner

        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()
        val settingsBuilder = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
            .setNumOfMatches(ScanSettings.MATCH_NUM_MAX_ADVERTISEMENT)
            .setReportDelay(0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settingsBuilder.setLegacy(false)
        }
        val settings = settingsBuilder.build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (!hasPermissions()) return
                val device = result.device ?: return
                discoveredBleAddresses.add(device.address)
                val hostLabel = resolveHostLabel(result, device)
                onBleEndpointFound(
                    DiscoveredEndpoint(
                        id = "ble:${device.address}",
                        name = "$hostLabel (Game Table)",
                        detail = "Active Nearby · BLE Game Host · ${device.address}",
                        transportType = TransportType.BLUETOOTH,
                        bluetoothAddress = device.address,
                        isActiveNearby = true,
                        isBleGatt = true
                    )
                )
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, it) }
            }

            override fun onScanFailed(errorCode: Int) {
                Log.w(TAG, "BLE scan failed with code $errorCode")
                if (errorCode != SCAN_FAILED_ALREADY_STARTED) {
                    onBleScanFailed?.invoke(errorCode)
                }
            }
        }
        scanCallback = callback
        runCatching {
            bleScanner.startScan(listOf(filter), settings, callback)
        }
    }

    private fun resolveHostLabel(result: ScanResult, device: BluetoothDevice): String {
        val fromCompactUuid = result.scanRecord
            ?.getServiceData(ParcelUuid(NAME_SERVICE_UUID))
            ?.toString(Charsets.UTF_8)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        if (fromCompactUuid != null) return fromCompactUuid

        val fromFullUuid = result.scanRecord
            ?.getServiceData(ParcelUuid(SERVICE_UUID))
            ?.toString(Charsets.UTF_8)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        if (fromFullUuid != null) return fromFullUuid

        val fromScanRecordName = result.scanRecord?.deviceName?.trim()?.takeIf { it.isNotBlank() }
        if (fromScanRecordName != null) return fromScanRecordName

        val fromDeviceName = runCatching { device.name }.getOrNull()?.trim()?.takeIf { it.isNotBlank() }
        if (fromDeviceName != null) return fromDeviceName

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val fromAlias = runCatching { device.alias }.getOrNull()?.trim()?.takeIf { it.isNotBlank() }
            if (fromAlias != null) return fromAlias
        }

        return "Wanderlust29 Table (${device.address.takeLast(5)})"
    }

    fun stopScanning() {
        val cb = scanCallback
        scanCallback = null
        if (cb != null && hasPermissions()) {
            runCatching { scanner?.stopScan(cb) }
        }
        scanner = null
    }

    fun connectToHost(
        endpoint: DiscoveredEndpoint,
        localPlayerName: String,
        localPeerId: String,
        scope: CoroutineScope,
        onPacketReceived: (NetworkPacket) -> Unit,
        onDisconnected: (String) -> Unit,
        onStatusChanged: (TransportStatus) -> Unit
    ) {
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled || !hasPermissions()) {
            onStatusChanged(TransportStatus.Error("Bluetooth is disabled or missing permissions."))
            return
        }
        stopClient()
        synchronized(clientRecvBuffer) { clientRecvBuffer.clear() }
        clientMtu = 23

        val device = runCatching { btAdapter.getRemoteDevice(endpoint.bluetoothAddress) }.getOrNull()
        if (device == null) {
            onStatusChanged(TransportStatus.Error("Invalid Bluetooth device address."))
            onDisconnected("Invalid device")
            return
        }

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    val requested = runCatching { gatt.requestMtu(512) }.getOrDefault(false)
                    if (!requested) {
                        gatt.discoverServices()
                    }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    clientWriteAck?.complete(Unit)
                    clientWriteChar = null
                    runCatching { gatt.close() }
                    if (clientGatt === gatt) clientGatt = null
                    val reason = if (status != BluetoothGatt.GATT_SUCCESS) {
                        "Bluetooth connection dropped ($status)"
                    } else {
                        "Host disconnected"
                    }
                    onStatusChanged(TransportStatus.Error(reason))
                    onDisconnected(reason)
                }
            }

            override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
                clientMtu = if (status == BluetoothGatt.GATT_SUCCESS) mtu.coerceAtLeast(23) else 23
                gatt.discoverServices()
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    onStatusChanged(TransportStatus.Error("Could not find game service on host."))
                    onDisconnected("Service discovery failed")
                    return
                }
                val service = gatt.getService(SERVICE_UUID)
                val writeChar = service?.getCharacteristic(CHAR_WRITE_UUID)
                val notifyChar = service?.getCharacteristic(CHAR_NOTIFY_UUID)
                if (service == null || writeChar == null || notifyChar == null) {
                    onStatusChanged(TransportStatus.Error("Selected device is not hosting Wanderlust29."))
                    onDisconnected("Incompatible host")
                    return
                }
                clientWriteChar = writeChar
                gatt.setCharacteristicNotification(notifyChar, true)
                val cccd = notifyChar.getDescriptor(CCCD_UUID)
                if (cccd != null) {
                    val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothGatt.GATT_SUCCESS
                    } else {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        gatt.writeDescriptor(cccd)
                    }
                    if (!started) {
                        onConnectedReady(endpoint, localPlayerName, localPeerId, scope, onStatusChanged)
                    }
                } else {
                    onConnectedReady(endpoint, localPlayerName, localPeerId, scope, onStatusChanged)
                }
            }

            override fun onDescriptorWrite(
                gatt: BluetoothGatt,
                descriptor: BluetoothGattDescriptor,
                status: Int
            ) {
                onConnectedReady(endpoint, localPlayerName, localPeerId, scope, onStatusChanged)
            }

            override fun onCharacteristicWrite(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int
            ) {
                clientWriteAck?.complete(Unit)
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                if (characteristic.uuid == CHAR_NOTIFY_UUID) {
                    synchronized(clientRecvBuffer) {
                        drainLines(clientRecvBuffer, value) { line ->
                            MultiplayerCodec.decode(line)?.let(onPacketReceived)
                        }
                    }
                }
            }

            @Deprecated("Deprecated in API 33")
            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic
            ) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                    characteristic.uuid == CHAR_NOTIFY_UUID
                ) {
                    @Suppress("DEPRECATION")
                    val bytes = characteristic.value ?: return
                    synchronized(clientRecvBuffer) {
                        drainLines(clientRecvBuffer, bytes) { line ->
                            MultiplayerCodec.decode(line)?.let(onPacketReceived)
                        }
                    }
                }
            }
        }

        clientGatt = device.connectGatt(
            context.applicationContext,
            false,
            gattCallback,
            BluetoothDevice.TRANSPORT_LE
        )
    }

    private fun onConnectedReady(
        endpoint: DiscoveredEndpoint,
        localPlayerName: String,
        localPeerId: String,
        scope: CoroutineScope,
        onStatusChanged: (TransportStatus) -> Unit
    ) {
        onStatusChanged(TransportStatus.Connected(endpoint.name))
        val joinPacket = MultiplayerCodec.encode(
            NetworkPacket(
                type = "JOIN_REQUEST",
                peerId = localPeerId,
                playerName = localPlayerName
            )
        )
        sendToHost(joinPacket, scope)
    }

    fun sendToPeer(peerId: String, jsonLine: String, scope: CoroutineScope): Boolean {
        val device = peerDevices[peerId] ?: return false
        val mutex = peerWriteMutexes[peerId] ?: return false
        val notifyChar = notifyCharacteristic ?: return false
        val server = gattServer ?: return false

        val payload = (jsonLine + "\n").encodeToByteArray()
        val chunkLimit = ((peerMtu[device.address] ?: 23) - 3).coerceIn(20, 480)

        scope.launch {
            mutex.withLock {
                var offset = 0
                while (offset < payload.size) {
                    val end = minOf(offset + chunkLimit, payload.size)
                    val chunk = payload.copyOfRange(offset, end)
                    val ack = CompletableDeferred<Unit>()
                    notificationAcks[device.address] = ack
                    val dispatched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        server.notifyCharacteristicChanged(device, notifyChar, false, chunk) == BluetoothGatt.GATT_SUCCESS
                    } else {
                        @Suppress("DEPRECATION")
                        notifyChar.value = chunk
                        @Suppress("DEPRECATION")
                        server.notifyCharacteristicChanged(device, notifyChar, false)
                    }
                    if (dispatched) {
                        withTimeoutOrNull(1500L) { ack.await() }
                    } else {
                        notificationAcks.remove(device.address)
                        break
                    }
                    offset = end
                }
            }
        }
        return true
    }

    fun sendToAllPeers(jsonLine: String, scope: CoroutineScope) {
        peerDevices.keys.toList().forEach { peerId ->
            sendToPeer(peerId, jsonLine, scope)
        }
    }

    fun sendToHost(jsonLine: String, scope: CoroutineScope): Boolean {
        val gatt = clientGatt ?: return false
        val writeChar = clientWriteChar ?: return false

        val payload = (jsonLine + "\n").encodeToByteArray()
        val chunkLimit = (clientMtu - 3).coerceIn(20, 480)

        scope.launch {
            clientWriteMutex.withLock {
                var offset = 0
                while (offset < payload.size) {
                    val end = minOf(offset + chunkLimit, payload.size)
                    val chunk = payload.copyOfRange(offset, end)
                    val ack = CompletableDeferred<Unit>()
                    clientWriteAck = ack
                    val dispatched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeCharacteristic(
                            writeChar,
                            chunk,
                            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        ) == BluetoothGatt.GATT_SUCCESS
                    } else {
                        @Suppress("DEPRECATION")
                        writeChar.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        @Suppress("DEPRECATION")
                        writeChar.value = chunk
                        @Suppress("DEPRECATION")
                        gatt.writeCharacteristic(writeChar)
                    }
                    if (dispatched) {
                        withTimeoutOrNull(1500L) { ack.await() }
                    } else {
                        break
                    }
                    offset = end
                }
            }
        }
        return true
    }

    fun stopHosting() {
        val advCb = advertiseCallback
        advertiseCallback = null
        if (advCb != null && hasPermissions()) {
            runCatching { advertiser?.stopAdvertising(advCb) }
        }
        advertiser = null
        runCatching { gattServer?.close() }
        gattServer = null
        notifyCharacteristic = null
        addressToPeerId.clear()
        peerDevices.clear()
        peerMtu.clear()
        peerRecvBuffers.clear()
        peerWriteMutexes.clear()
        notificationAcks.clear()
    }

    fun stopClient() {
        clientWriteAck?.complete(Unit)
        clientWriteAck = null
        clientWriteChar = null
        runCatching {
            clientGatt?.disconnect()
            clientGatt?.close()
        }
        clientGatt = null
    }

    fun closeAll() {
        stopScanning()
        stopHosting()
        stopClient()
    }

    private fun drainLines(buffer: StringBuilder, incoming: ByteArray, onLine: (String) -> Unit) {
        buffer.append(incoming.toString(Charsets.UTF_8))
        while (true) {
            val nl = buffer.indexOf('\n')
            if (nl < 0) break
            val line = buffer.substring(0, nl).trim()
            buffer.delete(0, nl + 1)
            if (line.isNotBlank()) onLine(line)
        }
    }
}
