package app.kurdshare.nearby

import android.content.Context
import android.content.Intent
import app.kurdshare.core.appbundle.InstallFailure
import app.kurdshare.data.apps.AppInstaller
import app.kurdshare.data.apps.BundleInfo
import app.kurdshare.data.apps.InstallStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface InstallState {
    data object Idle : InstallState
    /** Streaming the APK files into the system installer. */
    data object Preparing : InstallState
    /** Android shows its own confirmation window. */
    data object WaitingForUser : InstallState
    data object Done : InstallState
    data class Failed(val failure: InstallFailure) : InstallState
}

/** Installs a received app bundle and tracks the result that PackageInstaller reports back. */
class InstallCoordinator(context: Context, private val scope: CoroutineScope) {
    private val installer = AppInstaller(context.applicationContext)
    private val _state = MutableStateFlow<InstallState>(InstallState.Idle)
    val state: StateFlow<InstallState> = _state.asStateFlow()

    suspend fun inspect(uri: String): BundleInfo = withContext(Dispatchers.IO) { installer.inspect(uri) }

    fun canInstall(): Boolean = installer.canInstall()

    fun unknownSourcesSettingsIntent(): Intent = installer.unknownSourcesSettingsIntent()

    fun install(uri: String) {
        val current = _state.value
        if (current is InstallState.Preparing || current is InstallState.WaitingForUser) return
        _state.value = InstallState.Preparing
        scope.launch(Dispatchers.IO) {
            when (val start = installer.install(uri)) {
                InstallStart.Started -> {
                    // The system should answer within seconds; do not wait forever if it never does.
                    delay(RESULT_TIMEOUT_MS)
                    if (_state.value is InstallState.Preparing) _state.value = InstallState.Failed(InstallFailure.TIMEOUT)
                }
                is InstallStart.Failed -> _state.value = InstallState.Failed(start.failure)
            }
        }
    }

    // Called by InstallResultReceiver.
    fun onWaitingForUser() { _state.value = InstallState.WaitingForUser }
    fun onSuccess() { _state.value = InstallState.Done }
    fun onFailure(failure: InstallFailure) { _state.value = InstallState.Failed(failure) }

    fun reset() { _state.value = InstallState.Idle }

    private companion object {
        const val RESULT_TIMEOUT_MS = 90_000L
    }
}
