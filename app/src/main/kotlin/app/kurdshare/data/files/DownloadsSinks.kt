package app.kurdshare.data.files

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import app.kurdshare.core.log.AppLog
import app.kurdshare.core.transfer.FileNames
import app.kurdshare.core.transfer.FileSink
import app.kurdshare.core.transfer.Offer
import app.kurdshare.core.transfer.SinkFactory
import app.kurdshare.core.transfer.SinkResult
import app.kurdshare.core.transfer.StorageSpace
import app.kurdshare.core.transfer.TransferError
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.Locale

private const val APP_FOLDER = "KurdShare"

/** The file type comes from OUR reading of the extension: the sender's claim is not trusted. */
private fun guessMime(name: String): String {
    val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
}

/** Saves received files in Downloads/KurdShare (or in Downloads itself if that folder cannot be used). */
class DownloadsSinkFactory(private val context: Context) : SinkFactory {
    override fun create(offer: Offer): SinkResult {
        val free = freeBytes()
        if (free != null && !StorageSpace.hasEnough(free, offer.size)) {
            AppLog.w("Files", "Not enough free space for the offered file")
            return SinkResult.Rejected(TransferError.NO_SPACE)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            SinkResult.Ready(MediaStoreSink(context, offer))
        } else if (hasLegacyPermission(context)) {
            SinkResult.Ready(LegacyDownloadsSink(context, offer))
        } else {
            AppLog.w("Files", "Storage permission missing (Android 9 or older)")
            SinkResult.Rejected(TransferError.STORAGE)
        }
    }

    private fun freeBytes(): Long? = try {
        StatFs(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path).availableBytes
    } catch (_: Exception) {
        null // unknown: skip the check instead of refusing
    }

    companion object {
        /** Android 9 and older need this permission to write to the public Downloads folder. */
        fun needsLegacyPermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

        fun hasLegacyPermission(context: Context): Boolean =
            !needsLegacyPermission() ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
    }
}

/** Android 10+: MediaStore, no permission needed. The file stays "pending" (invisible) until it is complete. */
@RequiresApi(Build.VERSION_CODES.Q)
class MediaStoreSink(context: Context, private val offer: Offer) : FileSink {
    private val resolver = context.contentResolver
    private var uri: Uri? = null

    override fun open(): OutputStream {
        val created = insert("${Environment.DIRECTORY_DOWNLOADS}/$APP_FOLDER")
            ?: insert(Environment.DIRECTORY_DOWNLOADS) // fallback: the Downloads folder itself
            ?: throw IOException("Cannot create a file in Downloads")
        uri = created
        return resolver.openOutputStream(created, "w") ?: throw IOException("Cannot open the new file")
    }

    private fun insert(relativePath: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, offer.name)
            put(MediaStore.MediaColumns.MIME_TYPE, guessMime(offer.name))
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return try {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        } catch (error: Exception) {
            AppLog.w("Files", "MediaStore insert failed for $relativePath: ${error.javaClass.simpleName}")
            null
        }
    }

    override fun commit(): String? {
        val target = uri ?: return null
        resolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        // MediaStore may have renamed the file to avoid a clash ("photo (1).jpg").
        return try {
            resolver.query(target, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            } ?: offer.name
        } catch (_: Exception) {
            offer.name
        }
    }

    override fun location(): String? = uri?.toString()

    override fun abort() {
        val target = uri ?: return
        uri = null
        try {
            resolver.delete(target, null, null)
        } catch (_: Exception) {
            // Nothing more to do.
        }
    }
}

/** Android 9 and older: a plain file in the public Downloads folder (needs WRITE_EXTERNAL_STORAGE). */
class LegacyDownloadsSink(private val context: Context, private val offer: Offer) : FileSink {
    private var directory: File? = null
    private var part: File? = null
    private var finalFile: File? = null

    override fun open(): OutputStream {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val own = File(downloads, APP_FOLDER)
        val target = if ((own.isDirectory || own.mkdirs()) && own.canWrite()) own else downloads
        if (!target.isDirectory && !target.mkdirs()) throw IOException("Downloads folder is not available")
        directory = target
        val temporary = File(target, ".kurdshare-${System.nanoTime()}.part") // hidden until it is complete
        part = temporary
        return temporary.outputStream()
    }

    override fun commit(): String? {
        val folder = directory ?: return null
        val temporary = part ?: return null
        val finalName = FileNames.unique(offer.name) { File(folder, it).exists() }
        val finalFile = File(folder, finalName)
        if (!temporary.renameTo(finalFile)) {
            temporary.delete()
            throw IOException("Cannot save the file")
        }
        part = null
        this.finalFile = finalFile
        MediaScannerConnection.scanFile(context, arrayOf(finalFile.path), arrayOf(guessMime(finalName)), null)
        return finalName
    }

    override fun location(): String? = finalFile?.let { Uri.fromFile(it).toString() }

    override fun abort() {
        part?.delete()
        part = null
    }
}
