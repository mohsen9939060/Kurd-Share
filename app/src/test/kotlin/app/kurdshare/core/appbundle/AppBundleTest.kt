package app.kurdshare.core.appbundle

import app.kurdshare.core.transfer.FileNames
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AppBundleTest {
    private fun bytes(size: Int, seed: Int) = ByteArray(size) { (it * 31 + seed).toByte() }

    private fun manifest(vararg apks: Pair<String, Int>) = BundleManifest(
        packageName = "com.example.app",
        label = "My App",
        versionName = "1.2.3",
        versionCode = 42,
        senderSdk = 34,
        apks = apks.map { ApkEntry(it.first, it.second.toLong()) },
    )

    private fun build(manifest: BundleManifest, files: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        AppBundle.write(out, manifest) { ByteArrayInputStream(files.getValue(it.name)) }
        return out.toByteArray()
    }

    /** A zip made by hand, so tests can build broken or hostile bundles. */
    private fun rawZip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, data) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun expectBundleError(block: () -> Unit) {
        try {
            block()
            fail("Expected BundleException")
        } catch (expected: BundleException) {
            // ok
        }
    }

    private fun readAll(zip: ByteArray): Map<String, ByteArray> {
        val result = LinkedHashMap<String, ByteArray>()
        AppBundle.readApks(ByteArrayInputStream(zip)) { apk, input -> result[apk.name] = input.readBytes() }
        return result
    }

    @Test
    fun roundTripKeepsEveryByteAndTheManifest() {
        val files = mapOf("base.apk" to bytes(300_000, 1), "split_config.arm64_v8a.apk" to bytes(70_000, 2), "split_config.fa.apk" to ByteArray(0))
        val m = manifest("base.apk" to 300_000, "split_config.arm64_v8a.apk" to 70_000, "split_config.fa.apk" to 0)
        val zip = build(m, files)
        assertEquals(m, AppBundle.readManifest(ByteArrayInputStream(zip)))
        val read = readAll(zip)
        assertEquals(files.keys.toList(), read.keys.toList())
        for ((name, data) in files) assertArrayEquals(name, data, read.getValue(name))
    }

    @Test
    fun persianAndSpecialTextSurvives() {
        val m = manifest("base.apk" to 3).copy(label = "برنامه‌ی من ڕەنگ 😀", versionName = "۱٫۲-beta")
        val back = AppBundle.readManifest(ByteArrayInputStream(build(m, mapOf("base.apk" to bytes(3, 0)))))
        assertEquals(m.label, back.label)
        assertEquals(m.versionName, back.versionName)
    }

    @Test
    fun writerRefusesAFileThatChangedSize() {
        val m = manifest("base.apk" to 100)
        expectBundleError { build(m, mapOf("base.apk" to bytes(99, 0))) }
        expectBundleError { build(m, mapOf("base.apk" to bytes(101, 0))) }
    }

    @Test
    fun notABundleAtAll() {
        expectBundleError { AppBundle.readManifest(ByteArrayInputStream(ByteArray(0))) }
        expectBundleError { AppBundle.readManifest(ByteArrayInputStream("hello, I am not a zip".toByteArray())) }
        expectBundleError { AppBundle.readManifest(ByteArrayInputStream(rawZip("other.txt" to ByteArray(5)))) }
        expectBundleError { readAll(ByteArray(100) { 7 }) }
    }

    @Test
    fun manifestMustBeTheFirstEntry() {
        val m = manifest("base.apk" to 3)
        expectBundleError { readAll(rawZip("base.apk" to bytes(3, 0), BundleFormat.MANIFEST_ENTRY to ManifestCodec.encode(m))) }
    }

    @Test
    fun extraUndeclaredEntryIsRefused() {
        val m = manifest("base.apk" to 3)
        val zip = rawZip(BundleFormat.MANIFEST_ENTRY to ManifestCodec.encode(m), "base.apk" to bytes(3, 0), "evil.apk" to bytes(9, 1))
        expectBundleError { readAll(zip) }
    }

    @Test
    fun repeatedEntryIsRefused() {
        // ZipOutputStream will not write two entries with one name, so patch one name's bytes (same length) afterwards.
        val m = manifest("base.apk" to 3)
        val zip = rawZip(BundleFormat.MANIFEST_ENTRY to ManifestCodec.encode(m), "base.apk" to bytes(3, 0), "base.apx" to bytes(3, 0))
        val patched = String(zip, Charsets.ISO_8859_1).replace("base.apx", "base.apk").toByteArray(Charsets.ISO_8859_1)
        expectBundleError { readAll(patched) }
    }

    @Test
    fun missingDeclaredEntryIsRefused() {
        val m = manifest("base.apk" to 3, "split_a.apk" to 3)
        expectBundleError { readAll(rawZip(BundleFormat.MANIFEST_ENTRY to ManifestCodec.encode(m), "base.apk" to bytes(3, 0))) }
    }

    @Test
    fun entryLargerThanDeclaredIsRefused() {
        val m = manifest("base.apk" to 10)
        expectBundleError { readAll(rawZip(BundleFormat.MANIFEST_ENTRY to ManifestCodec.encode(m), "base.apk" to bytes(20, 0))) }
    }

    @Test
    fun entryShorterThanDeclaredIsRefused() {
        val m = manifest("base.apk" to 10)
        expectBundleError { readAll(rawZip(BundleFormat.MANIFEST_ENTRY to ManifestCodec.encode(m), "base.apk" to bytes(5, 0))) }
    }

    @Test
    fun aHandlerThatReadsNothingStillGetsTheSizeChecked() {
        val m = manifest("base.apk" to 10)
        val good = rawZip(BundleFormat.MANIFEST_ENTRY to ManifestCodec.encode(m), "base.apk" to bytes(10, 0))
        AppBundle.readApks(ByteArrayInputStream(good)) { _, _ -> /* ignores the data */ }
        val bad = rawZip(BundleFormat.MANIFEST_ENTRY to ManifestCodec.encode(m), "base.apk" to bytes(11, 0))
        expectBundleError { AppBundle.readApks(ByteArrayInputStream(bad)) { _, _ -> } }
    }

    // ------------------------------------------------------------ manifest validation

    private fun raw(vararg pairs: Pair<String, String>): ByteArray {
        val props = Properties()
        pairs.forEach { props[it.first] = it.second }
        return ByteArrayOutputStream().also { props.store(it, null) }.toByteArray()
    }

    private val goodPairs = arrayOf(
        "format" to "1", "package" to "com.example.app", "label" to "App", "versionName" to "1", "versionCode" to "1",
        "senderSdk" to "30", "apk.count" to "1", "apk.0.name" to "base.apk", "apk.0.size" to "5",
    )

    private fun withChange(key: String, value: String?): ByteArray {
        val map = goodPairs.toMap().toMutableMap()
        if (value == null) map.remove(key) else map[key] = value
        return raw(*map.map { it.key to it.value }.toTypedArray())
    }

    @Test
    fun aGoodRawManifestIsAccepted() {
        assertEquals("com.example.app", ManifestCodec.decode(raw(*goodPairs)).packageName)
    }

    @Test
    fun badManifestsAreRefused() {
        val bad = listOf(
            withChange("format", "2"), withChange("format", null), withChange("format", "x"),
            withChange("package", "notapackage"), withChange("package", "com..double"), withChange("package", "1com.app"),
            withChange("package", "com.example/../x"), withChange("package", null),
            withChange("label", ""), withChange("label", "a".repeat(101)), withChange("label", "bad\u0007label"),
            withChange("versionCode", "-1"), withChange("versionCode", "abc"),
            withChange("apk.count", "0"), withChange("apk.count", "65"), withChange("apk.count", "-3"),
            withChange("apk.0.name", "../evil.apk"), withChange("apk.0.name", "a/b.apk"), withChange("apk.0.name", "base.exe"),
            withChange("apk.0.name", "a..b.apk"), withChange("apk.0.name", ".apk"), withChange("apk.0.name", "x".repeat(120) + ".apk"),
            withChange("apk.0.size", "-1"), withChange("apk.0.size", "99999999999999"), withChange("apk.0.size", null),
        )
        for ((index, bytes) in bad.withIndex()) {
            try {
                ManifestCodec.decode(bytes)
                fail("Manifest #$index should have been refused")
            } catch (expected: BundleException) {
                // ok
            }
        }
        expectBundleError { ManifestCodec.decode(ByteArray(BundleFormat.MAX_MANIFEST_BYTES + 1)) }
    }

    @Test
    fun duplicateApkNamesAreRefusedEvenWithDifferentCase() {
        val m = manifest("base.apk" to 1, "BASE.apk" to 1)
        expectBundleError { ManifestCodec.validate(m) }
    }

    @Test
    fun totalSizeIsCapped() {
        val big = BundleFormat.MAX_TOTAL_BYTES
        expectBundleError { ManifestCodec.validate(manifest("a.apk" to 1).copy(apks = listOf(ApkEntry("a.apk", big), ApkEntry("b.apk", 1)))) }
    }

    @Test
    fun fileNameIsCleanedByTheNormalSanitizer() {
        assertEquals("My App_1.2.3.kurdapp", FileNames.sanitize(AppBundle.fileName("My App", "1.2.3")))
        assertEquals("B_1.0.kurdapp", FileNames.sanitize(AppBundle.fileName("A/B", "1.0")))
        assertTrue(BundleFormat.isBundleName("x.KURDAPP"))
        assertFalse(BundleFormat.isBundleName("x.apk"))
    }
}

