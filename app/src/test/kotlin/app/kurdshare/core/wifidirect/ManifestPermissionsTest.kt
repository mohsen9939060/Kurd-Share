package app.kurdshare.core.wifidirect

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Guards the permission rules in AndroidManifest.xml: they are easy to break by accident
 * and a wrong version limit would silently break discovery on some Android versions.
 * Runs on the plain JVM (working directory = the `app` module).
 */
class ManifestPermissionsTest {
    private val androidNs = "http://schemas.android.com/apk/res/android"

    private val manifest: Element by lazy {
        val file = File("src/main/AndroidManifest.xml")
        assertTrue("Missing ${file.path}", file.exists())
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        factory.newDocumentBuilder().parse(file).documentElement
    }

    private fun elements(tag: String): List<Element> {
        val nodes = manifest.getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun permission(name: String): Element? =
        elements("uses-permission").firstOrNull { it.getAttributeNS(androidNs, "name") == "android.permission.$name" }

    @Test
    fun declaresExactlyTheExpectedPermissions() {
        // Update this list on purpose when a later step needs more. INTERNET (a normal permission) is only for the
        // TCP socket between the two phones; it is not used to reach the internet. The foreground-service and notification
        // permissions keep a transfer alive with the screen off; the storage one is only for Android 9 and older.
        // REQUEST_INSTALL_PACKAGES lets the user install an app received from another phone (Android still confirms).
        val declared = elements("uses-permission").map { it.getAttributeNS(androidNs, "name").removePrefix("android.permission.") }.toSet()
        assertEquals(
            setOf(
                "INTERNET", "ACCESS_WIFI_STATE", "CHANGE_WIFI_STATE", "ACCESS_FINE_LOCATION", "NEARBY_WIFI_DEVICES",
                "FOREGROUND_SERVICE", "FOREGROUND_SERVICE_CONNECTED_DEVICE", "POST_NOTIFICATIONS", "WRITE_EXTERNAL_STORAGE",
                "REQUEST_INSTALL_PACKAGES",
            ),
            declared,
        )
    }

    @Test
    fun locationPermissionStopsAtAndroid12() {
        assertEquals("32", permission("ACCESS_FINE_LOCATION")!!.getAttributeNS(androidNs, "maxSdkVersion"))
    }

    @Test
    fun legacyStoragePermissionStopsAtAndroid9() {
        assertEquals("28", permission("WRITE_EXTERNAL_STORAGE")!!.getAttributeNS(androidNs, "maxSdkVersion"))
    }

    @Test
    fun transferServiceIsPrivateAndTypedForConnectedDevices() {
        val service = elements("service").first { it.getAttributeNS(androidNs, "name").endsWith("TransferService") }
        assertEquals("false", service.getAttributeNS(androidNs, "exported"))
        assertEquals("connectedDevice", service.getAttributeNS(androidNs, "foregroundServiceType"))
    }

    @Test
    fun appListingUsesQueriesNotTheBroadPermission() {
        assertTrue("QUERY_ALL_PACKAGES must not be used", permission("QUERY_ALL_PACKAGES") == null)
        val launcherQuery = elements("queries").flatMap { queries ->
            val intents = queries.getElementsByTagName("category")
            (0 until intents.length).map { (intents.item(it) as Element).getAttributeNS(androidNs, "name") }
        }
        assertTrue(launcherQuery.contains("android.intent.category.LAUNCHER"))
    }

    @Test
    fun installResultReceiverIsPrivate() {
        val receiver = elements("receiver").first { it.getAttributeNS(androidNs, "name").endsWith("InstallResultReceiver") }
        assertEquals("false", receiver.getAttributeNS(androidNs, "exported"))
    }

    @Test
    fun nearbyDevicesIsNeverForLocation() {
        assertEquals("neverForLocation", permission("NEARBY_WIFI_DEVICES")!!.getAttributeNS(androidNs, "usesPermissionFlags"))
    }

    @Test
    fun wifiDirectHardwareIsOptional() {
        val feature = elements("uses-feature").first { it.getAttributeNS(androidNs, "name") == "android.hardware.wifi.direct" }
        assertEquals("false", feature.getAttributeNS(androidNs, "required"))
    }

    @Test
    fun everyRuntimePermissionTheCodeAsksForIsDeclared() {
        for (sdk in listOf(24, 32, 33, 35)) {
            for (name in WifiDirectPermissions.required(sdk)) {
                assertTrue("$name is not declared in the manifest", permission(name.removePrefix("android.permission.")) != null)
            }
        }
    }
}
