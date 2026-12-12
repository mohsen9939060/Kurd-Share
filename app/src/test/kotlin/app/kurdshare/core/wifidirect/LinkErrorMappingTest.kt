package app.kurdshare.core.wifidirect

import app.kurdshare.core.pairing.LinkError
import org.junit.Assert.assertEquals
import org.junit.Test

class LinkErrorMappingTest {
    @Test
    fun everyDiscoveryErrorHasALinkError() {
        assertEquals(LinkError.BUSY, DiscoveryError.BUSY.toLinkError())
        assertEquals(LinkError.UNSUPPORTED, DiscoveryError.UNSUPPORTED.toLinkError())
        assertEquals(LinkError.PERMISSION, DiscoveryError.PERMISSION.toLinkError())
        assertEquals(LinkError.CONNECT_FAILED, DiscoveryError.FAILED.toLinkError())
        // adding a DiscoveryError without a mapping would not compile (exhaustive when), this guards the count
        assertEquals(4, DiscoveryError.entries.size)
    }
}
