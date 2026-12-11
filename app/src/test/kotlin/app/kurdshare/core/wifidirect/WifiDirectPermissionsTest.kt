package app.kurdshare.core.wifidirect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiDirectPermissionsTest {
    @Test
    fun olderAndroidNeedsFineLocation() {
        for (sdk in listOf(24, 28, 31, 32)) {
            assertEquals(listOf("android.permission.ACCESS_FINE_LOCATION"), WifiDirectPermissions.required(sdk))
            assertTrue(WifiDirectPermissions.needsLocationService(sdk))
        }
    }

    @Test
    fun android13AndNewerNeedsNearbyDevices() {
        for (sdk in listOf(33, 34, 35)) {
            assertEquals(listOf("android.permission.NEARBY_WIFI_DEVICES"), WifiDirectPermissions.required(sdk))
            assertFalse(WifiDirectPermissions.needsLocationService(sdk))
        }
    }

    @Test
    fun statusFollowsTheDenialHistory() {
        assertEquals(PermissionStatus.GRANTED, WifiDirectPermissions.status(true, false, false))
        assertEquals(PermissionStatus.GRANTED, WifiDirectPermissions.status(true, true, false))
        // never asked yet: Android would show its dialog
        assertEquals(PermissionStatus.CAN_ASK, WifiDirectPermissions.status(false, false, false))
        // denied once, Android still wants to explain: can ask again
        assertEquals(PermissionStatus.CAN_ASK, WifiDirectPermissions.status(false, true, true))
        // denied and Android no longer shows the dialog: only the app settings remain
        assertEquals(PermissionStatus.DENIED_PERMANENTLY, WifiDirectPermissions.status(false, true, false))
    }
}
