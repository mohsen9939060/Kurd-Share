package app.kurdshare.data.apps

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import app.kurdshare.core.appbundle.ApkEntry
import app.kurdshare.core.appbundle.AppBundle
import app.kurdshare.core.appbundle.BundleException
import app.kurdshare.core.appbundle.BundleFormat
import app.kurdshare.core.appbundle.BundleManifest
import app.kurdshare.core.log.AppLog
import app.kurdshare.core.transfer.FileNames
import app.kurdshare.core.transfer.FileSource
import app.kurdshare.core.transfer.StorageSpace
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream

enum class StageError { NOT_FOUND, NO_SPACE, READ_FAILED }

sealed interface StageResult {
    data class Staged(val source: StagedApp) : StageResult
    data class Failed(val error: StageError) : StageResult
}

/** A bundle prepared in the cache folder, ready to be sent as a normal file. Delete [file] when the transfer ends. */
class StagedApp(val file: File, override val name: String) : FileSource {
    override val size: Long get() = file.length()
    override val mime: String = "application/octet-stream"
    override fun open(): InputStream = FileInputStream(file)
}

/** Packs an installed app (base APK + every split) into one `.kurdapp` file. */
object AppBundler {
    /** Slow and disk-heavy: call from a background thread. */
    fun stage(context: Context, packageName: String): StageResult {
        val pm = context.packageManager
        val info = try {
            pm.getApplicationInfo(packageName, 0) to pm.getPackageInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return StageResult.Failed(StageError.NOT_FOUND)
        }
        val (appInfo, packageInfo) = info
        val paths = appInfo.apkPaths()
        val entries = paths.mapIndexed { index, path ->
            val original = File(path).name
            val name = if (index == 0) "base.apk" else if (BundleFormat.APK_NAME.matches(original) && !original.contains("..")) original else "split_$index.apk"
            ApkEntry(uniqueName(name, index), File(path).length())
        }
        val label = cleanText(pm.getApplicationLabel(appInfo).toString(), BundleFormat.MAX_LABEL_CHARS).ifBlank { packageName }
        val versionName = cleanText(packageInfo.versionName.orEmpty(), BundleFormat.MAX_VERSION_NAME_CHARS)
        val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
        val manifest = BundleManifest(packageName, label, versionName, versionCode, Build.VERSION.SDK_INT, entries)

        val directory = File(context.cacheDir, "outgoing")
        directory.deleteRecursively() // old, unfinished bundles
        if (!directory.mkdirs() && !directory.isDirectory) return StageResult.Failed(StageError.READ_FAILED)
        if (!StorageSpace.hasEnough(directory.usableSpace, manifest.totalSize)) return StageResult.Failed(StageError.NO_SPACE)

        val file = File(directory, "${System.nanoTime()}.${BundleFormat.FILE_EXTENSION}")
        return try {
            file.outputStream().buffered().use { out ->
                AppBundle.write(out, manifest) { entry -> FileInputStream(paths[entries.indexOf(entry)]).buffered() }
            }
            val shown = FileNames.sanitize(AppBundle.fileName(label, versionName.ifEmpty { versionCode.toString() }))
            AppLog.i("Apps", "Bundle prepared: ${entries.size} APK files")
            StageResult.Staged(StagedApp(file, shown))
        } catch (error: BundleException) {
            file.delete()
            AppLog.w("Apps", "Could not prepare the bundle: ${error.message}")
            StageResult.Failed(StageError.READ_FAILED)
        } catch (error: IOException) {
            file.delete()
            AppLog.w("Apps", "Could not prepare the bundle: ${error.javaClass.simpleName}")
            StageResult.Failed(if (directory.usableSpace < manifest.totalSize) StageError.NO_SPACE else StageError.READ_FAILED)
        }
    }

    /** Removes prepared bundles (called when a transfer ends or the app starts). */
    fun clear(context: Context) {
        File(context.cacheDir, "outgoing").deleteRecursively()
    }

    private fun uniqueName(name: String, index: Int): String = if (index == 0 || name != "base.apk") name else "split_$index.apk"

    private fun cleanText(text: String, max: Int): String =
        text.filter { it.code >= 0x20 && it.code != 0x7F }.trim().take(max)
}
