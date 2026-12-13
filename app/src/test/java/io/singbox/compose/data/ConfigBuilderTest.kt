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
        assertTrue(config.getJSONObject("dns").has("servers"))
        assertTrue(
            config.getJSONObject("experimental")
                .getJSONObject("clash_api")
                .getString("external_controller")
                .startsWith("127.0.0.1:"),
        )
    }
}
