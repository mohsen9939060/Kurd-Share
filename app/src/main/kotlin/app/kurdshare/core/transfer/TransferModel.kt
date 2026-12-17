package app.kurdshare.core.transfer

import java.io.InputStream
import java.io.OutputStream

enum class Direction { SENDING, RECEIVING }

/** Why a transfer did not finish. The UI maps each value to a message. */
enum class TransferError {
    DECLINED,
    BUSY,
    NO_SPACE,
    STORAGE,
    CANCELLED_BY_ME,
    CANCELLED_BY_PEER,
    VERIFY_FAILED,
    SOURCE_UNREADABLE,
    PROTOCOL,
    NETWORK,
    TIMEOUT,
}

/** What the sender announces. [name] is already cleaned by the receiver before it is shown or used. */
data class Offer(val name: String, val size: Long, val mime: String)

data class Progress(
    val name: String,
    val totalBytes: Long,
    val doneBytes: Long,
    val bytesPerSecond: Long,
) {
    val fraction: Float
        get() = if (totalBytes <= 0L) 1f else (doneBytes.toDouble() / totalBytes).toFloat().coerceIn(0f, 1f)

    /** Seconds left at the current speed, or null when unknown. */
    val etaSeconds: Long?
        get() = if (bytesPerSecond <= 0L || doneBytes >= totalBytes) null else (totalBytes - doneBytes + bytesPerSecond - 1) / bytesPerSecond
}

sealed interface TransferState {
    data object Idle : TransferState
    /** We sent an offer and wait for the other phone to answer. */
    data class Offering(val name: String, val size: Long) : TransferState
    /** The other phone offers a file and waits for OUR answer. */
    data class IncomingOffer(val offer: Offer) : TransferState
    data class Sending(val progress: Progress) : TransferState
    data class Receiving(val progress: Progress) : TransferState
    /** [savedName] is the final file name on the receiving phone (null when sending). */
    data class Completed(
        val direction: Direction,
        val name: String,
        val size: Long,
        val savedName: String?,
        /** Where the received file lives (a content/file URI as text), when the sink knows. */
        val savedUri: String? = null,
    ) : TransferState
    data class Failed(val error: TransferError, val direction: Direction?, val name: String?) : TransferState
}

/** A file to send. [open] is called once, from the sending thread. */
interface FileSource {
    val name: String
    val size: Long
    val mime: String
    fun open(): InputStream
}

/** Where a received file goes. Written to a temporary place and made visible only by [commit]. */
interface FileSink {
    fun open(): OutputStream
    /** Makes the file visible and returns its final name. */
    fun commit(): String?
    /** Throws the partial file away. Safe to call more than once. */
    fun abort()

    /** Where the committed file can be read again (a URI as text), or null when unknown. */
    fun location(): String? = null
}

sealed interface SinkResult {
    data class Ready(val sink: FileSink) : SinkResult
    data class Rejected(val reason: TransferError) : SinkResult
}

/** Creates the sink for an accepted offer, or says why it is impossible (for example not enough space). */
fun interface SinkFactory {
    fun create(offer: Offer): SinkResult
}

/** Stable names for logs and reports (class names are scrambled in release builds). Never includes file names. */
fun TransferState.label(): String = when (this) {
    TransferState.Idle -> "Idle"
    is TransferState.Offering -> "Offering"
    is TransferState.IncomingOffer -> "IncomingOffer"
    is TransferState.Sending -> "Sending"
    is TransferState.Receiving -> "Receiving"
    is TransferState.Completed -> "Completed($direction)"
    is TransferState.Failed -> "Failed($error)"
}
