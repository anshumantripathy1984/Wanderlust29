package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.example.multiplayer.BluetoothTransport
import com.example.multiplayer.DiscoveredEndpoint
import com.example.multiplayer.MultiplayerSessionManager
import com.example.multiplayer.TransportType
import com.example.online.GoogleAuthManager
import com.example.online.findActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class BluetoothLegacyPermissionsTest {

    @Test
    fun `android 11 and below requests fine location and legacy bluetooth permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val perms = BluetoothTransport(context).requiredPermissions().toSet()

        assertTrue(Manifest.permission.ACCESS_FINE_LOCATION in perms)
        assertTrue(Manifest.permission.BLUETOOTH in perms)
        assertTrue(Manifest.permission.BLUETOOTH_ADMIN in perms)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MultiplayerAndAuthTest {

    @Test
    fun `android 12 plus requests nearby bluetooth permissions without location`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val perms = BluetoothTransport(context).requiredPermissions().toSet()

        assertTrue(Manifest.permission.BLUETOOTH_CONNECT in perms)
        assertTrue(Manifest.permission.BLUETOOTH_SCAN in perms)
        assertTrue(Manifest.permission.BLUETOOTH_ADVERTISE in perms)
        assertFalse(Manifest.permission.ACCESS_FINE_LOCATION in perms)
    }

    @Test
    fun `mergeDiscoveredEndpoints prioritizes active nearby above paired and avoids downgrade`() {
        val paired = DiscoveredEndpoint(
            id = "AA:BB:CC:DD:EE:01",
            name = "Old Paired Phone",
            detail = "Previously paired · AA:BB:CC:DD:EE:01",
            transportType = TransportType.BLUETOOTH,
            bluetoothAddress = "AA:BB:CC:DD:EE:01",
            isActiveNearby = false
        )
        val active = DiscoveredEndpoint(
            id = "AA:BB:CC:DD:EE:02",
            name = "Host Pixel",
            detail = "Active Nearby · AA:BB:CC:DD:EE:02",
            transportType = TransportType.BLUETOOTH,
            bluetoothAddress = "AA:BB:CC:DD:EE:02",
            isActiveNearby = true
        )

        var list = MultiplayerSessionManager.mergeDiscoveredEndpoints(emptyList(), paired)
        list = MultiplayerSessionManager.mergeDiscoveredEndpoints(list, active)

        assertEquals(2, list.size)
        assertEquals("AA:BB:CC:DD:EE:02", list.first().id)
        assertTrue(list.first().isActiveNearby)

        // Ensure stale paired event cannot downgrade an active device
        val stalePaired = active.copy(detail = "Previously paired", isActiveNearby = false)
        list = MultiplayerSessionManager.mergeDiscoveredEndpoints(list, stalePaired)
        assertTrue(list.first { it.id == active.id }.isActiveNearby)

        // Ensure fallback name update does not overwrite a resolved device name
        val fallbackActive = active.copy(name = "Nearby Bluetooth Device")
        list = MultiplayerSessionManager.mergeDiscoveredEndpoints(list, fallbackActive)
        assertEquals("Host Pixel", list.first { it.id == active.id }.name)

        // Ensure placeholder phone name gets replaced once ACTION_NAME_CHANGED delivers real name,
        // and BLE game host sorts above Classic devices
        val unnamedPhone = DiscoveredEndpoint(
            id = "AA:BB:CC:DD:EE:03",
            name = "Nearby Phone (EE:03)",
            detail = "Active Nearby · AA:BB:CC:DD:EE:03",
            transportType = TransportType.BLUETOOTH,
            bluetoothAddress = "AA:BB:CC:DD:EE:03",
            isActiveNearby = true
        )
        list = MultiplayerSessionManager.mergeDiscoveredEndpoints(list, unnamedPhone)
        val resolvedPhone = unnamedPhone.copy(name = "iQOO 7")
        list = MultiplayerSessionManager.mergeDiscoveredEndpoints(list, resolvedPhone)
        assertEquals("iQOO 7", list.first { it.id == unnamedPhone.id }.name)

        val bleHost = DiscoveredEndpoint(
            id = "ble:AA:BB:CC:DD:EE:04",
            name = "Arjun (Game Table)",
            detail = "Active Nearby · BLE Game Host · AA:BB:CC:DD:EE:04",
            transportType = TransportType.BLUETOOTH,
            bluetoothAddress = "AA:BB:CC:DD:EE:04",
            isActiveNearby = true,
            isBleGatt = true
        )
        list = MultiplayerSessionManager.mergeDiscoveredEndpoints(list, bleHost)
        assertEquals(bleHost.id, list.first().id)
    }

    @Test
    fun `findActivity unwraps nested ContextWrapper and returns null for application context`() {
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        assertNull(appContext.findActivity())

        val activity = Robolectric.buildActivity(Activity::class.java).get()
        val wrapped = ContextWrapper(ContextWrapper(activity))
        assertEquals(activity, wrapped.findActivity())
    }

    @Test
    fun `formatSignInFailure surfaces cancellation, no credential, and credential exception details`() {
        val cancelMsg = GoogleAuthManager.formatSignInFailure(
            GetCredentialCancellationException("activity is cancelled by the user.")
        )
        assertTrue(cancelMsg.contains("OAuth Consent Screen"))

        val customCancelMsg = GoogleAuthManager.formatSignInFailure(
            GetCredentialCancellationException("Developer console is not set up correctly")
        )
        assertTrue(customCancelMsg.contains("Developer console is not set up correctly"))

        val noCredMsg = GoogleAuthManager.formatSignInFailure(
            NoCredentialException("No credentials available")
        )
        assertTrue(noCredMsg.contains("No credentials available"))

        val otherCredMsg = GoogleAuthManager.formatSignInFailure(
            GetCredentialUnknownException("16: Caller not verified")
        )
        assertTrue(otherCredMsg.contains("16: Caller not verified"))
    }
}
