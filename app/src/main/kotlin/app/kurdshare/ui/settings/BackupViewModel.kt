package app.kurdshare.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.kurdshare.BuildConfig
import app.kurdshare.core.backup.BackupCodec
import app.kurdshare.core.backup.BackupData
import app.kurdshare.core.backup.BackupError
import app.kurdshare.core.backup.BackupFileIo
import app.kurdshare.core.backup.BackupResult
import app.kurdshare.core.i18n.LanguageController
import app.kurdshare.core.log.AppLog
import app.kurdshare.data.settings.SettingsRepository
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the backup screen shows below the buttons. */
sealed interface BackupStatus {
    data object Idle : BackupStatus
    data object Working : BackupStatus
    data object Saved : BackupStatus
    data object Restored : BackupStatus
    data class Failed(val error: BackupError) : BackupStatus
}

class BackupViewModel(
    private val settings: SettingsRepository,
    private val fileIo: BackupFileIo,
) : ViewModel() {
    private val _status = MutableStateFlow<BackupStatus>(BackupStatus.Idle)
    val status: StateFlow<BackupStatus> = _status.asStateFlow()

    /** Writes the current theme and language to [uri]. */
    fun export(uri: Uri) {
        if (_status.value == BackupStatus.Working) return
        _status.value = BackupStatus.Working
        viewModelScope.launch {
            val theme = settings.theme.first()
            val data = BackupData(theme = theme, language = LanguageController.current())
            val text = BackupCodec.encode(data, BuildConfig.VERSION_NAME, System.currentTimeMillis())
            val error = fileIo.write(uri, text)
            if (error == null) {
                AppLog.i("Backup", "Backup saved")
                _status.value = BackupStatus.Saved
            } else {
                AppLog.w("Backup", "Saving backup failed: $error")
                _status.value = BackupStatus.Failed(error)
            }
        }
    }

    /** Reads [uri] and applies the theme and language found in it. */
    fun import(uri: Uri) {
        if (_status.value == BackupStatus.Working) return
        _status.value = BackupStatus.Working
        viewModelScope.launch {
            val outcome = fileIo.read(uri)
            val result = when (outcome) {
                is BackupFileIo.ReadOutcome.Failed -> BackupResult.Failure(outcome.error)
                is BackupFileIo.ReadOutcome.Text -> BackupCodec.decode(outcome.value)
            }
            when (result) {
                is BackupResult.Failure -> {
                    AppLog.w("Backup", "Restore failed: ${result.error}")
                    _status.value = BackupStatus.Failed(result.error)
                }
                is BackupResult.Success -> apply(result.data)
            }
        }
    }

    private suspend fun apply(data: BackupData) {
        try {
            data.theme?.let { settings.setTheme(it) }
        } catch (error: IOException) {
            AppLog.w("Backup", "Restore failed while saving the theme", error)
            _status.value = BackupStatus.Failed(BackupError.IO)
            return
        }
        AppLog.i("Backup", "Settings restored")
        _status.value = BackupStatus.Restored
        // Last on purpose: changing the language restarts the screen (this ViewModel survives that).
        data.language?.let { LanguageController.apply(it) }
    }

    /** Hides the last result message. */
    fun dismiss() {
        if (_status.value != BackupStatus.Working) _status.value = BackupStatus.Idle
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val app = context.applicationContext
            return BackupViewModel(SettingsRepository(app), BackupFileIo(app.contentResolver)) as T
        }
    }
}
