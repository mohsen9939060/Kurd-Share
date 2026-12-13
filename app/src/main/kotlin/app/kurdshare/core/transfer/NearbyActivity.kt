package app.kurdshare.core.transfer

import app.kurdshare.core.pairing.LinkState

/** A one-line summary of what the phone is doing with a nearby phone. Drives the notification. */
sealed interface NearbyActivity {
    data object None : NearbyActivity
    data class Linking(val peerName: String) : NearbyActivity
    data class Connected(val peerName: String) : NearbyActivity
    data class Sending(val fileName: String, val percent: Int) : NearbyActivity
    data class Receiving(val fileName: String, val percent: Int) : NearbyActivity
    data class Incoming(val peerName: String, val fileName: String) : NearbyActivity
}

fun nearbyActivity(link: LinkState, transfer: TransferState): NearbyActivity = when (link) {
    LinkState.Idle, is LinkState.Failed -> NearbyActivity.None
    is LinkState.Connecting -> NearbyActivity.Linking(link.peerName)
    is LinkState.Securing -> NearbyActivity.Linking(link.peerName)
    is LinkState.AwaitingConfirmation -> NearbyActivity.Linking(link.peerName)
    is LinkState.WaitingForPeer -> NearbyActivity.Linking(link.peerName)
    is LinkState.Connected -> when (transfer) {
        is TransferState.Offering -> NearbyActivity.Sending(transfer.name, 0)
        is TransferState.Sending -> NearbyActivity.Sending(transfer.progress.name, percentOf(transfer.progress))
        is TransferState.Receiving -> NearbyActivity.Receiving(transfer.progress.name, percentOf(transfer.progress))
        is TransferState.IncomingOffer -> NearbyActivity.Incoming(link.peerName, transfer.offer.name)
        else -> NearbyActivity.Connected(link.peerName)
    }
}

private fun percentOf(progress: Progress): Int = (progress.fraction * 100).toInt().coerceIn(0, 100)
