package app.kurdshare.core.wifidirect

import org.junit.Assert.assertEquals
import org.junit.Test

class PeerMapperTest {
    @Test
    fun statusCodesMatchTheAndroidConstants() {
        // CONNECTED=0, INVITED=1, FAILED=2, AVAILABLE=3, UNAVAILABLE=4 (documented WifiP2pDevice values)
        assertEquals(PeerStatus.CONNECTED, PeerStatus.fromCode(0))
        assertEquals(PeerStatus.INVITED, PeerStatus.fromCode(1))
        assertEquals(PeerStatus.FAILED, PeerStatus.fromCode(2))
        assertEquals(PeerStatus.AVAILABLE, PeerStatus.fromCode(3))
        assertEquals(PeerStatus.UNAVAILABLE, PeerStatus.fromCode(4))
        assertEquals(PeerStatus.UNAVAILABLE, PeerStatus.fromCode(99))
    }

    @Test
    fun errorCodesMatchTheAndroidConstants() {
        // ERROR=0, P2P_UNSUPPORTED=1, BUSY=2 (documented WifiP2pManager values)
        assertEquals(DiscoveryError.FAILED, DiscoveryError.fromCode(0))
        assertEquals(DiscoveryError.UNSUPPORTED, DiscoveryError.fromCode(1))
        assertEquals(DiscoveryError.BUSY, DiscoveryError.fromCode(2))
        assertEquals(DiscoveryError.FAILED, DiscoveryError.fromCode(3))
    }

    @Test
    fun dropsEntriesWithoutAddressAndTrimsNames() {
        val result = PeerMapper.map(
            listOf(
                RawPeer("  Phone A ", " aa:bb ", 3),
                RawPeer("No address", null, 3),
                RawPeer("Blank address", "   ", 3),
                RawPeer(null, "cc:dd", 3),
            ),
        )
        assertEquals(listOf(PeerDevice("", "cc:dd", PeerStatus.AVAILABLE), PeerDevice("Phone A", "aa:bb", PeerStatus.AVAILABLE)), result)
    }

    @Test
    fun removesDuplicateAddresses() {
        val result = PeerMapper.map(listOf(RawPeer("One", "aa", 3), RawPeer("Same device", "aa", 3)))
        assertEquals(1, result.size)
        assertEquals("One", result[0].name)
    }

    @Test
    fun availableFirstThenByNameIgnoringCase() {
        val result = PeerMapper.map(
            listOf(
                RawPeer("zeta", "1", 3),
                RawPeer("Alpha", "2", 4),
                RawPeer("beta", "3", 3),
                RawPeer("Gamma", "4", 0),
                RawPeer("Delta", "5", 2),
            ),
        )
        assertEquals(listOf("beta", "zeta", "Gamma", "Alpha", "Delta"), result.map { it.name })
    }

    @Test
    fun emptyInputGivesEmptyList() {
        assertEquals(emptyList<PeerDevice>(), PeerMapper.map(emptyList()))
    }
}
