package app.kurdshare.core.appbundle

/** One APK inside a bundle (the base APK or a split). */
data class ApkEntry(val name: String, val size: Long)

/**
 * Describes an app bundle (`.kurdapp` = a zip with a manifest and the APK files).
 * Everything here comes from the SENDER, so it is untrusted text until validated.
 */
data class BundleManifest(
    val packageName: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val senderSdk: Int,
    val apks: List<ApkEntry>,
) {
    val totalSize: Long get() = apks.sumOf { it.size }
}

/** The bundle is malformed or unsafe. The message is for the log, not for the user. */
class BundleException(message: String) : Exception(message)

object BundleFormat {
    const val FORMAT_VERSION = 1
    const val FILE_EXTENSION = "kurdapp"
    const val MANIFEST_ENTRY = "kurdshare-app.properties"
    const val MAX_APKS = 64
    const val MAX_LABEL_CHARS = 100
    const val MAX_VERSION_NAME_CHARS = 60
    const val MAX_MANIFEST_BYTES = 32 * 1024
    const val MAX_TOTAL_BYTES = 16L * 1024 * 1024 * 1024

    val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
    val APK_NAME = Regex("[A-Za-z0-9._-]{1,100}\\.apk")

    fun isBundleName(fileName: String): Boolean = fileName.endsWith(".$FILE_EXTENSION", ignoreCase = true)
}
