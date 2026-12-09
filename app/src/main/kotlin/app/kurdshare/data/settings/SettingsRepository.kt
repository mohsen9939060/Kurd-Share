package app.kurdshare.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.kurdshare.ui.theme.ThemeId
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

// One DataStore per process. Data stays on the device only.
private val Context.settingsStore by preferencesDataStore(name = "settings")

/** Persists user settings. The language is stored by AppCompat itself. */
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore
    private val themeKey = stringPreferencesKey("theme")

    /** Emits the chosen theme, or null while the user never chose one. */
    val theme: Flow<ThemeId?> = store.data
        .catch { error ->
            // A damaged/unreadable file must not crash the app: fall back to defaults.
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> ThemeId.fromKey(prefs[themeKey]) }

    suspend fun setTheme(id: ThemeId) {
        store.edit { it[themeKey] = id.key }
    }
}
