package io.singbox.compose.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigBuilderTest {
    @Test
    fun buildsVpnConfigWithPrivateNetworkBypass() {
        val profile = ProxyProfile(
            id = "node-1",
            name = "Test",
            type = ProxyType.SOCKS,
            host = "example.com",
            port = 1080,
            outbound = JSONObject()
                .put("type", "socks")
                .put("server", "example.com")
                .put("server_port", 1080)
                .toString(),
        )

        val config = JSONObject(ConfigBuilder.build(profile, RoutingSettings()))
        val route = config.getJSONObject("route")
        val inbound = config.getJSONArray("inbounds").getJSONObject(0)

        assertEquals("proxy", route.getString("final"))
        assertEquals("tun", inbound.getString("type"))
        assertTrue(route.getJSONArray("rules").toString().contains("\"ip_is_private\":true"))
        assertTrue(route.getJSONArray("rules").toString().contains("browserleaks.com"))
        assertTrue(config.getJSONObject("dns").has("servers"))
        assertEquals("ipv4_only", config.getJSONObject("dns").getString("strategy"))
        assertEquals(1, inbound.getJSONArray("address").length())
        assertEquals(1, inbound.getJSONArray("route_address").length())
        assertTrue(
            config.getJSONObject("experimental")
                .getJSONObject("clash_api")
                .getString("external_controller")
                .startsWith("127.0.0.1:"),
        )
    }

    @Test
    fun enablesIpv6OnlyWhenRequested() {
        val profile = ProxyProfile(
            id = "node-1",
            name = "Test",
            type = ProxyType.SOCKS,
            host = "example.com",
            port = 1080,
            outbound = "{\"type\":\"socks\",\"server\":\"example.com\",\"server_port\":1080}",
        )
        val config = JSONObject(
            ConfigBuilder.build(
                profile,
                RoutingSettings(),
                AppSettings(ipv6Enabled = true),
            ),
        )
        val inbound = config.getJSONArray("inbounds").getJSONObject(0)

        assertEquals(2, inbound.getJSONArray("address").length())
        assertEquals(2, inbound.getJSONArray("route_address").length())
        assertEquals("prefer_ipv4", config.getJSONObject("dns").getString("strategy"))
    }
}
