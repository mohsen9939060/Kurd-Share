package app.kurdshare.data.apps

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import app.kurdshare.core.appbundle.AppBundle
import app.kurdshare.core.appbundle.BundleException
import app.kurdshare.core.appbundle.BundleManifest
import app.kurdshare.core.appbundle.Compatibility
import app.kurdshare.core.appbundle.InstallFailure
import app.kurdshare.core.appbundle.VersionAdvice
import app.kurdshare.core.log.AppLog
import java.io.IOException

sealed interface BundleInfo {
    data class Ok(
        val manifest: BundleManifest,
        val installedVersionCode: Long?,
        val installedVersionName: String?,
        val advice: VersionAdvice,
        val abiCompatible: Boolean,
    ) : BundleInfo

    /** Not a valid bundle (damaged, hostile, or not a bundle at all). */
    data object Invalid : BundleInfo

    /** The saved file could not be opened. */
    data object Unreadable : BundleInfo
}

sealed interface InstallStart {
    /** The session was committed; the result arrives later in [InstallResultReceiver]. */
    data object Started : InstallStart
    data class Failed(val failure: InstallFailure) : InstallStart
}

/** Reads a received `.kurdapp` and installs it with PackageInstaller (Android shows its own confirmation). */
class AppInstaller(private val context: Context) {
    private val resolver = context.contentResolver

    /** Reads only the manifest and compares it with what is installed now. Background thread. */
    fun inspect(uriString: String): BundleInfo {
        val manifest = try {
            resolver.openInputStream(Uri.parse(uriString))?.use { AppBundle.readManifest(it) } ?: return BundleInfo.Unreadable
        } catch (_: BundleException) {
            return BundleInfo.Invalid
        } catch (_: IOException) {
            return BundleInfo.Unreadable
        } catch (_: SecurityException) {
            return BundleInfo.Unreadable
        }
        val installedInfo = try {
            context.packageManager.getPackageInfo(manifest.packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        val installed = installedInfo?.let { PackageInfoCompat.getLongVersionCode(it) }
        return BundleInfo.Ok(
            manifest = manifest,
            installedVersionCode = installed,
            installedVersionName = installedInfo?.versionName,
            advice = Compatibility.versionAdvice(installed, manifest.versionCode),
            abiCompatible = Compatibility.abiCompatible(Build.SUPPORTED_ABIS.toList(), manifest.apks.map { it.name }),
        )
    }

    /** Android 8+ needs the per-app "install unknown apps" switch; older versions use one global setting. */
    fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesSettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    /** Streams every APK into a PackageInstaller session and commits it. Background thread. */
    fun install(uriString: String): InstallStart {
        val info = inspect(uriString) as? BundleInfo.Ok ?: return InstallStart.Failed(InstallFailure.INVALID)
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(info.manifest.packageName) // an APK of another package is refused by the system
            setSize(info.manifest.totalSize)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }
        val sessionId = try {
            installer.createSession(params)
        } catch (error: IOException) {
            return InstallStart.Failed(InstallFailure.STORAGE)
        } catch (error: SecurityException) {
            return InstallStart.Failed(InstallFailure.BLOCKED)
        }
        try {
            installer.openSession(sessionId).use { session ->
                val input = resolver.openInputStream(Uri.parse(uriString)) ?: throw IOException("Cannot open the bundle")
                input.use {
                    AppBundle.readApks(it) { apk, stream ->
                        session.openWrite(apk.name, 0, apk.size).use { out ->
                            stream.copyTo(out)
                            session.fsync(out)
                        }
                    }
                }
                session.commit(resultIntent(sessionId).intentSender)
            }
            AppLog.i("Apps", "Install session committed")
            return InstallStart.Started
        } catch (error: BundleException) {
            installer.abandonSession(sessionId)
            AppLog.w("Apps", "Bundle refused while installing: ${error.message}")
            return InstallStart.Failed(InstallFailure.INVALID)
        } catch (error: IOException) {
            installer.abandonSession(sessionId)
            AppLog.w("Apps", "Install session failed: ${error.javaClass.simpleName}")
            return InstallStart.Failed(InstallFailure.STORAGE)
        } catch (error: SecurityException) {
            installer.abandonSession(sessionId)
            AppLog.w("Apps", "Install blocked: ${error.javaClass.simpleName}")
            return InstallStart.Failed(InstallFailure.BLOCKED)
        }
    }

    private fun resultIntent(sessionId: Int): PendingIntent {
        val intent = Intent(context, InstallResultReceiver::class.java).setAction(InstallResultReceiver.ACTION)
        // The system adds the status to this intent, so it must be mutable (Android 12+); it is explicit, so it stays private.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        return PendingIntent.getBroadcast(context, sessionId, intent, flags)
    }
}
