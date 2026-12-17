package app.kurdshare.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.text.Collator

/** One installed app the user may send. [sizeBytes] is the sum of the base APK and all its splits. */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val sizeBytes: Long,
    val icon: Bitmap?,
)

/** The APK files of an installed app: the base APK first, then its splits (most Play apps have splits). */
fun ApplicationInfo.apkPaths(): List<String> = listOf(sourceDir) + (splitSourceDirs?.toList() ?: emptyList())

object AppCatalog {
    private const val ICON_SIZE = 96

    /** Apps the user installed and can open (system apps are left out). Slow: call from a background thread. */
    fun load(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        // Package visibility (Android 11+): the <queries> entry in the manifest lets us see launchable apps.
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val seen = HashSet<String>()
        val apps = ArrayList<InstalledApp>()
        for (resolved in pm.queryIntentActivities(launcher, 0)) {
            val info = resolved.activityInfo?.applicationInfo ?: continue
            if ((info.flags and ApplicationInfo.FLAG_SYSTEM) != 0) continue
            if (!seen.add(info.packageName)) continue
            try {
                val packageInfo = pm.getPackageInfo(info.packageName, 0)
                apps += InstalledApp(
                    packageName = info.packageName,
                    label = resolved.loadLabel(pm).toString().ifBlank { info.packageName },
                    versionName = packageInfo.versionName.orEmpty(),
                    versionCode = PackageInfoCompat.getLongVersionCode(packageInfo),
                    sizeBytes = info.apkPaths().sumOf { File(it).length() },
                    icon = try { resolved.loadIcon(pm).toBitmap(ICON_SIZE, ICON_SIZE) } catch (_: Exception) { null },
                )
            } catch (_: PackageManager.NameNotFoundException) {
                // Uninstalled while we were reading: skip it.
            }
        }
        val collator = Collator.getInstance()
        return apps.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }
}
