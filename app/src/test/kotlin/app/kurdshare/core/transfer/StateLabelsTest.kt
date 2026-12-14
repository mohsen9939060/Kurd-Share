package app.kurdshare.core.transfer

import app.kurdshare.core.pairing.LinkError
import app.kurdshare.core.pairing.LinkState
import app.kurdshare.core.pairing.label
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Labels go into logs and the copyable report: they must be stable and must never contain private data. */
class StateLabelsTest {
    @Test
    fun linkLabels() {
        assertEquals("Idle", LinkState.Idle.label())
        assertEquals("Connecting", LinkState.Connecting("Ali").label())
        assertEquals("Securing", LinkState.Securing("Ali").label())
        assertEquals("WaitingForPeer", LinkState.WaitingForPeer("Ali").label())
        assertEquals("Connected", LinkState.Connected("Ali").label())
        assertEquals("Failed(TIMEOUT)", LinkState.Failed(LinkError.TIMEOUT).label())
        val awaiting = LinkState.AwaitingConfirmation("Ali", "4821").label()
        assertEquals("AwaitingConfirmation", awaiting)
        assertFalse(awaiting.contains("Ali") || awaiting.contains("4821"))
    }

    @Test
    fun transferLabels() {
        assertEquals("Idle", TransferState.Idle.label())
        assertEquals("Offering", TransferState.Offering("secret.pdf", 5).label())
        assertEquals("IncomingOffer", TransferState.IncomingOffer(Offer("secret.pdf", 5, "")).label())
        assertEquals("Sending", TransferState.Sending(Progress("secret.pdf", 10, 5, 1)).label())
        assertEquals("Receiving", TransferState.Receiving(Progress("secret.pdf", 10, 5, 1)).label())
        assertEquals("Completed(SENDING)", TransferState.Completed(Direction.SENDING, "secret.pdf", 5, null).label())
        assertEquals("Failed(NO_SPACE)", TransferState.Failed(TransferError.NO_SPACE, Direction.RECEIVING, "secret.pdf").label())
        for (state in listOf(TransferState.Offering("secret.pdf", 5), TransferState.Sending(Progress("secret.pdf", 10, 5, 1)))) {
            assertFalse(state.label().contains("secret"))
        }
    }
}
