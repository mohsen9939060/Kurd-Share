package app.kurdshare.core.diagnostics

import android.os.Build
import app.kurdshare.BuildConfig
import java.util.Locale

/** Facts about the app and phone. The report is English on purpose: it is pasted to the developer. */
data class DeviceInfo(
    val appVersionName: String,
    val appVersionCode: Int,
    val androidRelease: String,
    val sdkInt: Int,
    val manufacturer: String,
    val model: String,
    val abis: List<String>,
    val locale: String,
    val theme: String,
) {
    fun toLines(): List<String> = listOf(
        "App: $appVersionName ($appVersionCode)",
        "Android: $androidRelease (API $sdkInt)",
        "Device: $manufacturer $model",
        "ABIs: ${abis.joinToString(", ")}",
        "Locale: $locale",
        "Theme: $theme",
    )

    companion object {
        fun collect(themeKey: String): DeviceInfo = DeviceInfo(
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE,
            androidRelease = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            abis = Build.SUPPORTED_ABIS.toList(),
            locale = Locale.getDefault().toLanguageTag(),
            theme = themeKey,
        )
    }
}

/** Builds the copyable text report. Pure function (takes already collected data). */
object DiagnosticsReport {
    const val DEFAULT_MAX_LOG_LINES = 200

    fun build(
        info: DeviceInfo,
        crash: String?,
        logLines: List<String>,
        maxLogLines: Int = DEFAULT_MAX_LOG_LINES,
        sections: List<Pair<String, List<String>>> = emptyList(),
    ): String = buildString {
        appendLine("=== Kurd-Share diagnostics ===")
        info.toLines().forEach { appendLine(it) }
        appendLine()
        for ((title, lines) in sections) {
            appendLine("=== $title ===")
            lines.forEach { appendLine(it) }
            appendLine()
        }
        appendLine("=== Last crash ===")
        appendLine(crash?.trimEnd() ?: "(none)")
        appendLine()
        val shown = logLines.takeLast(maxLogLines)
        appendLine("=== Recent log (last ${shown.size} lines) ===")
        if (shown.isEmpty()) appendLine("(empty)") else shown.forEach { appendLine(it) }
    }.trimEnd()
}
