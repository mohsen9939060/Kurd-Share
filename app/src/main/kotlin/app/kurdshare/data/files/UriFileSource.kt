package app.kurdshare.data.files

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import app.kurdshare.core.transfer.FileSource
import java.io.IOException
import java.io.InputStream

/** A file picked with the system file picker. The name is only what we announce; the receiver cleans it. */
class UriFileSource private constructor(
    private val resolver: ContentResolver,
    private val uri: Uri,
    override val name: String,
    override val size: Long,
    override val mime: String,
) : FileSource {

    override fun open(): InputStream = resolver.openInputStream(uri) ?: throw IOException("Cannot open the file")

    companion object {
        /** Returns null when the file has no known size (we need it to announce the transfer). */
        fun create(resolver: ContentResolver, uri: Uri): UriFileSource? {
            var name: String? = null
            var size = -1L
            try {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                    }
                }
                if (size < 0) size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            } catch (_: Exception) {
                return null // SecurityException, IllegalArgumentException, IOException ...
            }
            if (size < 0) return null
            val displayName = name?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment ?: "file"
            return UriFileSource(resolver, uri, displayName, size, resolver.getType(uri) ?: "application/octet-stream")
        }
    }
}
