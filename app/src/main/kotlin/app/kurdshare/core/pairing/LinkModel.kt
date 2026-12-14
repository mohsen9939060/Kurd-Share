package app.kurdshare.core.pairing

/** Which side of the TCP connection this phone is (the Wi-Fi Direct group owner listens, the other connects). */
enum class LinkRole { CLIENT, SERVER }

/** Why a connection attempt ended. The UI maps each value to a message. */
enum class LinkError {
    BUSY,
    UNSUPPORTED,
    PERMISSION,
    CONNECT_FAILED,
    TIMEOUT,
    NETWORK,
    PROTOCOL,
    CRYPTO,
    UNSUPPORTED_VERSION,
    REJECTED_BY_ME,
    REJECTED_BY_PEER,
    DISCONNECTED,
}

/** The whole connection life cycle, as the screen sees it. An empty [peerName] means "unknown". */
sealed interface LinkState {
    data object Idle : LinkState
    data class Connecting(val peerName: String) : LinkState
    data class Securing(val peerName: String) : LinkState
    data class AwaitingConfirmation(val peerName: String, val code: String) : LinkState
    data class WaitingForPeer(val peerName: String) : LinkState
    data class Connected(val peerName: String) : LinkState
    data class Failed(val error: LinkError) : LinkState
}

/** Stable names for logs and reports (class names are scrambled in release builds). Never includes names or codes. */
fun LinkState.label(): String = when (this) {
    LinkState.Idle -> "Idle"
    is LinkState.Connecting -> "Connecting"
    is LinkState.Securing -> "Securing"
    is LinkState.AwaitingConfirmation -> "AwaitingConfirmation"
    is LinkState.WaitingForPeer -> "WaitingForPeer"
    is LinkState.Connected -> "Connected"
    is LinkState.Failed -> "Failed($error)"
}
