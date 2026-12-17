package app.kurdshare.core.transfer

import app.kurdshare.core.pairing.ChannelMessage
import app.kurdshare.core.pairing.SecureChannel
import java.io.Closeable
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * File transfer over an already secure channel. One transfer at a time, in either direction.
 *
 * Sender:   OFFER -> (ACCEPT | DECLINE) -> DATA chunks -> DONE(sha256) -> RESULT
 * Receiver: asks the user, answers ACCEPT/DECLINE, writes DATA into a [FileSink], checks size and
 *           SHA-256 on DONE, then commits the file (or throws it away) and answers RESULT.
 * Either side may send CANCEL at any time. Pure JVM (no Android) so it is tested on a plain JDK.
 */
class TransferSession(
    private val channel: SecureChannel,
    private val listener: Listener,
    private val config: Config = Config(),
) : Closeable {

    interface Listener {
        fun onState(state: TransferState)

        /** Called when the other phone offers a file. Answer with [OfferDecision] (any thread, any time within the timeout). */
        fun onIncomingOffer(offer: Offer, decision: OfferDecision)
    }

    interface OfferDecision {
        fun accept(factory: SinkFactory)
        fun decline()
    }

    data class Config(
        val chunkSize: Int = 64 * 1024,
        val answerTimeoutMillis: Long = 60_000,
        val decisionTimeoutMillis: Long = 60_000,
        val resultTimeoutMillis: Long = 30_000,
        val stallTimeoutMillis: Long = 30_000,
        val progressIntervalMillis: Long = 150,
    )

    private class ReceiveContext(val offer: Offer, val sink: FileSink, val out: OutputStream) {
        val digest: MessageDigest = MessageDigest.getInstance("SHA-256")
        val meter = SpeedMeter()
        var received = 0L
        var lastPublishNanos = 0L
    }

    private inner class PendingDecision(val offer: Offer) : OfferDecision {
        override fun accept(factory: SinkFactory) = acceptOffer(this, factory)
        override fun decline() = declineOffer(this, DeclineReason.USER)
    }

    private val lock = Any()
    private val notifyLock = Any()
    private val inbox = LinkedBlockingQueue<ChannelMessage>()
    private val timer = ScheduledThreadPoolExecutor(1) { task -> Thread(task, "Transfer-timer").apply { isDaemon = true } }

    @Volatile private var state: TransferState = TransferState.Idle
    @Volatile private var closed = false
    @Volatile private var lastActivityNanos = System.nanoTime()
    private var pending: PendingDecision? = null
    private var receiving: ReceiveContext? = null
    private var cancelRequested = false

    val currentState: TransferState get() = state

    fun start() {
        Thread({ readLoop() }, "Transfer-reader").apply { isDaemon = true }.start()
        timer.scheduleWithFixedDelay({ checkStall() }, 500, 500, TimeUnit.MILLISECONDS)
    }

    // ---------------------------------------------------------------- public actions

    /** Starts sending [source]. Returns false if another transfer is in progress. */
    fun send(source: FileSource): Boolean {
        synchronized(lock) {
            if (closed || isBusyLocked()) return false
            cancelRequested = false
            inbox.clear()
            state = TransferState.Offering(source.name, source.size)
        }
        touch()
        publish()
        Thread({ runSend(source) }, "Transfer-sender").apply { isDaemon = true }.start()
        return true
    }

    /** Cancels the running transfer (sending or receiving). To refuse an offer use [OfferDecision.decline]. */
    fun cancel() {
        var tellPeer = false
        synchronized(lock) {
            when (val current = state) {
                is TransferState.Offering, is TransferState.Sending -> {
                    cancelRequested = true
                    inbox.offer(ChannelMessage(MessageType.CANCEL, ByteArray(0))) // wakes the sender thread
                }
                is TransferState.Receiving -> {
                    abortReceivingLocked()
                    state = TransferState.Failed(TransferError.CANCELLED_BY_ME, Direction.RECEIVING, current.progress.name)
                    tellPeer = true
                }
                else -> Unit
            }
        }
        if (tellPeer) trySend(MessageType.CANCEL)
        publish()
    }

    /** The user saw the result: back to idle. */
    fun acknowledge() {
        synchronized(lock) {
            if (state is TransferState.Completed || state is TransferState.Failed) state = TransferState.Idle
        }
        publish()
    }

    override fun close() {
        if (closed) return
        closed = true
        timer.shutdownNow()
        failBusy(TransferError.NETWORK)
        closeChannelQuietly()
    }

    // ---------------------------------------------------------------- reading

    private fun readLoop() {
        try {
            while (!closed) {
                val message = channel.receive()
                touch()
                dispatch(message)
            }
        } catch (error: Exception) {
            if (!closed) {
                closed = true
                timer.shutdownNow()
                failBusy(TransferError.NETWORK)
            }
        }
    }

    private fun dispatch(message: ChannelMessage) {
        when (message.type) {
            MessageType.OFFER -> handleOffer(message.body)
            MessageType.DATA -> handleData(message.body)
            MessageType.DONE -> handleDone(message.body)
            MessageType.CANCEL -> handleCancel()
            MessageType.ACCEPT, MessageType.DECLINE, MessageType.RESULT -> inbox.offer(message)
            else -> protocolFailure()
        }
    }

    private fun handleOffer(body: ByteArray) {
        val offer = try {
            TransferWire.decodeOffer(body)
        } catch (error: WireException) {
            protocolFailure()
            return
        }
        val safe = offer.copy(name = FileNames.sanitize(offer.name))
        val decision: PendingDecision
        synchronized(lock) {
            if (isBusyLocked()) {
                trySend(MessageType.DECLINE, byteArrayOf(DeclineReason.BUSY))
                return
            }
            decision = PendingDecision(safe)
            pending = decision
            state = TransferState.IncomingOffer(safe)
        }
        publish()
        try {
            timer.schedule({ declineOffer(decision, DeclineReason.USER) }, config.decisionTimeoutMillis, TimeUnit.MILLISECONDS)
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            // Session is closing.
        }
        listener.onIncomingOffer(safe, decision)
    }

    private fun handleData(body: ByteArray) {
        var failedWith: TransferError? = null
        synchronized(lock) {
            val ctx = receiving
            if (state !is TransferState.Receiving || ctx == null) {
                failedWith = TransferError.PROTOCOL
            } else if (ctx.received + body.size > ctx.offer.size) {
                abortReceivingLocked()
                failedWith = TransferError.PROTOCOL
            } else {
                try {
                    ctx.out.write(body)
                    ctx.digest.update(body)
                    ctx.received += body.size
                    val now = System.nanoTime()
                    if (now - ctx.lastPublishNanos >= config.progressIntervalMillis * 1_000_000L) {
                        ctx.lastPublishNanos = now
                        state = TransferState.Receiving(progressOf(ctx))
                    }
                } catch (error: IOException) {
                    abortReceivingLocked()
                    failedWith = TransferError.STORAGE
                }
            }
        }
        val error = failedWith
        if (error != null) {
            trySend(MessageType.CANCEL)
            failBusy(error)
        } else {
            publish()
        }
    }

    private fun handleDone(hash: ByteArray) {
        var ok = false
        var savedName: String? = null
        var savedUri: String? = null
        var offer: Offer? = null
        var wasReceiving = false
        synchronized(lock) {
            val ctx = receiving
            if (state is TransferState.Receiving && ctx != null) {
                wasReceiving = true
                offer = ctx.offer
                receiving = null
                try {
                    ctx.out.close()
                    val actual = ctx.digest.digest()
                    ok = ctx.received == ctx.offer.size &&
                        hash.size == TransferWire.SHA256_BYTES && MessageDigest.isEqual(actual, hash)
                    if (ok) {
                        savedName = ctx.sink.commit()
                        savedUri = ctx.sink.location()
                    } else {
                        ctx.sink.abort()
                    }
                } catch (error: IOException) {
                    ok = false
                    ctx.sink.abort()
                }
                val done = ctx.offer
                state = if (ok) {
                    TransferState.Completed(Direction.RECEIVING, done.name, done.size, savedName, savedUri)
                } else {
                    TransferState.Failed(TransferError.VERIFY_FAILED, Direction.RECEIVING, done.name)
                }
            }
        }
        if (!wasReceiving) {
            protocolFailure()
            return
        }
        trySend(MessageType.RESULT, byteArrayOf(if (ok) 1 else 0))
        publish()
    }

    private fun handleCancel() {
        synchronized(lock) {
            when (val current = state) {
                is TransferState.Receiving -> {
                    abortReceivingLocked()
                    state = TransferState.Failed(TransferError.CANCELLED_BY_PEER, Direction.RECEIVING, current.progress.name)
                }
                is TransferState.IncomingOffer -> {
                    pending = null
                    state = TransferState.Failed(TransferError.CANCELLED_BY_PEER, Direction.RECEIVING, current.offer.name)
                }
                is TransferState.Offering, is TransferState.Sending -> {
                    inbox.offer(ChannelMessage(MessageType.CANCEL, ByteArray(0))) // the sender thread ends the transfer
                }
                else -> Unit
            }
        }
        publish()
    }

    // ---------------------------------------------------------------- answering offers

    private fun acceptOffer(decision: PendingDecision, factory: SinkFactory) {
        synchronized(lock) {
            if (pending !== decision) return
            pending = null
        }
        val result = try {
            factory.create(decision.offer)
        } catch (error: Exception) {
            SinkResult.Rejected(TransferError.STORAGE)
        }
        when (result) {
            is SinkResult.Rejected -> {
                synchronized(lock) {
                    if (state is TransferState.IncomingOffer) {
                        state = TransferState.Failed(result.reason, Direction.RECEIVING, decision.offer.name)
                    }
                }
                trySend(MessageType.DECLINE, byteArrayOf(DeclineReason.fromError(result.reason)))
            }
            is SinkResult.Ready -> {
                val out = try {
                    result.sink.open()
                } catch (error: IOException) {
                    result.sink.abort()
                    synchronized(lock) {
                        if (state is TransferState.IncomingOffer) {
                            state = TransferState.Failed(TransferError.STORAGE, Direction.RECEIVING, decision.offer.name)
                        }
                    }
                    trySend(MessageType.DECLINE, byteArrayOf(DeclineReason.STORAGE))
                    publish()
                    return
                }
                var started = false
                synchronized(lock) {
                    if (state is TransferState.IncomingOffer) {
                        val ctx = ReceiveContext(decision.offer, result.sink, out)
                        receiving = ctx
                        state = TransferState.Receiving(progressOf(ctx))
                        started = true
                    }
                }
                if (!started) { // the other phone cancelled meanwhile
                    try { out.close() } catch (_: IOException) { }
                    result.sink.abort()
                } else {
                    touch()
                    trySend(MessageType.ACCEPT)
                }
            }
        }
        publish()
    }

    private fun declineOffer(decision: PendingDecision, reason: Byte) {
        synchronized(lock) {
            if (pending !== decision) return
            pending = null
            if (state is TransferState.IncomingOffer) state = TransferState.Idle
        }
        trySend(MessageType.DECLINE, byteArrayOf(reason))
        publish()
    }

    // ---------------------------------------------------------------- sending

    private fun runSend(source: FileSource) {
        val name = source.name
        val total = source.size
        try {
            channel.send(MessageType.OFFER, TransferWire.encodeOffer(Offer(name, total, source.mime)))
            val answer = inbox.poll(config.answerTimeoutMillis, TimeUnit.MILLISECONDS)
            when {
                answer == null -> { trySend(MessageType.CANCEL); failSending(TransferError.TIMEOUT, name); return }
                answer.type == MessageType.DECLINE -> {
                    failSending(DeclineReason.toError(answer.body.firstOrNull() ?: DeclineReason.USER), name)
                    return
                }
                answer.type == MessageType.CANCEL -> { endCancelled(name); return }
                answer.type != MessageType.ACCEPT -> { trySend(MessageType.CANCEL); failSending(TransferError.PROTOCOL, name); return }
            }

            val input = try {
                source.open()
            } catch (error: IOException) {
                trySend(MessageType.CANCEL)
                failSending(TransferError.SOURCE_UNREADABLE, name)
                return
            }
            val digest = MessageDigest.getInstance("SHA-256")
            val meter = SpeedMeter()
            val buffer = ByteArray(config.chunkSize)
            var sent = 0L
            var lastPublish = 0L
            setSending(Progress(name, total, 0, 0))
            try {
                while (true) {
                    val control = inbox.poll()
                    if (control != null && control.type == MessageType.CANCEL) {
                        endCancelled(name)
                        return
                    }
                    val count = try {
                        input.read(buffer)
                    } catch (error: IOException) {
                        trySend(MessageType.CANCEL)
                        failSending(TransferError.SOURCE_UNREADABLE, name)
                        return
                    }
                    if (count < 0) break
                    if (count == 0) continue
                    if (sent + count > total) { // the file grew while we were reading it
                        trySend(MessageType.CANCEL)
                        failSending(TransferError.SOURCE_UNREADABLE, name)
                        return
                    }
                    val chunk = buffer.copyOf(count)
                    channel.send(MessageType.DATA, chunk)
                    digest.update(chunk)
                    sent += count
                    touch()
                    val now = System.nanoTime()
                    if (now - lastPublish >= config.progressIntervalMillis * 1_000_000L) {
                        lastPublish = now
                        setSending(Progress(name, total, sent, meter.record(sent)))
                    }
                }
            } finally {
                try { input.close() } catch (_: IOException) { }
            }
            if (sent != total) { // the file shrank
                trySend(MessageType.CANCEL)
                failSending(TransferError.SOURCE_UNREADABLE, name)
                return
            }
            setSending(Progress(name, total, sent, meter.record(sent)))
            channel.send(MessageType.DONE, digest.digest())

            val result = inbox.poll(config.resultTimeoutMillis, TimeUnit.MILLISECONDS)
            when {
                result == null -> { trySend(MessageType.CANCEL); failSending(TransferError.TIMEOUT, name) }
                result.type == MessageType.RESULT && result.body.firstOrNull() == 1.toByte() -> {
                    synchronized(lock) {
                        if (state is TransferState.Sending) state = TransferState.Completed(Direction.SENDING, name, total, null)
                    }
                    publish()
                }
                result.type == MessageType.RESULT -> failSending(TransferError.VERIFY_FAILED, name)
                result.type == MessageType.CANCEL -> endCancelled(name)
                else -> { trySend(MessageType.CANCEL); failSending(TransferError.PROTOCOL, name) }
            }
        } catch (error: Exception) {
            failSending(TransferError.NETWORK, name)
        }
    }

    private fun endCancelled(name: String) {
        if (cancelRequested) {
            trySend(MessageType.CANCEL)
            failSending(TransferError.CANCELLED_BY_ME, name)
        } else {
            failSending(TransferError.CANCELLED_BY_PEER, name)
        }
    }

    private fun setSending(progress: Progress) {
        synchronized(lock) {
            if (state is TransferState.Offering || state is TransferState.Sending) state = TransferState.Sending(progress)
        }
        publish()
    }

    private fun failSending(error: TransferError, name: String) {
        synchronized(lock) {
            if (state is TransferState.Offering || state is TransferState.Sending) {
                state = TransferState.Failed(error, Direction.SENDING, name)
            }
        }
        publish()
    }

    // ---------------------------------------------------------------- helpers

    private fun isBusyLocked(): Boolean = when (state) {
        is TransferState.Offering, is TransferState.IncomingOffer, is TransferState.Sending, is TransferState.Receiving -> true
        else -> false
    }

    private fun progressOf(ctx: ReceiveContext) =
        Progress(ctx.offer.name, ctx.offer.size, ctx.received, ctx.meter.record(ctx.received))

    private fun abortReceivingLocked() {
        val ctx = receiving ?: return
        receiving = null
        try { ctx.out.close() } catch (_: IOException) { }
        ctx.sink.abort()
    }

    /** Ends whatever is running with [error] (and wakes the sender thread). */
    private fun failBusy(error: TransferError) {
        synchronized(lock) {
            when (val current = state) {
                is TransferState.Offering -> state = TransferState.Failed(error, Direction.SENDING, current.name)
                is TransferState.Sending -> state = TransferState.Failed(error, Direction.SENDING, current.progress.name)
                is TransferState.Receiving -> {
                    abortReceivingLocked()
                    state = TransferState.Failed(error, Direction.RECEIVING, current.progress.name)
                }
                is TransferState.IncomingOffer -> {
                    pending = null
                    state = TransferState.Failed(error, Direction.RECEIVING, current.offer.name)
                }
                else -> Unit
            }
            inbox.offer(ChannelMessage(MessageType.CANCEL, ByteArray(0)))
        }
        publish()
    }

    private fun protocolFailure() {
        trySend(MessageType.CANCEL)
        failBusy(TransferError.PROTOCOL)
    }

    private fun checkStall() {
        val current = state
        val running = current is TransferState.Sending || current is TransferState.Receiving
        if (running && System.nanoTime() - lastActivityNanos > config.stallTimeoutMillis * 1_000_000L) {
            failBusy(TransferError.TIMEOUT)
            closeChannelQuietly() // unblocks a stuck read or write
        }
    }

    private fun touch() {
        lastActivityNanos = System.nanoTime()
    }

    private fun trySend(type: Byte, body: ByteArray = ByteArray(0)) {
        try {
            channel.send(type, body)
        } catch (_: Exception) {
            // The peer may be gone already; the reader will notice.
        }
    }

    private fun closeChannelQuietly() {
        try { channel.close() } catch (_: Exception) { }
    }

    /** Always reports the latest state, so a late notification can never show an old one. */
    private fun publish() {
        synchronized(notifyLock) { listener.onState(state) }
    }
}
