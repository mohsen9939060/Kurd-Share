package app.kurdshare.core.appbundle

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Writes and reads `.kurdapp` files. Pure JDK, so it is tested on a plain JVM. */
object AppBundle {
    /**
     * Writes the manifest followed by every APK. [open] must return exactly `apk.size` bytes
     * (if a file changed while we were reading it the bundle is refused instead of being corrupt).
     */
    fun write(output: OutputStream, manifest: BundleManifest, open: (ApkEntry) -> InputStream) {
        val manifestBytes = ManifestCodec.encode(manifest)
        val zip = ZipOutputStream(output)
        zip.setLevel(Deflater.NO_COMPRESSION) // APKs are already compressed
        zip.putNextEntry(ZipEntry(BundleFormat.MANIFEST_ENTRY))
        zip.write(manifestBytes)
        zip.closeEntry()
        val buffer = ByteArray(64 * 1024)
        for (apk in manifest.apks) {
            zip.putNextEntry(ZipEntry(apk.name))
            var written = 0L
            open(apk).use { input ->
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    written += count
                    if (written > apk.size) throw BundleException("A file grew while it was being read")
                    zip.write(buffer, 0, count)
                }
            }
            if (written != apk.size) throw BundleException("A file shrank while it was being read")
            zip.closeEntry()
        }
        zip.finish()
        zip.flush()
    }

    /** Reads only the manifest (the first entry). Throws [BundleException] for anything that is not a valid bundle. */
    fun readManifest(input: InputStream): BundleManifest {
        try {
            val zip = ZipInputStream(input)
            return readManifest(zip)
        } catch (error: ZipException) {
            throw BundleException("Not a bundle")
        } catch (error: IOException) {
            throw BundleException("Not a bundle")
        }
    }

    private fun readManifest(zip: ZipInputStream): BundleManifest {
        val first = zip.nextEntry ?: throw BundleException("Empty file")
        if (first.name != BundleFormat.MANIFEST_ENTRY || first.isDirectory) throw BundleException("Manifest must come first")
        val bytes = readLimited(zip, BundleFormat.MAX_MANIFEST_BYTES)
        return ManifestCodec.decode(bytes)
    }

    /**
     * Streams every APK to [handler] in order. The handler MUST read each stream to its end.
     * Refuses undeclared, missing, oversized and undersized entries.
     */
    fun readApks(input: InputStream, handler: (ApkEntry, InputStream) -> Unit): BundleManifest {
        try {
            val zip = ZipInputStream(input)
            val manifest = readManifest(zip)
            val remaining = manifest.apks.associateBy { it.name }.toMutableMap()
            while (true) {
                val entry = zip.nextEntry ?: break
                val declared = remaining.remove(entry.name) ?: throw BundleException("Undeclared or repeated entry")
                if (entry.isDirectory) throw BundleException("Directory entry")
                val limited = CountingLimitedInput(zip, declared.size)
                handler(declared, limited)
                limited.requireExactly()
            }
            if (remaining.isNotEmpty()) throw BundleException("Declared APK is missing")
            return manifest
        } catch (error: ZipException) {
            throw BundleException("Corrupt bundle")
        } catch (error: IOException) {
            if (error is BundleStreamException) throw BundleException(error.message ?: "Bad entry size")
            throw error
        }
    }

    /** Suggested file name, e.g. `My App_1.2.3.kurdapp` (cleaned by the caller with FileNames.sanitize). */
    fun fileName(label: String, versionName: String): String =
        "${label}_$versionName.${BundleFormat.FILE_EXTENSION}"

    private fun readLimited(input: InputStream, max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (out.size() + count > max) throw BundleException("Entry too large")
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }
}

private class BundleStreamException(message: String) : IOException(message)

/** Hands out exactly [limit] bytes of an entry: more bytes than declared is an error, and so is stopping early. */
private class CountingLimitedInput(private val source: InputStream, private val limit: Long) : InputStream() {
    private var count = 0L

    override fun read(): Int {
        val one = ByteArray(1)
        val n = read(one, 0, 1)
        return if (n < 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val read = source.read(buffer, offset, length)
        if (read < 0) return -1
        count += read
        if (count > limit) throw BundleStreamException("Entry is larger than declared")
        return read
    }

    fun requireExactly() {
        // Drain what the handler left, then compare with the declared size.
        val scratch = ByteArray(8192)
        while (read(scratch, 0, scratch.size) >= 0) { /* count only */ }
        if (count != limit) throw BundleStreamException("Entry is smaller than declared")
    }
}
