package app.kurdshare.core.wifidirect

import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat

/** Reads the phone's current settings that decide whether searching can work. */
object SystemChecks {
    fun permissionsGranted(context: Context, sdk: Int = Build.VERSION.SDK_INT): Boolean =
        WifiDirectPermissions.required(sdk).all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

    fun locationEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return LocationManagerCompat.isLocationEnabled(manager)
    }

    /** Null when the phone does not tell us. */
    fun wifiEnabled(context: Context): Boolean? =
        (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)?.isWifiEnabled
}
