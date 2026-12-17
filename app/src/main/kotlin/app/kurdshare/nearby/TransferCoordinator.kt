package app.kurdshare.nearby

import android.content.Context
import android.net.Uri
import app.kurdshare.core.log.AppLog
import app.kurdshare.core.pairing.LinkState
import app.kurdshare.core.transfer.Direction
import app.kurdshare.core.transfer.Offer
import app.kurdshare.core.transfer.TransferError
import app.kurdshare.core.transfer.TransferSession
import app.kurdshare.core.transfer.TransferState
import app.kurdshare.core.transfer.label
import app.kurdshare.core.wifidirect.LinkController
import app.kurdshare.data.apps.AppBundler
import app.kurdshare.data.apps.StageError
import app.kurdshare.data.apps.StageResult
import app.kurdshare.data.apps.StagedApp
import app.kurdshare.data.files.DownloadsSinkFactory
import app.kurdshare.data.files.UriFileSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Owns the [TransferSession] while the link is [LinkState.Connected] and offers simple actions to the UI.
 * File names and sizes are never logged.
 */
class TransferCoordinator(
    private val context: Context,
    private val link: LinkController,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<TransferState>(TransferState.Idle)
    val state: StateFlow<TransferState> = _state.asStateFlow()

    /** True while an app is being packed into a bundle (can take a while for big apps). */
    private val _preparingApp = MutableStateFlow(false)
    val preparingApp: StateFlow<Boolean> = _preparingApp.asStateFlow()

    @Volatile private var staged: StagedApp? = null
    @Volatile private var session: TransferSession? = null
    @Volatile private var pending: TransferSession.OfferDecision? = null
    @Volatile private var lastLoggedKind: String? = null

    init {
        scope.launch {
            link.state.map { it is LinkState.Connected }.distinctUntilChanged().collect { connected ->
                if (connected) open() else close()
            }
        }
    }

    private fun open() {
        val channel = link.channel ?: return
        close()
        session = TransferSession(
            channel,
            object : TransferSession.Listener {
                override fun onState(state: TransferState) {
                    logTransition(state)
                    if (state is TransferState.Completed || state is TransferState.Failed) discardStaged()
                    _state.value = state
                }

                override fun onIncomingOffer(offer: Offer, decision: TransferSession.OfferDecision) {
                    pending = decision
                }
            },
        ).also { it.start() }
        AppLog.i("Transfer", "Ready to send and receive")
    }

    private fun close() {
        discardStaged()
        session?.close()
        session = null
        pending = null
        _state.value = TransferState.Idle
    }

    /** The user picked a file to send. */
    fun sendFile(uri: Uri) {
        scope.launch(Dispatchers.IO) {
            val source = UriFileSource.create(context.contentResolver, uri)
            if (source == null) {
                AppLog.w("Transfer", "The picked file has no readable size")
                _state.value = TransferState.Failed(TransferError.SOURCE_UNREADABLE, Direction.SENDING, null)
                return@launch
            }
            if (session?.send(source) != true) AppLog.w("Transfer", "Send ignored: another transfer is running")
        }
    }

    /** The user picked an app: pack it (base APK + all splits) and send it as one file. */
    fun sendApp(packageName: String) {
        scope.launch(Dispatchers.IO) {
            val current = session
            if (current == null || _state.value !is TransferState.Idle || _preparingApp.value) {
                AppLog.w("Transfer", "Send app ignored: not idle")
                return@launch
            }
            _preparingApp.value = true
            val result = try {
                AppBundler.stage(context, packageName)
            } finally {
                _preparingApp.value = false
            }
            when (result) {
                is StageResult.Staged -> {
                    staged = result.source
                    if (!current.send(result.source)) discardStaged()
                }
                is StageResult.Failed -> {
                    val error = if (result.error == StageError.NO_SPACE) TransferError.NO_SPACE else TransferError.SOURCE_UNREADABLE
                    _state.value = TransferState.Failed(error, Direction.SENDING, null)
                }
            }
        }
    }

    private fun discardStaged() {
        staged?.file?.delete()
        staged = null
    }

    fun acceptIncoming() {
        val decision = pending
        scope.launch(Dispatchers.IO) { decision?.accept(DownloadsSinkFactory(context)) }
    }

    fun declineIncoming() {
        val decision = pending
        scope.launch(Dispatchers.IO) { decision?.decline() }
    }

    fun cancel() {
        scope.launch(Dispatchers.IO) { session?.cancel() }
    }

    /** The user saw the result. */
    fun acknowledge() {
        session?.acknowledge()
        if (_state.value is TransferState.Completed || _state.value is TransferState.Failed) _state.value = TransferState.Idle
    }

    private fun logTransition(state: TransferState) {
        val kind = state.label()
        if (kind == lastLoggedKind) return // progress updates are not logged
        lastLoggedKind = kind
        AppLog.i("Transfer", "State: $kind")
    }
}
