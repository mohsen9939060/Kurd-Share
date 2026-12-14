package app.kurdshare.nearby

import android.content.Context
import android.os.Build
import app.kurdshare.core.pairing.label
import app.kurdshare.core.transfer.label
import app.kurdshare.core.wifidirect.DiscoveryReadiness
import app.kurdshare.core.wifidirect.DiscoveryState
import app.kurdshare.core.wifidirect.SystemChecks
import app.kurdshare.core.wifidirect.WifiDirectPermissions

/** A snapshot of everything that decides whether nearby phones can be found. Facts only: no names, addresses or codes. */
object NearbyDiagnostics {
    fun lines(context: Context, hub: NearbyHub): List<String> {
        val sdk = Build.VERSION.SDK_INT
        val wifi = hub.wifi.state.value
        val granted = SystemChecks.permissionsGranted(context, sdk)
        val locationRequired = WifiDirectPermissions.needsLocationService(sdk)
        val location = SystemChecks.locationEnabled(context)
        val readiness = DiscoveryReadiness.evaluate(wifi.supported, granted, locationRequired, location, wifi.p2pEnabled)
        val discovery = when (val d = wifi.discovery) {
            DiscoveryState.Idle -> "Idle"
            DiscoveryState.Discovering -> "Discovering"
            is DiscoveryState.Error -> "Error(${d.error})"
        }
        val needed = WifiDirectPermissions.required(sdk).joinToString { it.removePrefix("android.permission.") }
        return listOf(
            "Wi-Fi Direct supported: ${wifi.supported}",
            "Wi-Fi switch on: ${SystemChecks.wifiEnabled(context)}",
            "Wi-Fi Direct state: ${wifi.p2pEnabled ?: "unknown"}",
            "Permission ($needed) granted: $granted",
            "Location switch on: $location (needed on this Android: $locationRequired)",
            "Readiness: $readiness",
            "Discovery: $discovery",
            "Peers seen: ${wifi.peers.size}",
            "Group formed: ${wifi.connection.groupFormed}",
            "Link: ${hub.link.state.value.label()}",
            "Transfer: ${hub.transfers.state.value.label()}",
        )
    }
}
