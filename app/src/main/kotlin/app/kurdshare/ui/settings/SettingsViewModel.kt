package app.kurdshare.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.kurdshare.core.log.AppLog
import app.kurdshare.data.settings.SettingsRepository
import app.kurdshare.ui.theme.ThemeId
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the UI needs from settings. [loaded] is false until the first disk read finishes. */
data class SettingsState(
    val loaded: Boolean = false,
    /** Null means "never chosen": the UI then follows the system dark mode. */
    val theme: ThemeId? = null,
)

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.theme.collect { theme -> _state.value = SettingsState(loaded = true, theme = theme) }
        }
    }

    fun selectTheme(id: ThemeId) {
        // Update the screen at once; the disk write follows.
        _state.value = _state.value.copy(theme = id)
        viewModelScope.launch {
            try {
                repository.setTheme(id)
            } catch (error: IOException) {
                // Could not save: the theme still applies until the app is closed.
                AppLog.w("Settings", "Could not save the theme", error)
            }
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(SettingsRepository(context.applicationContext)) as T
    }
}
