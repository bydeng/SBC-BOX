package io.singbox.compose.data

import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.core.connectionRouteKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkInsightsTest {
    @Test
    fun exitIpIsMaskedForIpv4AndIpv6() {
        val v4 = ExitIpInfo("103.215.24.88", "JP", "日本", "AS4713", "NTT")
        assertEquals("103.215.24.•", v4.maskedIp)

        val v6 = ExitIpInfo("2400:4050:1234:5678::1", "JP", "日本", "", "")
        assertEquals("2400:4050:1234:5678:•", v6.maskedIp)
    }

    @Test
    fun ipLookupStateIsScopedToConnectionSession() {
        val ready = IpLookupState.Ready(ExitIpInfo("1.1.1.1", "US", "美国", "", ""), "route-a")
        assertTrue(ready.forRoute("route-a") is IpLookupState.Ready)
        assertTrue(ready.forRoute("route-b") is IpLookupState.Idle)
        assertTrue(IpLookupState.Loading("route-a").forRoute("route-b") is IpLookupState.Idle)
    }

    @Test
    fun connectionRouteKeyChangesForReconnectOfSameNode() {
        val first = VpnConnectionState(
            status = VpnStatus.CONNECTED,
            nodeName = "Node",
            startedAt = 100L,
        )
        val reconnected = first.copy(startedAt = 200L)
        assertNotEquals(
            connectionRouteKey("node-1", first),
            connectionRouteKey("node-1", reconnected),
        )
        assertFalse(
            connectionRouteKey("node-1", first) == connectionRouteKey("node-2", first),
        )
    }
}