class CompatibilityTest {
    @Test
    fun versionAdvice() {
        assertEquals(VersionAdvice.NEW_APP, Compatibility.versionAdvice(null, 5))
        assertEquals(VersionAdvice.UPDATE, Compatibility.versionAdvice(4, 5))
        assertEquals(VersionAdvice.SAME_VERSION, Compatibility.versionAdvice(5, 5))
        assertEquals(VersionAdvice.OLDER_VERSION, Compatibility.versionAdvice(6, 5))
    }

    @Test
    fun abiSplitsAreRecognised() {
        val names = listOf("base.apk", "split_config.arm64_v8a.apk", "split_config.xxhdpi.apk", "split_config.fa.apk", "config.x86_64.apk")
        assertEquals(setOf("arm64-v8a", "x86-64"), Compatibility.abisInBundle(names))
        assertEquals(emptySet<String>(), Compatibility.abisInBundle(listOf("base.apk", "split_config.en.apk")))
    }

    @Test
    fun compatibilityWithThePhone() {
        val arm = listOf("base.apk", "split_config.arm64_v8a.apk")
        assertTrue(Compatibility.abiCompatible(listOf("arm64-v8a", "armeabi-v7a", "armeabi"), arm))
        assertFalse(Compatibility.abiCompatible(listOf("x86_64", "x86"), arm))
        assertTrue("no CPU-specific part: fine everywhere", Compatibility.abiCompatible(listOf("x86"), listOf("base.apk", "split_config.fa.apk")))
        // a 64-bit phone also runs 32-bit parts when it lists them
        assertTrue(Compatibility.abiCompatible(listOf("arm64-v8a", "armeabi-v7a"), listOf("base.apk", "split_config.armeabi_v7a.apk")))
        assertFalse(Compatibility.abiCompatible(listOf("arm64-v8a"), listOf("base.apk", "split_config.armeabi_v7a.apk")))
    }

    @Test
    fun installStatusesMapToFailures() {
        assertEquals(InstallFailure.CANCELLED, InstallFailure.fromStatus(3))
        assertEquals(InstallFailure.BLOCKED, InstallFailure.fromStatus(2))
        assertEquals(InstallFailure.INVALID, InstallFailure.fromStatus(4))
        assertEquals(InstallFailure.CONFLICT, InstallFailure.fromStatus(5))
        assertEquals(InstallFailure.STORAGE, InstallFailure.fromStatus(6))
        assertEquals(InstallFailure.INCOMPATIBLE, InstallFailure.fromStatus(7))
        assertEquals(InstallFailure.TIMEOUT, InstallFailure.fromStatus(8))
        assertEquals(InstallFailure.OTHER, InstallFailure.fromStatus(1))
        assertEquals(InstallFailure.OTHER, InstallFailure.fromStatus(99))
    }
}
