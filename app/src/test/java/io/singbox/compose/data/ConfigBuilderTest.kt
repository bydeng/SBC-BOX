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
        val mixedInbound = config.getJSONArray("inbounds").getJSONObject(1)

        assertEquals("proxy", route.getString("final"))
        assertEquals("tun", inbound.getString("type"))
        assertEquals("mixed", mixedInbound.getString("type"))
        assertEquals("127.0.0.1", mixedInbound.getString("listen"))
        assertEquals(2080, mixedInbound.getInt("listen_port"))
        assertTrue(route.getJSONArray("rules").toString().contains("\"ip_is_private\":true"))
        assertTrue(route.getJSONArray("rules").toString().contains("browserleaks.com"))
        assertTrue(route.getJSONArray("rules").toString().contains("api.github.com"))
        assertTrue(route.getJSONArray("rules").toString().contains("gvt1.com"))
        assertTrue(route.getJSONArray("rules").toString().contains("dl.google.com"))
        assertTrue(route.getJSONArray("rules").toString().contains("googleapis.com"))
        val routeRulesText = route.getJSONArray("rules").toString()
        val bilibiliRouteIndex = routeRulesText.indexOf("bilibili.com")
        val quicBlockIndex = routeRulesText.indexOf("\"protocol\":\"quic\"")
        val chinaDomainRuleIndex = routeRulesText.indexOf("\"rule_set\":\"cn-domain\"")
        assertTrue(bilibiliRouteIndex in 0 until quicBlockIndex)
        assertTrue(chinaDomainRuleIndex in 0 until quicBlockIndex)
        assertTrue(config.getJSONObject("dns").has("servers"))
        val dnsRules = config.getJSONObject("dns").getJSONArray("rules")
        val forcedDnsRule = (0 until dnsRules.length())
            .map { dnsRules.getJSONObject(it) }
            .first { it.toString().contains("browserleaks.com") }
        assertEquals("dns-remote", forcedDnsRule.getString("server"))
        val googlePlayDnsRule = (0 until dnsRules.length())
            .map { dnsRules.getJSONObject(it) }
            .first { it.toString().contains("gvt1.com") }
        assertEquals("dns-remote", googlePlayDnsRule.getString("server"))
        val forcedDnsIndex = dnsRules.toString().indexOf("browserleaks.com")
        val chinaDnsIndex = dnsRules.toString().indexOf("\"rule_set\":\"cn-domain\"")
        assertTrue(forcedDnsIndex in 0 until chinaDnsIndex)
        assertTrue(dnsRules.toString().indexOf("gvt1.com") in 0 until chinaDnsIndex)
        val bilibiliDnsRule = (0 until dnsRules.length())
            .map { dnsRules.getJSONObject(it) }
            .first { it.toString().contains("bilibili.com") }
        assertEquals("dns-direct", bilibiliDnsRule.getString("server"))
        assertTrue(dnsRules.toString().indexOf("bilibili.com") in 0 until chinaDnsIndex)
        assertEquals("ipv4_only", config.getJSONObject("dns").getString("strategy"))
        assertEquals(1, inbound.getJSONArray("address").length())
        assertEquals(1, inbound.getJSONArray("route_address").length())
        assertEquals("0.0.0.0/0", inbound.getJSONArray("route_address").getString(0))
        assertTrue(
            inbound.getJSONArray("route_exclude_address").toString().contains("192.168.0.0/16"),
        )
        assertTrue(!inbound.getJSONArray("route_address").toString().contains("2000::/3"))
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
        assertEquals(3, inbound.getJSONArray("route_address").length())
        assertTrue(inbound.getJSONArray("route_address").toString().contains("2000::/3"))
        assertEquals("prefer_ipv4", config.getJSONObject("dns").getString("strategy"))
    }

    @Test
    fun enablesLanAccessOnlyWhenRequested() {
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
                AppSettings(allowLan = true, proxyPort = 7890),
            ),
        )
        val mixedInbound = config.getJSONArray("inbounds").getJSONObject(1)

        assertEquals("0.0.0.0", mixedInbound.getString("listen"))
        assertEquals(7890, mixedInbound.getInt("listen_port"))
    }
}
