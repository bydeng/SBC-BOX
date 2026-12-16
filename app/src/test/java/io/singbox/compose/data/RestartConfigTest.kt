package io.singbox.compose.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RestartConfigTest {
    @Test
    fun rebuildsConfigForDnsAndNetworkSettings() {
        val cases = listOf(
            AppSettings(
                directDns = "local",
                remoteDns = "local",
            ),
            AppSettings(
                directDns = "223.5.5.5",
                remoteDns = "8.8.8.8",
            ),
            AppSettings(
                directDns = "https://dns.alidns.com/dns-query",
                remoteDns = "https://dns.google/dns-query",
            ),
            AppSettings(directDns = "tcp://223.5.5.5:53", remoteDns = "tls://8.8.8.8:853"),
            AppSettings(ipv6Enabled = true),
            AppSettings(tunImplementation = TunImplementation.SYSTEM),
            AppSettings(tunImplementation = TunImplementation.MIXED),
            AppSettings(runtimeMode = RuntimeMode.PROXY),
            AppSettings(allowLan = true, proxyPort = 7890),
            AppSettings(
                appProxyMode = AppProxyMode.INCLUDE,
                appPackages = setOf("com.example.browser"),
            ),
        )

        cases.forEach { settings ->
            val config = JSONObject(ConfigBuilder.build(profile(), RoutingSettings(), settings))
            assertNotNull(config.getJSONObject("dns"))
            assertNotNull(config.getJSONArray("inbounds"))
            assertNotNull(config.getJSONObject("route"))
        }

        val domainDns = JSONObject(
            ConfigBuilder.build(
                profile(),
                RoutingSettings(),
                AppSettings(
                    directDns = "https://dns.alidns.com/dns-query",
                    remoteDns = "https://dns.google/dns-query",
                ),
            ),
        )
        assertEquals("dns-bootstrap", dnsServer(domainDns, "dns-direct").getString("domain_resolver"))
        assertEquals("dns-bootstrap", dnsServer(domainDns, "dns-remote").getString("domain_resolver"))
        assertEquals("223.5.5.5", dnsServer(domainDns, "dns-bootstrap").getString("server"))

        val proxyOnly = JSONObject(
            ConfigBuilder.build(
                profile(),
                RoutingSettings(),
                AppSettings(runtimeMode = RuntimeMode.PROXY),
            ),
        )
        assertEquals(
            listOf("mixed"),
            (0 until proxyOnly.getJSONArray("inbounds").length()).map {
                proxyOnly.getJSONArray("inbounds").getJSONObject(it).getString("type")
            },
        )
        assertFalse(proxyOnly.getJSONObject("dns").getJSONArray("servers").toString().contains("dns-fake"))
    }

    @Test
    fun rebuildsConfigForRoutingPortAndCustomRuleChanges() {
        val customRule = CustomRouteRule(
            id = "restart-test",
            name = "Restart Test",
            sourceUrl = "https://example.com/rule.srs",
            localPath = "/tmp/restart-test.srs",
            format = RuleSetFormat.BINARY,
            enabled = true,
        )
        val cases = listOf(
            RoutingSettings(mode = RoutingMode.GLOBAL),
            RoutingSettings(mode = RoutingMode.DIRECT),
            RoutingSettings(
                mode = RoutingMode.RULES,
                bypassLan = false,
                blockQuic = false,
                blockAds = false,
                googlePlay = false,
                chinaDomains = false,
                chinaIp = false,
            ),
        )

        cases.forEach { routing ->
            val config = JSONObject(
                ConfigBuilder.build(
                    profile(),
                    routing,
                    AppSettings(),
                    customRules = listOf(customRule),
                ),
            )
            assertTrue(config.getJSONObject("route").has("rules"))
        }

        val rulesConfig = JSONObject(
            ConfigBuilder.build(
                profile(),
                RoutingSettings(mode = RoutingMode.RULES),
                AppSettings(),
                customRules = listOf(customRule),
            ),
        )
        assertTrue(
            rulesConfig.getJSONObject("route").getJSONArray("rule_set").toString()
                .contains("custom-restarttest"),
        )
        assertEquals(
            "direct",
            JSONObject(
                ConfigBuilder.build(
                    profile(),
                    RoutingSettings(mode = RoutingMode.DIRECT),
                ),
            ).getJSONObject("route").getString("final"),
        )
    }

    private fun profile() = ProxyProfile(
        id = "restart-node",
        name = "Restart Node",
        type = ProxyType.SOCKS,
        host = "example.com",
        port = 1080,
        outbound = """{"type":"socks","server":"example.com","server_port":1080}""",
    )

    private fun dnsServer(config: JSONObject, tag: String): JSONObject =
        config.getJSONObject("dns")
            .getJSONArray("servers")
            .let { servers ->
                (0 until servers.length())
                    .map { servers.getJSONObject(it) }
                    .first { it.getString("tag") == tag }
            }
}
