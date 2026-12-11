package app.kurdshare.core.wifidirect

import android.Manifest

/** How confident we are about asking for a permission again. */
enum class PermissionStatus { GRANTED, CAN_ASK, DENIED_PERMANENTLY }

/** Which runtime permission Wi-Fi Direct discovery needs on each Android version. Pure functions. */
object WifiDirectPermissions {
    /** Android 13 (API 33) introduced the dedicated "Nearby devices" permission. */
    private const val NEARBY_DEVICES_SDK = 33

    fun required(sdkInt: Int): List<String> =
        if (sdkInt >= NEARBY_DEVICES_SDK) {
            listOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    /** Before Android 13 the system Location switch must also be on, or no peers are found. */
    fun needsLocationService(sdkInt: Int): Boolean = sdkInt < NEARBY_DEVICES_SDK

    /**
     * Decides what the permission card should offer.
     * After a denial, if Android no longer wants to show its dialog, the only way left is the app settings.
     */
    fun status(granted: Boolean, requestedBefore: Boolean, shouldShowRationale: Boolean): PermissionStatus = when {
        granted -> PermissionStatus.GRANTED
        requestedBefore && !shouldShowRationale -> PermissionStatus.DENIED_PERMANENTLY
        else -> PermissionStatus.CAN_ASK
    }
}
