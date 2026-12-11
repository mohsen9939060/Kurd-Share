package app.kurdshare.core.wifidirect

/** What stands between the user and a working search. The UI shows one card per value. */
enum class Readiness { UNSUPPORTED, NEEDS_PERMISSION, NEEDS_LOCATION, CHECKING, WIFI_OFF, READY }

object DiscoveryReadiness {
    /**
     * Checks the blockers in the order the user can fix them.
     * [p2pEnabled] is null until the system has told us the Wi-Fi Direct state.
     */
    fun evaluate(
        supported: Boolean,
        permissionGranted: Boolean,
        locationRequired: Boolean,
        locationEnabled: Boolean,
        p2pEnabled: Boolean?,
    ): Readiness = when {
        !supported -> Readiness.UNSUPPORTED
        !permissionGranted -> Readiness.NEEDS_PERMISSION
        locationRequired && !locationEnabled -> Readiness.NEEDS_LOCATION
        p2pEnabled == null -> Readiness.CHECKING
        !p2pEnabled -> Readiness.WIFI_OFF
        else -> Readiness.READY
    }
}
