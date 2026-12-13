package app.kurdshare.core.transfer

import app.kurdshare.core.pairing.LinkError
import app.kurdshare.core.pairing.LinkState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyActivityTest {
    private val idle = TransferState.Idle

    @Test
    fun nothingGoingOnMeansNoNotification() {
        assertEquals(NearbyActivity.None, nearbyActivity(LinkState.Idle, idle))
        assertEquals(NearbyActivity.None, nearbyActivity(LinkState.Failed(LinkError.TIMEOUT), idle))
        // a leftover transfer state without a link must not keep the service alive
        assertEquals(NearbyActivity.None, nearbyActivity(LinkState.Idle, TransferState.Failed(TransferError.NETWORK, null, null)))
    }

    @Test
    fun settingUpTheLink() {
        for (state in listOf(
            LinkState.Connecting("Ali"), LinkState.Securing("Ali"),
            LinkState.AwaitingConfirmation("Ali", "1234"), LinkState.WaitingForPeer("Ali"),
        )) {
            assertEquals(NearbyActivity.Linking("Ali"), nearbyActivity(state, idle))
        }
    }

    @Test
    fun connectedWithoutATransfer() {
        assertEquals(NearbyActivity.Connected("Ali"), nearbyActivity(LinkState.Connected("Ali"), idle))
        val done = TransferState.Completed(Direction.SENDING, "a.txt", 5, null)
        assertEquals(NearbyActivity.Connected("Ali"), nearbyActivity(LinkState.Connected("Ali"), done))
    }

    @Test
    fun transfersShowTheirPercent() {
        val connected = LinkState.Connected("Ali")
        assertEquals(NearbyActivity.Sending("a.txt", 0), nearbyActivity(connected, TransferState.Offering("a.txt", 10)))
        assertEquals(
            NearbyActivity.Sending("a.txt", 25),
            nearbyActivity(connected, TransferState.Sending(Progress("a.txt", 1000, 250, 10))),
        )
        assertEquals(
            NearbyActivity.Receiving("b.txt", 100),
            nearbyActivity(connected, TransferState.Receiving(Progress("b.txt", 1000, 1000, 10))),
        )
        assertEquals(
            NearbyActivity.Receiving("empty.txt", 100),
            nearbyActivity(connected, TransferState.Receiving(Progress("empty.txt", 0, 0, 0))),
        )
        assertEquals(
            NearbyActivity.Incoming("Ali", "c.txt"),
            nearbyActivity(connected, TransferState.IncomingOffer(Offer("c.txt", 5, ""))),
        )
    }
}

class StorageSpaceTest {
    private val mb = 1024L * 1024

    @Test
    fun keepsAReserveFree() {
        assertTrue(StorageSpace.hasEnough(freeBytes = 200 * mb, neededBytes = 100 * mb))
        assertTrue(StorageSpace.hasEnough(freeBytes = 150 * mb, neededBytes = 100 * mb)) // exactly the reserve left
        assertFalse(StorageSpace.hasEnough(freeBytes = 149 * mb, neededBytes = 100 * mb))
    }

    @Test
    fun edgeCases() {
        assertFalse(StorageSpace.hasEnough(freeBytes = 10 * mb, neededBytes = 0))      // below the reserve: refuse everything
        assertTrue(StorageSpace.hasEnough(freeBytes = 51 * mb, neededBytes = 0))
        assertFalse(StorageSpace.hasEnough(freeBytes = Long.MAX_VALUE, neededBytes = -1))
        assertTrue(StorageSpace.hasEnough(freeBytes = Long.MAX_VALUE, neededBytes = Long.MAX_VALUE - StorageSpace.DEFAULT_RESERVE_BYTES))
        assertFalse(StorageSpace.hasEnough(freeBytes = 1000, neededBytes = 10, reserveBytes = 995))
    }
}
