package io.singbox.compose.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        assertEquals("hijack", inbound.getString("dns_mode"))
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
        assertEquals(2, inbound.getJSONArray("address").length())
        assertEquals(2, inbound.getJSONArray("route_address").length())
        assertEquals("0.0.0.0/0", inbound.getJSONArray("route_address").getString(0))
        assertEquals("::/0", inbound.getJSONArray("route_address").getString(1))
        assertTrue(
            inbound.getJSONArray("route_exclude_address").toString().contains("192.168.0.0/16"),
        )
        val routeRules = route.getJSONArray("rules")
        val ipv6Reject = (0 until routeRules.length())
            .map { routeRules.getJSONObject(it) }
            .firstOrNull { it.optInt("ip_version") == 6 }
        assertNotNull(ipv6Reject)
        assertEquals("reject", ipv6Reject?.getString("action"))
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
        assertTrue(inbound.getJSONArray("route_address").toString().contains("::/0"))
        val routeRules = config.getJSONObject("route").getJSONArray("rules")
        assertTrue(
            (0 until routeRules.length())
                .map { routeRules.getJSONObject(it) }
                .none { it.optInt("ip_version") == 6 },
        )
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

    @Test
    fun validatesDnsAddressesBeforeSaving() {
        assertNotNull(ConfigBuilder.dnsValidationError("ftp://dns.example"))
        assertNotNull(ConfigBuilder.dnsValidationError("https://"))
        assertNull(ConfigBuilder.dnsValidationError("local"))
        assertNull(ConfigBuilder.dnsValidationError("https://1.1.1.1/dns-query"))
        assertNull(ConfigBuilder.dnsValidationError("udp://223.5.5.5:53"))
    }

    @Test
    fun pinsDefaultRemoteRuleSetsToAnImmutableCommit() {
        val profile = ProxyProfile(
            id = "node-1",
            name = "Test",
            type = ProxyType.SOCKS,
            host = "example.com",
            port = 1080,
            outbound = """{"type":"socks","server":"example.com","server_port":1080}""",
        )
        val config = JSONObject(ConfigBuilder.build(profile, RoutingSettings()))
        val ruleSets = config.getJSONObject("route").getJSONArray("rule_set")
        val urls = (0 until ruleSets.length()).map {
            ruleSets.getJSONObject(it).getString("url")
        }

        assertEquals(3, urls.size)
        assertTrue(urls.all { RuleSources.META_RULES_COMMIT in it })
        assertFalse(urls.any { "/sing/" in it })
    }

    @Test
    fun directModeDoesNotDetourDnsThroughProxyOutbound() {
        val profile = ProxyProfile(
            id = "node-1",
            name = "Test",
            type = ProxyType.SOCKS,
            host = "example.com",
            port = 1080,
            outbound = """{"type":"socks","server":"example.com","server_port":1080}""",
        )
        val config = JSONObject(
            ConfigBuilder.build(
                profile,
                RoutingSettings(mode = RoutingMode.DIRECT),
            ),
        )
        val remoteDns = config.getJSONObject("dns")
            .getJSONArray("servers")
            .let { servers ->
                (0 until servers.length())
                    .map { servers.getJSONObject(it) }
                    .first { it.getString("tag") == "dns-remote" }
            }

        assertEquals("direct", config.getJSONObject("route").getString("final"))
        assertEquals("direct", remoteDns.getString("detour"))
    }

    @Test
    fun disablingLanBypassAlsoStopsForcingLocalDomainsToLocalDns() {
        val profile = ProxyProfile(
            id = "node-1",
            name = "Test",
            type = ProxyType.SOCKS,
            host = "example.com",
            port = 1080,
            outbound = """{"type":"socks","server":"example.com","server_port":1080}""",
        )
        val config = JSONObject(
            ConfigBuilder.build(
                profile,
                RoutingSettings(bypassLan = false),
            ),
        )
        val dnsRules = config.getJSONObject("dns").getJSONArray("rules")

        assertTrue(
            (0 until dnsRules.length())
                .map { dnsRules.getJSONObject(it) }
                .none { it.optString("server") == "dns-local" },
        )
    }

    @Test
    fun anUnsupportedUnselectedNodeDoesNotBreakTheSelectedConnection() {
        val selected = ProxyProfile(
            id = "good",
            name = "Good",
            type = ProxyType.SOCKS,
            host = "example.com",
            port = 1080,
            outbound = """{"type":"socks","server":"example.com","server_port":1080}""",
        )
        val obsolete = ProxyProfile(
            id = "obsolete",
            name = "Obsolete",
            type = ProxyType.WIREGUARD,
            host = "example.com",
            port = 51820,
            outbound = """{"type":"wireguard","server":"example.com","server_port":51820}""",
        )
        val config = JSONObject(
            ConfigBuilder.build(
                selected,
                RoutingSettings(),
                profiles = listOf(selected, obsolete),
            ),
        )
        val outbounds = config.getJSONArray("outbounds")
        val tags = (0 until outbounds.length()).map { outbounds.getJSONObject(it).getString("tag") }

        assertTrue("proxy" in tags)
        assertFalse("node-obsolete" in tags)
    }
}
