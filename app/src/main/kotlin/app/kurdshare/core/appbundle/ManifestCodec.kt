package app.kurdshare.core.appbundle

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Properties

/**
 * Reads and writes the manifest as a Java properties file (JDK-only; non-ASCII text is escaped safely)
 * and validates every field, because the manifest of a received bundle is untrusted.
 */
object ManifestCodec {
    fun encode(manifest: BundleManifest): ByteArray {
        validate(manifest)
        val props = Properties()
        props["format"] = BundleFormat.FORMAT_VERSION.toString()
        props["package"] = manifest.packageName
        props["label"] = manifest.label
        props["versionName"] = manifest.versionName
        props["versionCode"] = manifest.versionCode.toString()
        props["senderSdk"] = manifest.senderSdk.toString()
        props["apk.count"] = manifest.apks.size.toString()
        manifest.apks.forEachIndexed { index, apk ->
            props["apk.$index.name"] = apk.name
            props["apk.$index.size"] = apk.size.toString()
        }
        val out = ByteArrayOutputStream()
        props.store(out, null)
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray): BundleManifest {
        if (bytes.size > BundleFormat.MAX_MANIFEST_BYTES) throw BundleException("Manifest too large")
        val props = Properties()
        try {
            props.load(ByteArrayInputStream(bytes))
        } catch (error: IOException) {
            throw BundleException("Manifest unreadable")
        } catch (error: IllegalArgumentException) {
            throw BundleException("Manifest unreadable")
        }
        fun text(key: String) = props.getProperty(key) ?: throw BundleException("Missing $key")
        fun number(key: String): Long = text(key).toLongOrNull() ?: throw BundleException("Bad number in $key")

        if (number("format") != BundleFormat.FORMAT_VERSION.toLong()) throw BundleException("Unsupported bundle format")
        val count = number("apk.count")
        if (count !in 1..BundleFormat.MAX_APKS.toLong()) throw BundleException("Bad APK count")
        val apks = (0 until count.toInt()).map { ApkEntry(text("apk.$it.name"), number("apk.$it.size")) }
        val manifest = BundleManifest(
            packageName = text("package"),
            label = text("label"),
            versionName = text("versionName"),
            versionCode = number("versionCode"),
            senderSdk = number("senderSdk").coerceIn(0, 1000).toInt(),
            apks = apks,
        )
        validate(manifest)
        return manifest
    }

    fun validate(manifest: BundleManifest) {
        if (!BundleFormat.PACKAGE_NAME.matches(manifest.packageName) || manifest.packageName.length > 255) {
            throw BundleException("Bad package name")
        }
        if (manifest.label.isBlank() || manifest.label.length > BundleFormat.MAX_LABEL_CHARS) throw BundleException("Bad label")
        if (manifest.versionName.length > BundleFormat.MAX_VERSION_NAME_CHARS) throw BundleException("Bad version name")
        if (manifest.label.any { it.code < 0x20 || it.code == 0x7F } || manifest.versionName.any { it.code < 0x20 || it.code == 0x7F }) {
            throw BundleException("Control characters in text")
        }
        if (manifest.versionCode < 0) throw BundleException("Bad version code")
        if (manifest.apks.isEmpty() || manifest.apks.size > BundleFormat.MAX_APKS) throw BundleException("Bad APK count")
        val names = HashSet<String>()
        var total = 0L
        for (apk in manifest.apks) {
            if (!BundleFormat.APK_NAME.matches(apk.name) || apk.name.contains("..")) throw BundleException("Bad APK name")
            if (!names.add(apk.name.lowercase())) throw BundleException("Duplicate APK name")
            if (apk.size < 0) throw BundleException("Bad APK size")
            total += apk.size
            if (total > BundleFormat.MAX_TOTAL_BYTES) throw BundleException("Bundle too large")
        }
    }
}
