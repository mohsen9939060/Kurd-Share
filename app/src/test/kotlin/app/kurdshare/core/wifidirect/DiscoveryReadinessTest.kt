package app.kurdshare.core.wifidirect

import org.junit.Assert.assertEquals
import org.junit.Test

class DiscoveryReadinessTest {
    private fun eval(
        supported: Boolean = true,
        granted: Boolean = true,
        locationRequired: Boolean = false,
        locationOn: Boolean = true,
        p2p: Boolean? = true,
    ) = DiscoveryReadiness.evaluate(supported, granted, locationRequired, locationOn, p2p)

    @Test
    fun readyWhenEverythingIsFine() {
        assertEquals(Readiness.READY, eval())
        assertEquals(Readiness.READY, eval(locationRequired = true, locationOn = true))
    }

    @Test
    fun unsupportedWinsOverEverything() {
        assertEquals(Readiness.UNSUPPORTED, eval(supported = false, granted = false, p2p = false))
    }

    @Test
    fun permissionComesBeforeLocationAndWifi() {
        assertEquals(Readiness.NEEDS_PERMISSION, eval(granted = false, locationRequired = true, locationOn = false, p2p = false))
    }

    @Test
    fun locationOnlyMattersWhenRequired() {
        assertEquals(Readiness.NEEDS_LOCATION, eval(locationRequired = true, locationOn = false))
        assertEquals(Readiness.READY, eval(locationRequired = false, locationOn = false))
    }

    @Test
    fun wifiStates() {
        assertEquals(Readiness.WIFI_OFF, eval(p2p = false))
        assertEquals(Readiness.CHECKING, eval(p2p = null))
    }
}
