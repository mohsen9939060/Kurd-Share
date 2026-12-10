package app.kurdshare.core.backup

import app.kurdshare.core.i18n.AppLanguage
import app.kurdshare.ui.theme.ThemeId
import org.json.JSONException
import org.json.JSONObject

/** The settings stored in a backup. A null field means "not in the file": leave it unchanged on restore. */
data class BackupData(
    val theme: ThemeId?,
    val language: AppLanguage?,
)

/** Why a backup could not be read. Mapped to user-facing text in the UI. */
enum class BackupError { NOT_A_BACKUP, UNSUPPORTED_VERSION, CORRUPT, IO }

sealed interface BackupResult {
    data class Success(val data: BackupData) : BackupResult
    data class Failure(val error: BackupError) : BackupResult
}

/**
 * Reads and writes the backup file (JSON). Unknown fields are ignored so that
 * newer files with extra data still restore what this version understands.
 */
object BackupCodec {
    const val FORMAT_VERSION = 1
    private const val APP_ID = "Kurd-Share"
    private const val LANGUAGE_SYSTEM = "system"

    fun encode(data: BackupData, appVersion: String, createdAtMillis: Long): String {
        val settings = JSONObject()
        data.theme?.let { settings.put("theme", it.key) }
        data.language?.let { settings.put("language", it.tag ?: LANGUAGE_SYSTEM) }
        return JSONObject()
            .put("app", APP_ID)
            .put("format", FORMAT_VERSION)
            .put("appVersion", appVersion)
            .put("createdAt", createdAtMillis)
            .put("settings", settings)
            .toString(2)
    }

    fun decode(text: String): BackupResult {
        val root = try {
            JSONObject(text)
        } catch (_: JSONException) {
            return BackupResult.Failure(BackupError.CORRUPT)
        }
        if (root.optString("app") != APP_ID) return BackupResult.Failure(BackupError.NOT_A_BACKUP)
        val format = root.optInt("format", -1)
        if (format < 1) return BackupResult.Failure(BackupError.CORRUPT)
        if (format > FORMAT_VERSION) return BackupResult.Failure(BackupError.UNSUPPORTED_VERSION)
        val settings = root.optJSONObject("settings") ?: return BackupResult.Failure(BackupError.CORRUPT)

        val theme = ThemeId.fromKey(settings.optString("theme").ifEmpty { null })
        val language = when (val tag = settings.optString("language").ifEmpty { null }) {
            null -> null
            LANGUAGE_SYSTEM -> AppLanguage.SYSTEM
            else -> AppLanguage.entries.firstOrNull { it.tag == tag }
        }
        return BackupResult.Success(BackupData(theme, language))
    }
}
