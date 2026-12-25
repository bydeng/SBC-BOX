package io.singbox.compose.data

import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.core.connectionRouteKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
    fun unlockCatalogHasThirteenUniqueServices() {
        assertEquals(13, NetworkInsights.services.size)
        assertEquals(13, NetworkInsights.services.map { it.key }.distinct().size)
    }

    @Test
    fun unlockProbeDistinguishesLockedUnlockedAndFailures() = runBlocking {
        val service = UnlockServiceSpec(
            key = "demo",
            url = "https://demo.example.test/",
            lockedMarkers = listOf("not available in your country"),
        )
        val locked = UnlockProbe.probe(
            service,
            FakeNetworkClient { "Not available in your country" },
        )
        val unlocked = UnlockProbe.probe(
            service,
            FakeNetworkClient { "<html>welcome</html>" },
        )
        val empty = UnlockProbe.probe(
            service,
            FakeNetworkClient { "" },
        )
        val failed = UnlockProbe.probe(
            service,
            FakeNetworkClient { throw NetworkConnectionException("connection refused") },
        )
        val timedOut = UnlockProbe.probe(
            service,
            FakeNetworkClient {
                delay(1_000)
                "<html>late</html>"
            },
            timeoutMs = 30,
        )

        assertEquals(UnlockStatus.LOCKED, locked.status)
        assertEquals(UnlockStatus.UNLOCKED, unlocked.status)
        assertEquals(UnlockStatus.ERROR, empty.status)
        assertEquals(UnlockStatus.ERROR, failed.status)
        assertEquals("connection refused", failed.error)
        assertEquals(UnlockStatus.ERROR, timedOut.status)
        assertEquals("测试超时", timedOut.error)
        val state = UnlockState(results = listOf(locked, unlocked, failed, empty))
        assertEquals(1, state.unlockedCount)
        assertEquals(1, state.lockedCount)
        assertEquals(2, state.failedCount)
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

    private class FakeNetworkClient(
        private val prefix: suspend () -> String,
    ) : NetworkClient {
        override suspend fun getBytes(request: HttpRequestSpec): ByteArray =
            prefix().toByteArray()

        override suspend fun getText(request: HttpRequestSpec): String = prefix()

        override suspend fun getJson(request: HttpRequestSpec): JSONObject =
            JSONObject(getText(request))

        override suspend fun readPrefix(
            request: HttpRequestSpec,
            maxBytes: Int,
        ): ByteArray = prefix().toByteArray()

        override suspend fun download(
            request: HttpRequestSpec,
            temporaryFile: java.io.File,
            targetFile: java.io.File,
            onProgress: suspend (Int?) -> Unit,
        ): java.io.File = throw UnsupportedOperationException()
    }
}
