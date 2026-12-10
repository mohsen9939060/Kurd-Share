package app.kurdshare.core.backup

import android.content.ContentResolver
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads and writes backup files through the system file picker (Storage Access Framework),
 * so the app needs no storage permission.
 */
class BackupFileIo(private val resolver: ContentResolver) {
    /** Writes [text] to [uri]. Returns null on success. */
    suspend fun write(uri: Uri, text: String): BackupError? = withContext(Dispatchers.IO) {
        try {
            // "wt" = write and truncate, so an older longer file does not leave garbage at the end.
            val stream = resolver.openOutputStream(uri, "wt") ?: return@withContext BackupError.IO
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            null
        } catch (_: IOException) {
            BackupError.IO
        } catch (_: SecurityException) {
            BackupError.IO
        }
    }

    /** Reads the file as text, or returns the failure reason. Files over [MAX_BYTES] are rejected. */
    suspend fun read(uri: Uri): ReadOutcome = withContext(Dispatchers.IO) {
        try {
            val stream = resolver.openInputStream(uri) ?: return@withContext ReadOutcome.Failed(BackupError.IO)
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    out.write(buffer, 0, count)
                    if (out.size() > MAX_BYTES) return@withContext ReadOutcome.Failed(BackupError.CORRUPT)
                }
                ReadOutcome.Text(out.toString(Charsets.UTF_8.name()))
            }
        } catch (_: IOException) {
            ReadOutcome.Failed(BackupError.IO)
        } catch (_: SecurityException) {
            ReadOutcome.Failed(BackupError.IO)
        }
    }

    sealed interface ReadOutcome {
        data class Text(val value: String) : ReadOutcome
        data class Failed(val error: BackupError) : ReadOutcome
    }

    companion object {
        /** A settings backup is tiny; anything bigger is not one. */
        const val MAX_BYTES = 256 * 1024
    }
}
