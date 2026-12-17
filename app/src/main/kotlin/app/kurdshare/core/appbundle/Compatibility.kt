package app.kurdshare.core.appbundle

enum class VersionAdvice { NEW_APP, UPDATE, SAME_VERSION, OLDER_VERSION }

object Compatibility {
    /** What installing this bundle would do, given the version that is installed now (null = not installed). */
    fun versionAdvice(installedVersionCode: Long?, bundleVersionCode: Long): VersionAdvice = when {
        installedVersionCode == null -> VersionAdvice.NEW_APP
        bundleVersionCode > installedVersionCode -> VersionAdvice.UPDATE
        bundleVersionCode == installedVersionCode -> VersionAdvice.SAME_VERSION
        else -> VersionAdvice.OLDER_VERSION
    }

    private val ABI_SPLIT = Regex("config\\.(arm64_v8a|armeabi_v7a|armeabi|x86_64|x86|mips64|mips)(\\.|\\b)", RegexOption.IGNORE_CASE)

    /** The CPU types the bundle ships native code for (from split names like `split_config.arm64_v8a.apk`). */
    fun abisInBundle(apkNames: List<String>): Set<String> =
        apkNames.mapNotNull { ABI_SPLIT.find(it)?.groupValues?.get(1)?.lowercase()?.replace('_', '-') }.toSet()

    /**
     * True when the bundle has no CPU-specific part, or at least one matches this phone.
     * (A bundle without a matching CPU part installs but would crash on start.)
     */
    fun abiCompatible(deviceAbis: List<String>, apkNames: List<String>): Boolean {
        val shipped = abisInBundle(apkNames)
        if (shipped.isEmpty()) return true
        val supported = deviceAbis.map { it.lowercase().replace('_', '-') }.toSet()
        return shipped.any { it in supported }
    }
}

/** Mirrors the PackageInstaller status codes (so the mapping is testable without Android). */
object InstallStatus {
    const val PENDING_USER_ACTION = -1
    const val SUCCESS = 0
    const val FAILURE = 1
    const val FAILURE_BLOCKED = 2
    const val FAILURE_ABORTED = 3
    const val FAILURE_INVALID = 4
    const val FAILURE_CONFLICT = 5
    const val FAILURE_STORAGE = 6
    const val FAILURE_INCOMPATIBLE = 7
    const val FAILURE_TIMEOUT = 8
}

enum class InstallFailure {
    CANCELLED, BLOCKED, INVALID, CONFLICT, STORAGE, INCOMPATIBLE, TIMEOUT, OTHER;

    companion object {
        fun fromStatus(status: Int): InstallFailure = when (status) {
            InstallStatus.FAILURE_ABORTED -> CANCELLED
            InstallStatus.FAILURE_BLOCKED -> BLOCKED
            InstallStatus.FAILURE_INVALID -> INVALID
            InstallStatus.FAILURE_CONFLICT -> CONFLICT
            InstallStatus.FAILURE_STORAGE -> STORAGE
            InstallStatus.FAILURE_INCOMPATIBLE -> INCOMPATIBLE
            InstallStatus.FAILURE_TIMEOUT -> TIMEOUT
            else -> OTHER
        }
    }
}
