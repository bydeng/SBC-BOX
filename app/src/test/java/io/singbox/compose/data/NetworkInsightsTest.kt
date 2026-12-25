package io.singbox.compose.data

import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.core.connectionRouteKey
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
    fun ipLookupStateIsScopedToConnectionSession() {
        val ready = IpLookupState.Ready(ExitIpInfo("1.1.1.1", "US", "美国", "", ""), "route-a")
        assertTrue(ready.forRoute("route-a") is IpLookupState.Ready)
        assertTrue(ready.forRoute("route-b") is IpLookupState.Idle)
        assertTrue(IpLookupState.Loading("route-a").forRoute("route-b") is IpLookupState.Idle)
    }

    @Test
    fun exitIpCountryNameUsesChineseNames() {
        assertEquals("美国", exitIpCountryName("US"))
        assertEquals("日本", exitIpCountryName("JP"))
        assertEquals("香港", exitIpCountryName("HK"))
        assertEquals("法罗群岛", exitIpCountryName("FO"))
        assertEquals("未知地区", exitIpCountryName(""))
        assertEquals("Unknown", exitIpCountryName("??", "Unknown"))
    }

    @Test
    fun parsesIpWhoIsResponseWithChineseCountryName() {
        val info = parseIpWhoIsResponse(
            JSONObject(
                """
                {"success":true,"ip":"101.32.208.1","country":"Hong Kong","country_code":"HK",
                 "connection":{"asn":132203,"isp":"Tencent Cloud","org":"Tencent"}}
                """.trimIndent(),
            ),
        )

        assertEquals("101.32.208.1", info.ip)
        assertEquals("HK", info.countryCode)
        assertEquals("香港", info.countryName)
        assertEquals("AS132203", info.asn)
        assertEquals("Tencent Cloud", info.isp)
    }

    @Test
    fun parsesIpInfoIoResponseAsFallback() {
        val info = parseIpInfoIoResponse(
            JSONObject("""{"ip":"101.32.208.1","country":"US","org":"AS906 DMIT Cloud Services"}"""),
        )

        assertEquals("美国", info.countryName)
        assertEquals("AS906", info.asn)
        assertEquals("DMIT Cloud Services", info.isp)
    }

    @Test
    fun parsesGeoJsResponseAsFallback() {
        val info = parseGeoJsResponse(
            JSONObject(
                """
                {"ip":"2400:4050::1","country_code":"JP","asn":25820,
                 "organization":"AS25820 IT7 Networks Inc","organization_name":"IT7 Networks Inc"}
                """.trimIndent(),
            ),
        )

        assertEquals("日本", info.countryName)
        assertEquals("AS25820", info.asn)
        assertEquals("IT7 Networks Inc", info.isp)
    }

    @Test
    fun rejectsFailedIpWhoIsResponseSoFallbackCanRun() {
        val result = runCatching {
            parseIpWhoIsResponse(
                JSONObject("""{"success":false,"message":"Too many requests"}"""),
            )
        }
        assertTrue(result.exceptionOrNull() is NetworkConnectionException)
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
