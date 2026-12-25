package io.singbox.compose.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigBuilderTest {
    @Test
    fun buildsVpnConfigWithMigratedDnsAndAppRouting() {
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(),
                customRules = listOf(builtInBilibiliRule()),
            ),
        )
        val route = config.getJSONObject("route")
        val routeRules = route.getJSONArray("rules").objects()
        val inbound = config.getJSONArray("inbounds").getJSONObject(0)
        val mixedInbound = config.getJSONArray("inbounds").getJSONObject(1)

        assertEquals("proxy", route.getString("final"))
        assertEquals("dns-direct", route.getString("default_domain_resolver"))
        assertEquals("rule-download", route.getString("default_http_client"))
        assertEquals(
            "dns-bootstrap",
            config.getJSONArray("outbounds").objects()
                .first { it.getString("tag") == "proxy" }
                .getString("domain_resolver"),
        )
        assertEquals(
            "dns-direct",
            config.getJSONArray("outbounds").objects()
                .first { it.getString("tag") == "direct" }
                .getString("domain_resolver"),
        )
        val httpClients = config.getJSONArray("http_clients").objects()
        assertEquals(1, httpClients.size)
        assertEquals("rule-download", httpClients.single().getString("tag"))
        assertEquals("proxy", httpClients.single().getString("detour"))
        assertEquals("tun", inbound.getString("type"))
        assertEquals("hijack", inbound.getString("dns_mode"))
        val includedPackages = inbound.getJSONArray("include_package").strings()
        assertTrue("com.android.chrome" in includedPackages)
        assertTrue("com.google.android.gsf" in includedPackages)
        assertTrue("com.google.android.gms" in includedPackages)
        assertTrue("com.android.vending" in includedPackages)
        assertFalse(inbound.has("exclude_package"))
        assertEquals("mixed", mixedInbound.getString("type"))
        assertEquals("127.0.0.1", mixedInbound.getString("listen"))
        assertEquals(2080, mixedInbound.getInt("listen_port"))

        val routeText = routeRules.joinToString()
        assertTrue(routeText.contains("\"ip_is_private\":true"))
        assertFalse(routeText.contains("browserleaks.com"))
        assertTrue(routeText.contains("gvt1.com"))
        assertTrue(routeText.contains("8.218.1.244/32"))

        val bilibiliIndex = routeRules.indexOfFirst {
            it.optString("rule_set") == "custom-builtinbilibili" &&
                it.optString("outbound") == "direct"
        }
        val chinaDomainIndex = routeRules.indexOfFirst { it.optString("rule_set") == "cn-domain" && it.optString("outbound") == "direct" }
        val blockIndex = routeRules.indexOfFirst {
            it.optString("action") == "reject" && it.optBoolean("no_drop")
        }
        val quicBlockConditions = routeRules[blockIndex].getJSONArray("rules").objects()
        assertEquals("and", routeRules[blockIndex].getString("mode"))
        assertTrue(quicBlockConditions.any { it.optString("rule_set") == "youtube" })
        assertTrue(
            quicBlockConditions.any {
                it.optJSONArray("protocol")?.strings() == listOf("quic")
            },
        )
        assertTrue(quicBlockConditions.none { it.optJSONArray("protocol")?.strings()?.contains("stun") == true })
        assertTrue(quicBlockConditions.none { it.has("port") })
        val foreignProxyIndex = routeRules.indexOfFirst {
            it.optString("rule_set") == "dns-not-cn" && it.optString("outbound") == "proxy"
        }
        val googlePlayIndex = routeRules.indexOfFirst {
            it.optJSONArray("domain_suffix")?.strings()?.contains("gvt1.com") == true &&
                it.optString("outbound") == "proxy"
        }
        val privateIndex = routeRules.indexOfFirst { it.optBoolean("ip_is_private") }
        val privateDomainIndex = routeRules.indexOfFirst {
            it.optString("rule_set") == "dns-private" && it.optString("outbound") == "direct"
        }
        val chinaIpIndex = routeRules.indexOfFirst {
            it.optString("rule_set") == "cn-ip" && it.optString("outbound") == "direct"
        }
        val microsoftCnIndex = routeRules.indexOfFirst {
            it.optString("rule_set") == "dns-ms-cn" && it.optString("outbound") == "direct"
        }
        assertTrue(privateIndex in 0 until blockIndex)
        assertTrue(blockIndex in 0 until bilibiliIndex)
        assertTrue(bilibiliIndex < chinaDomainIndex)
        assertTrue(privateDomainIndex in 0 until blockIndex)
        assertTrue(microsoftCnIndex in 0 until blockIndex)
        assertTrue(blockIndex in 0 until googlePlayIndex)
        assertTrue(blockIndex in 0 until foreignProxyIndex)
        val lastRuleIndex = routeRules.lastIndex
        assertEquals("cn-ip", routeRules[lastRuleIndex].getString("rule_set"))
        assertEquals("direct", routeRules[lastRuleIndex].getString("outbound"))
        assertEquals("cn-domain", routeRules[lastRuleIndex - 1].getString("rule_set"))
        assertEquals("direct", routeRules[lastRuleIndex - 1].getString("outbound"))
        assertEquals("dns-not-cn", routeRules[lastRuleIndex - 2].getString("rule_set"))
        assertEquals("proxy", routeRules[lastRuleIndex - 2].getString("outbound"))
        assertEquals("proxy", route.getString("final"))
        assertTrue(chinaDomainIndex > blockIndex)
        assertTrue(chinaIpIndex > chinaDomainIndex)
        val adsRule = routeRules.first { it.optString("rule_set") == "ads" }
        assertEquals("reject", adsRule.getString("action"))
        val adsIndex = routeRules.indexOf(adsRule)
        assertTrue(adsIndex in 0 until privateIndex)
        assertTrue(adsIndex < bilibiliIndex)
        assertTrue(adsIndex < googlePlayIndex)
        assertTrue(adsIndex < foreignProxyIndex)
        assertTrue(adsIndex < chinaDomainIndex)
        assertTrue(
            config.getJSONArray("outbounds").objects()
                .none { it.getString("tag") == "block" },
        )
        assertTrue(
            routeRules.any {
                it.optJSONArray("inbound")?.optString(0) == "mixed-in" &&
                    it.optString("action") == "resolve"
            },
        )

        val dns = config.getJSONObject("dns")
        val dnsRules = dns.getJSONArray("rules").objects()
        assertEquals("dns-remote", dns.getString("final"))
        assertEquals("ipv4_only", dns.getString("strategy"))
        assertEquals(8192, dns.getInt("cache_capacity"))
        assertTrue(dns.getJSONObject("optimistic").getBoolean("enabled"))
        assertTrue(dns.getBoolean("reverse_mapping"))

        val directServer = dnsServer(config, "dns-direct")
        val remoteServer = dnsServer(config, "dns-remote")
        val fakeServer = dnsServer(config, "dns-fake")
        val localServer = dnsServer(config, "dns-local")
        assertEquals("223.5.5.5", directServer.getString("server"))
        assertFalse(directServer.has("detour"))
        assertEquals("8.8.8.8", remoteServer.getString("server"))
        assertEquals("proxy", remoteServer.getString("detour"))
        assertEquals("198.19.0.0/16", fakeServer.getString("inet4_range"))
        assertFalse(localServer.has("prefer_go"))
        assertFalse(localServer.has("detour"))
        assertTrue(dnsRules.all { it.optString("action").isNotBlank() })
        assertTrue(
            dnsRules.filter { it.optString("action") == "route" }
                .all { it.optString("server").isNotBlank() },
        )

        val queryReject = dnsRules.first()
        assertEquals("reject", queryReject.getString("action"))
        assertEquals(listOf("HTTPS", "SVCB"), queryReject.getJSONArray("query_type").strings())

        val forcedDnsIndex = dnsRules.indexOfFirst { it.toString().contains("browserleaks.com") }
        val directSetsIndex = dnsRules.indexOfFirst {
            it.optJSONArray("rule_set")?.strings()?.contains("dns-fake-cn") == true
        }
        assertTrue(forcedDnsIndex in 0 until directSetsIndex)
        assertEquals("dns-remote", dnsRules[forcedDnsIndex].getString("server"))
        val directSets = dnsRules[directSetsIndex].getJSONArray("rule_set").strings()
        assertTrue(
            directSets.containsAll(
                listOf(
                    "bilibili",
                    "dns-fake-cn",
                    "cn-domain",
                    "dns-ms-cn",
                    "dns-private",
                ),
            ),
        )
        assertEquals("dns-direct", dnsRules[directSetsIndex].getString("server"))

        assertTrue(dnsRules.any { it.optString("rule_set") == "dns-fake-foreign" && it.optString("server") == "dns-remote" })
        val evaluate = dnsRules.first { it.optString("action") == "evaluate" }
        assertEquals("dns-remote", evaluate.getString("server"))
        assertEquals("223.5.5.0/24", evaluate.getString("client_subnet"))
        assertEquals("2s", evaluate.getString("timeout"))
        val evaluateRules = evaluate.getJSONArray("rules").objects()
        assertEquals(listOf("A", "AAAA"), evaluateRules[0].getJSONArray("query_type").strings())
        assertEquals("dns-not-cn", evaluateRules[1].getString("rule_set"))
        assertTrue(evaluateRules[1].getBoolean("invert"))

        val responseRule = dnsRules.first { it.optBoolean("match_response") }
        assertEquals("cn-ip", responseRule.getString("rule_set"))
        assertEquals("dns-direct", responseRule.getString("server"))
        val fakeAnswer = dnsRules.last { it.optString("server") == "dns-fake" }
        assertEquals(listOf("A", "AAAA"), fakeAnswer.getJSONArray("query_type").strings())
        assertEquals(1, fakeAnswer.getInt("rewrite_ttl"))

        val cache = config.getJSONObject("experimental").getJSONObject("cache_file")
        assertTrue(cache.getBoolean("store_dns"))
        assertTrue(cache.getBoolean("store_fakeip"))
        assertTrue(
            config.getJSONObject("experimental")
                .getJSONObject("clash_api")
                .getString("external_controller")
                .startsWith("127.0.0.1:"),
        )
    }

    @Test
    fun enablesIpv6OnlyWhenRequested() {
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(),
                AppSettings(ipv6Enabled = true),
            ),
        )
        val inbound = config.getJSONArray("inbounds").getJSONObject(0)

        assertEquals(2, inbound.getJSONArray("address").length())
        assertEquals(2, inbound.getJSONArray("route_address").length())
        assertTrue(inbound.getJSONArray("route_address").toString().contains("::/0"))
        val routeRules = config.getJSONObject("route").getJSONArray("rules").objects()
        assertTrue(routeRules.none { it.optInt("ip_version") == 6 })
        assertEquals("prefer_ipv4", config.getJSONObject("dns").getString("strategy"))
        assertEquals("fc00::/18", dnsServer(config, "dns-fake").getString("inet6_range"))
    }

    @Test
    fun enablesLanAccessOnlyWhenRequested() {
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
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
        assertNotNull(ConfigBuilder.dnsValidationError("https://dns.example:0/dns-query"))
        assertNotNull(ConfigBuilder.dnsValidationError("https://dns.example:65536/dns-query"))
        assertNotNull(ConfigBuilder.dnsValidationError("https://dns.example:70000/dns-query"))
        assertNull(ConfigBuilder.dnsValidationError("local"))
        assertNull(ConfigBuilder.dnsValidationError("https://1.1.1.1/dns-query"))
        assertNull(ConfigBuilder.dnsValidationError("udp://223.5.5.5:53"))
        assertNull(ConfigBuilder.dnsValidationError("udp://223.5.5.5:65535"))
    }

    @Test
    fun usesModernDnsActionsForLocalAndFakeIpRules() {
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(),
                AppSettings(directDns = "local", remoteDns = "local"),
            ),
        )
        val dns = config.getJSONObject("dns")
        val rules = dns.getJSONArray("rules").objects()
        val localRule = rules.first { it.optString("server") == "dns-local" }
        val fakeRule = rules.first { it.optString("server") == "dns-fake" }

        assertEquals("route", localRule.getString("action"))
        assertEquals("route", fakeRule.getString("action"))
        assertEquals(1, fakeRule.getInt("rewrite_ttl"))
        assertFalse(dnsServer(config, "dns-local").has("prefer_go"))
        assertFalse(dnsServer(config, "dns-direct").has("prefer_go"))
    }

    @Test
    fun allBuiltInRemoteRuleSetsAutoUpdateEverySevenDays() {
        val config = JSONObject(ConfigBuilder.build(sampleProfile(), RoutingSettings()))
        val ruleSets = config.getJSONObject("route").getJSONArray("rule_set").objects()
        val tags = ruleSets.map { it.getString("tag") }.toSet()

        assertEquals(
            setOf(
                "cn-domain",
                "bilibili",
                "youtube",
                "cn-ip",
                "dns-private",
                "dns-ms-cn",
                "dns-fake-cn",
                "dns-fake-foreign",
                "dns-not-cn",
                "ads",
            ),
            tags,
        )
        assertTrue(tags.none { "apple" in it || "steam" in it })
        assertTrue(ruleSets.all { it.getString("update_interval") == "7d" })
        val urls = ruleSets.map { it.getString("url") }
        val metaRulesUrls = urls.filter { "MetaCubeX/meta-rules-dat" in it }
        val qichiRulesUrls = urls.filter { "qichiyuhub/rule" in it }
        assertEquals(8, metaRulesUrls.size)
        assertEquals(2, qichiRulesUrls.size)
        assertTrue(metaRulesUrls.all { "/raw/refs/heads/sing/" in it })
        assertTrue(qichiRulesUrls.all { "/raw/refs/heads/main/" in it })
        assertEquals(
            "https://github.com/MetaCubeX/meta-rules-dat/raw/refs/heads/sing/geo/geosite/geolocation-!cn.srs",
            ruleSets.first { it.getString("tag") == "dns-not-cn" }.getString("url"),
        )
        assertTrue(
            ruleSets.all {
                it.getString("initial_path").startsWith("rules/")
            },
        )
        assertTrue(ruleSets.all { it.optString("download_detour").isBlank() })
        assertTrue(ruleSets.all { it.optString("http_client").isBlank() })
        assertEquals(
            "source",
            ruleSets.first { it.getString("tag") == "dns-fake-cn" }.getString("format"),
        )
        assertEquals(
            "source",
            ruleSets.first { it.getString("tag") == "dns-fake-foreign" }.getString("format"),
        )
        assertEquals(
            "rules/fakeipfilter-cn.json",
            ruleSets.first { it.getString("tag") == "dns-fake-cn" }.getString("initial_path"),
        )
        assertEquals(
            "rules/fakeipfilter-!cn.json",
            ruleSets.first { it.getString("tag") == "dns-fake-foreign" }.getString("initial_path"),
        )
        assertEquals(
            "rules/geosite-youtube.srs",
            ruleSets.first { it.getString("tag") == "youtube" }.getString("initial_path"),
        )
    }

    @Test
    fun youtubeQuicBlockCanBeDisabled() {
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(blockQuic = false),
            ),
        )
        val route = config.getJSONObject("route")
        val routeRules = route.getJSONArray("rules").objects()
        val tags = route.getJSONArray("rule_set").objects().map { it.getString("tag") }

        assertTrue(routeRules.none { it.optJSONArray("rules")?.toString()?.contains("youtube") == true })
        assertFalse("youtube" in tags)
    }

    @Test
    fun directModeUsesDirectDnsAndDoesNotLoadRuleSets() {
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(mode = RoutingMode.DIRECT),
            ),
        )
        val dns = config.getJSONObject("dns")

        assertEquals("direct", config.getJSONObject("route").getString("final"))
        assertEquals("dns-direct", config.getJSONObject("route").getString("default_domain_resolver"))
        assertEquals("dns-direct", dns.getString("final"))
        assertFalse(dnsServer(config, "dns-remote").has("detour"))
        assertTrue((0 until dns.getJSONArray("servers").length()).none {
            dns.getJSONArray("servers").getJSONObject(it).getString("tag") == "dns-fake"
        })
        assertFalse(config.getJSONObject("route").has("rule_set"))
    }

    @Test
    fun globalModeKeepsCurrentProxyAndUsesFakeIpWithoutRuleSets() {
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(mode = RoutingMode.GLOBAL),
            ),
        )
        val route = config.getJSONObject("route")
        val dns = config.getJSONObject("dns")

        assertEquals("proxy", route.getString("final"))
        assertFalse(route.has("rule_set"))
        assertEquals("dns-remote", dns.getString("final"))
        assertEquals("proxy", dnsServer(config, "dns-remote").getString("detour"))
        val fakeRule = dns.getJSONArray("rules").objects()
            .first { it.optString("server") == "dns-fake" }
        assertEquals(listOf("A", "AAAA"), fakeRule.getJSONArray("query_type").strings())
    }

    @Test
    fun proxyRuntimeDoesNotUseFakeIp() {
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(),
                AppSettings(runtimeMode = RuntimeMode.PROXY),
            ),
        )
        val dns = config.getJSONObject("dns")
        assertEquals("mixed", config.getJSONArray("inbounds").getJSONObject(0).getString("type"))
        assertTrue(dns.getJSONArray("servers").objects().none { it.getString("tag") == "dns-fake" })
        assertTrue(dns.getJSONArray("rules").objects().none { it.optString("server") == "dns-fake" })
    }

    @Test
    fun disablingLanBypassAlsoStopsForcingLocalDomainsToLocalDns() {
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(bypassLan = false),
            ),
        )
        val dnsRules = config.getJSONObject("dns").getJSONArray("rules").objects()
        assertTrue(dnsRules.none { it.optString("server") == "dns-local" })
        val directDnsRule = dnsRules.first {
            it.optJSONArray("rule_set")?.strings()?.contains("dns-fake-cn") == true
        }
        assertFalse(directDnsRule.getJSONArray("rule_set").strings().contains("dns-private"))
        val routeRules = config.getJSONObject("route").getJSONArray("rules").objects()
        assertTrue(routeRules.none { it.optString("rule_set") == "dns-private" })
    }

    @Test
    fun anUnsupportedUnselectedNodeDoesNotBreakTheSelectedConnection() {
        val selected = sampleProfile()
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
        val tags = config.getJSONArray("outbounds").objects().map { it.getString("tag") }

        assertTrue("proxy" in tags)
        assertFalse("node-obsolete" in tags)
    }

    @Test
    fun includesOnlyReferencedProfilesAndSkipsBrokenOnes() {
        val selected = sampleProfile()
        val referenced = selected.copy(
            id = "node-referenced",
            name = "Referenced",
            outbound = """{"type":"socks","server":"referenced.example.com","server_port":1080}""",
        )
        val broken = selected.copy(
            id = "node-broken",
            name = "Broken",
            outbound = """{"type":"unsupported","server":"broken.example.com","server_port":443}""",
        )
        val unused = selected.copy(
            id = "node-unused",
            name = "Unused",
            outbound = """{"type":"socks","server":"unused.example.com","server_port":1080}""",
        )
        val rules = listOf(
            CustomRouteRule(
                id = "to-referenced",
                name = "Referenced",
                sourceUrl = "https://example.com/a.srs",
                localPath = "/tmp/a.srs",
                format = RuleSetFormat.BINARY,
                targetProfileId = referenced.id,
            ),
            CustomRouteRule(
                id = "to-broken",
                name = "Broken",
                sourceUrl = "https://example.com/b.srs",
                localPath = "/tmp/b.srs",
                format = RuleSetFormat.BINARY,
                targetProfileId = broken.id,
            ),
        )
        val config = JSONObject(
            ConfigBuilder.build(
                selected,
                RoutingSettings(),
                profiles = listOf(selected, referenced, broken, unused),
                customRules = rules,
            ),
        )
        val tags = config.getJSONArray("outbounds").objects().map { it.getString("tag") }
        val routeRules = config.getJSONObject("route").getJSONArray("rules").objects()

        assertTrue("proxy" in tags)
        assertTrue("node-node-referenced" in tags)
        assertFalse("node-node-broken" in tags)
        assertFalse("node-node-unused" in tags)
        assertEquals(
            "node-node-referenced",
            routeRules.first { it.optString("rule_set") == "custom-toreferenced" }
                .getString("outbound"),
        )
        assertEquals(
            "proxy",
            routeRules.first { it.optString("rule_set") == "custom-tobroken" }
                .getString("outbound"),
        )
    }

    @Test
    fun directTargetCustomRuleRoutesDirectWithoutIncludingUnusedProfile() {
        val selected = sampleProfile()
        val unused = selected.copy(
            id = "node-unused",
            name = "Unused",
            outbound = """{"type":"socks","server":"unused.example.com","server_port":1080}""",
        )
        val directRule = builtInBilibiliRule()
        val config = JSONObject(
            ConfigBuilder.build(
                selected,
                RoutingSettings(),
                profiles = listOf(selected, unused),
                customRules = listOf(directRule),
            ),
        )
        val routeRules = config.getJSONObject("route").getJSONArray("rules").objects()
        val outbounds = config.getJSONArray("outbounds").objects()

        assertEquals(
            "direct",
            routeRules.first {
                it.optString("rule_set") == "custom-builtinbilibili"
            }.getString("outbound"),
        )
        assertTrue(outbounds.none { it.getString("tag") == "node-${unused.id}" })
        assertFalse(
            ConfigBuilder.configFingerprint(
                UiSnapshot(
                    profiles = listOf(selected),
                    selectedProfileId = selected.id,
                    customRules = listOf(directRule),
                ),
            ) == ConfigBuilder.configFingerprint(
                UiSnapshot(
                    profiles = listOf(selected),
                    selectedProfileId = selected.id,
                    customRules = listOf(directRule.copy(targetProfileId = null)),
                ),
            ),
        )
    }

    @Test
    fun proxyServerDomainsUseDirectDnsToAvoidBootstrapLoops() {
        val selected = sampleProfile()
        val alternative = selected.copy(
            id = "node-2",
            name = "Alternative",
            host = "alternative.example.com",
            outbound = """{"type":"socks","server":"alternative.example.com","server_port":1080}""",
        )
        val alternativeRule = CustomRouteRule(
            id = "use-alternative",
            name = "Use Alternative",
            sourceUrl = "https://example.com/alternative.srs",
            localPath = "/tmp/alternative.srs",
            format = RuleSetFormat.BINARY,
            targetProfileId = alternative.id,
        )
        val outbounds = JSONObject(
            ConfigBuilder.build(
                selected,
                RoutingSettings(),
                profiles = listOf(selected, alternative),
                customRules = listOf(alternativeRule),
            ),
        ).getJSONArray("outbounds").objects()

        assertEquals(
            "dns-bootstrap",
            outbounds.first { it.getString("tag") == "proxy" }.getString("domain_resolver"),
        )
        assertEquals(
            "dns-bootstrap",
            outbounds.first { it.getString("tag") == "node-node-2" }
                .getString("domain_resolver"),
        )
    }

    @Test
    fun migratesLegacyNodeDomainStrategyIntoDomainResolver() {
        val selected = sampleProfile().copy(
            outbound = """
                {
                  "type": "socks",
                  "server": "example.com",
                  "server_port": 1080,
                  "domain_strategy": "ipv4_only"
                }
            """.trimIndent(),
        )
        val config = JSONObject(
            ConfigBuilder.build(
                selected,
                RoutingSettings(),
                profiles = listOf(selected),
            ),
        )
        val outbound = config.getJSONArray("outbounds").objects()
            .first { it.getString("tag") == "proxy" }
        val resolver = outbound.getJSONObject("domain_resolver")

        assertFalse(outbound.has("domain_strategy"))
        assertEquals("dns-bootstrap", resolver.getString("server"))
        assertEquals("ipv4_only", resolver.getString("strategy"))
    }

    @Test
    fun domesticDomainsUseDirectDnsAndDomesticIpsRouteDirect() {
        val config = JSONObject(ConfigBuilder.build(sampleProfile(), RoutingSettings()))
        val routeRules = config.getJSONObject("route").getJSONArray("rules").objects()
        val dnsRules = config.getJSONObject("dns").getJSONArray("rules").objects()
        val directDnsRule = dnsRules.first {
            it.optJSONArray("rule_set")?.strings()?.contains("cn-domain") == true
        }
        val responseDnsRule = dnsRules.first { it.optBoolean("match_response") }

        assertTrue(
            routeRules.any {
                it.optString("rule_set") == "cn-ip" && it.optString("outbound") == "direct"
            },
        )
        assertEquals("dns-direct", directDnsRule.getString("server"))
        assertEquals("cn-ip", responseDnsRule.getString("rule_set"))
        assertEquals("dns-direct", responseDnsRule.getString("server"))
    }

    @Test
    fun piliPlusCdnDomainsUseDirectDnsAndDirectRouting() {
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(),
                customRules = listOf(builtInBilibiliRule()),
            ),
        )
        val routeRules = config.getJSONObject("route").getJSONArray("rules").objects()
        val dnsRules = config.getJSONObject("dns").getJSONArray("rules").objects()

        assertTrue(
            routeRules.any {
                it.optString("rule_set") == "custom-builtinbilibili" &&
                    it.optString("outbound") == "direct"
            },
        )
        assertTrue(
            routeRules.any {
                it.optJSONArray("domain_suffix")?.strings()?.contains("szbdyd.com") == true &&
                    it.optString("outbound") == "direct"
            },
        )
        assertTrue(
            dnsRules.any {
                it.optJSONArray("rule_set")?.strings()?.contains("bilibili") == true &&
                    it.optString("server") == "dns-direct"
            },
        )
        assertTrue(
            dnsRules.any {
                it.optJSONArray("domain_suffix")?.strings()?.contains("szbdyd.com") == true &&
                    it.optString("server") == "dns-direct"
            },
        )
    }

    @Test
    fun includesEveryReferenceCategoryAsARoutableCustomRule() {
        val rules = BuiltInRuleCatalog.definitions.map { definition ->
            CustomRouteRule(
                id = definition.id,
                name = definition.name,
                sourceUrl = definition.sourceUrl,
                localPath = "files/${definition.id}.srs",
                format = RuleSetFormat.BINARY,
                targetProfileId = definition.defaultTargetProfileId,
            )
        }
        val config = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(),
                customRules = rules,
            ),
        )
        val route = config.getJSONObject("route")
        val routeRules = route.getJSONArray("rules").objects()
        val routeRuleSets = route.getJSONArray("rule_set").objects()
        val blockIndex = routeRules.indexOfFirst {
            it.optString("action") == "reject" && it.optBoolean("no_drop")
        }
        val chinaDomainIndex = routeRules.indexOfFirst {
            it.optString("rule_set") == "cn-domain" && it.optString("outbound") == "direct"
        }
        val chinaIpIndex = routeRules.indexOfFirst {
            it.optString("rule_set") == "cn-ip" && it.optString("outbound") == "direct"
        }
        assertTrue(blockIndex >= 0)
        assertTrue(chinaDomainIndex > blockIndex)
        assertTrue(chinaIpIndex > chinaDomainIndex)

        BuiltInRuleCatalog.definitions.forEach { definition ->
            val tag = "custom-${definition.id.replace("-", "")}"
            val expectedOutbound = if (
                RouteTargetResolver.isDirectTarget(definition.defaultTargetProfileId)
            ) {
                "direct"
            } else {
                "proxy"
            }
            val customIndex = routeRules.indexOfFirst {
                it.optString("rule_set") == tag &&
                    it.optString("outbound") == expectedOutbound
            }
            assertTrue(blockIndex < customIndex)
            assertTrue(customIndex < chinaDomainIndex)
            assertTrue(customIndex < chinaIpIndex)
            assertTrue(
                customIndex >= 0,
            )
            assertTrue(
                routeRuleSets.any {
                    it.optString("type") == "local" &&
                        it.optString("tag") == tag &&
                        it.optString("path") == "files/${definition.id}.srs"
                },
            )
        }
    }

    @Test
    fun microsoftDomesticExceptionPrecedesBroaderCustomCategory() {
        val names = listOf(
            "builtin-microsoft" to RuleSources.microsoft,
        )
        val rules = names.map { (id, sourceUrl) ->
            CustomRouteRule(
                id = id,
                name = id.removePrefix("builtin-"),
                sourceUrl = sourceUrl,
                localPath = "files/$id.srs",
                format = RuleSetFormat.BINARY,
            )
        }
        val routeRules = JSONObject(
            ConfigBuilder.build(
                sampleProfile(),
                RoutingSettings(),
                customRules = rules,
            ),
        ).getJSONObject("route").getJSONArray("rules").objects()

        listOf(
            "dns-ms-cn" to "custom-builtinmicrosoft",
        ).forEach { (domesticRuleSet, broaderCustomRuleSet) ->
            val domesticIndex = routeRules.indexOfFirst {
                it.optString("rule_set") == domesticRuleSet &&
                    it.optString("outbound") == "direct"
            }
            val broaderIndex = routeRules.indexOfFirst {
                it.optString("rule_set") == broaderCustomRuleSet
            }
            assertTrue(domesticIndex >= 0)
            assertTrue(broaderIndex >= 0)
            assertTrue(domesticIndex < broaderIndex)
        }
    }

    @Test
    fun configFingerprintIgnoresUiOnlyStateAndTracksRuntimeInputs() {
        val profile = sampleProfile()
        val base = UiSnapshot(profiles = listOf(profile), selectedProfileId = profile.id)
        val themed = base.copy(
            settings = base.settings.copy(
                themeMode = ThemeMode.DARK,
                themeStyle = ThemeStyle.MORANDI,
                nodeSortOrder = NodeSortOrder.NAME,
            ),
        )
        val withLatency = base.copy(
            profiles = listOf(profile.copy(latencyMs = 42, favorite = true)),
        )

        assertEquals(ConfigBuilder.configFingerprint(base), ConfigBuilder.configFingerprint(themed))
        assertEquals(
            ConfigBuilder.configFingerprint(base),
            ConfigBuilder.configFingerprint(withLatency),
        )

        val changedDns = base.copy(
            settings = base.settings.copy(remoteDns = "https://dns.google/dns-query"),
        )
        val changedRouting = base.copy(routing = base.routing.copy(blockQuic = false))
        assertTrue(
            ConfigBuilder.configFingerprint(base) != ConfigBuilder.configFingerprint(changedDns),
        )
        assertTrue(
            ConfigBuilder.configFingerprint(base) != ConfigBuilder.configFingerprint(changedRouting),
        )
    }

    @Test
    fun configFingerprintTracksRuleFileUpdates() {
        val profile = sampleProfile()
        val rule = CustomRouteRule(
            id = "rule-1",
            name = "Rule",
            sourceUrl = "https://example.com/a.srs",
            localPath = "/tmp/rule-1.srs",
            format = RuleSetFormat.BINARY,
            updatedAt = 100L,
        )
        val base = UiSnapshot(
            profiles = listOf(profile),
            selectedProfileId = profile.id,
            customRules = listOf(rule),
        )
        val updated = base.copy(
            customRules = listOf(rule.copy(updatedAt = 200L)),
        )
        assertTrue(
            ConfigBuilder.configFingerprint(base) != ConfigBuilder.configFingerprint(updated),
        )
    }

    @Test
    fun profileTagMappingMatchesGeneratedOutbounds() {
        val selected = sampleProfile()
        val referenced = selected.copy(
            id = "node-referenced",
            name = "Referenced",
            outbound = """{"type":"socks","server":"referenced.example.com","server_port":1080}""",
        )
        val broken = selected.copy(
            id = "node-broken",
            name = "Broken",
            outbound = """{"type":"unsupported","server":"broken.example.com","server_port":443}""",
        )
        val unused = selected.copy(
            id = "node-unused",
            name = "Unused",
            outbound = """{"type":"socks","server":"unused.example.com","server_port":1080}""",
        )
        val rules = listOf(
            CustomRouteRule(
                id = "to-referenced",
                name = "Referenced",
                sourceUrl = "https://example.com/a.srs",
                localPath = "/tmp/a.srs",
                format = RuleSetFormat.BINARY,
                targetProfileId = referenced.id,
            ),
            CustomRouteRule(
                id = "to-broken",
                name = "Broken",
                sourceUrl = "https://example.com/b.srs",
                localPath = "/tmp/b.srs",
                format = RuleSetFormat.BINARY,
                targetProfileId = broken.id,
            ),
        )
        val built = ConfigBuilder.buildDetailed(
            selected,
            RoutingSettings(),
            profiles = listOf(selected, referenced, broken, unused),
            customRules = rules,
        )
        val configTags = JSONObject(built.config).getJSONArray("outbounds").objects()
            .map { it.getString("tag") }
            .toSet()
        val mappedTags = built.outboundTagsByProfileId.values.toSet()

        assertEquals("proxy", built.outboundTagsByProfileId[selected.id])
        assertEquals("node-node-referenced", built.outboundTagsByProfileId[referenced.id])
        assertFalse(broken.id in built.outboundTagsByProfileId)
        assertFalse(unused.id in built.outboundTagsByProfileId)
        assertTrue(mappedTags.all { it in configTags })
    }

    @Test
    fun regionSelectionBuildsUrlTestGroupReferencingEveryRegionNode() {
        val hk1 = regionProfile("hk-1", "Hong Kong 01")
        val hk2 = regionProfile("hk-2", "香港 02")
        val jp = regionProfile("jp-1", "东京 01")
        val other = regionProfile("other-1", "Plus 专线")
        val followRule = CustomRouteRule(
            id = "follow-default",
            name = "Follow",
            sourceUrl = "https://example.com/follow.srs",
            localPath = "/tmp/follow.srs",
            format = RuleSetFormat.BINARY,
        )
        val manualRule = CustomRouteRule(
            id = "manual-jp",
            name = "Manual JP",
            sourceUrl = "https://example.com/manual.srs",
            localPath = "/tmp/manual.srs",
            format = RuleSetFormat.BINARY,
            targetProfileId = jp.id,
        )
        val built = ConfigBuilder.buildDetailed(
            profile = hk1,
            routing = RoutingSettings(),
            profiles = listOf(hk1, hk2, jp, other),
            customRules = listOf(followRule, manualRule),
            selectedRegionCode = "HK",
        )
        val config = JSONObject(built.config)
        val outbounds = config.getJSONArray("outbounds").objects()
        val proxy = outbounds.first { it.getString("tag") == "proxy" }

        assertEquals("urltest", proxy.getString("type"))
        assertEquals(
            listOf("node-${hk1.id}", "node-${hk2.id}"),
            proxy.getJSONArray("outbounds").strings(),
        )
        assertEquals("https://www.gstatic.com/generate_204", proxy.getString("url"))
        assertEquals("3m", proxy.getString("interval"))
        assertEquals(50, proxy.getInt("tolerance"))
        assertEquals("30m", proxy.getString("idle_timeout"))
        assertEquals(
            setOf(
                "proxy",
                "direct",
                "node-${hk1.id}",
                "node-${hk2.id}",
                "node-${jp.id}",
                "node-${other.id}",
            ),
            outbounds.map { it.getString("tag") }.toSet(),
        )
        assertEquals("proxy", config.getJSONObject("route").getString("final"))
        assertEquals("proxy", dnsServer(config, "dns-remote").getString("detour"))
        val routeRules = config.getJSONObject("route").getJSONArray("rules").objects()
        assertEquals(
            "proxy",
            routeRules.first { it.optString("rule_set") == "custom-followdefault" }
                .getString("outbound"),
        )
        assertEquals(
            "node-${jp.id}",
            routeRules.first { it.optString("rule_set") == "custom-manualjp" }
                .getString("outbound"),
        )
        assertEquals(
            mapOf(
                hk1.id to "node-${hk1.id}",
                hk2.id to "node-${hk2.id}",
                jp.id to "node-${jp.id}",
                other.id to "node-${other.id}",
            ),
            built.outboundTagsByProfileId,
        )
    }

    @Test
    fun regionUrlTestOrdersMembersByKnownLatencyWithUnknownLast() {
        val slow = regionProfile("hk-slow", "Hong Kong Slow").copy(latencyMs = 240)
        val fast = regionProfile("hk-fast", "Hong Kong Fast").copy(latencyMs = 78)
        val unknown = regionProfile("hk-unknown", "Hong Kong Unknown")
        val medium = regionProfile("hk-medium", "Hong Kong Medium").copy(latencyMs = 130)
        val built = ConfigBuilder.buildDetailed(
            profile = slow,
            routing = RoutingSettings(),
            profiles = listOf(slow, unknown, medium, fast),
            selectedRegionCode = "HK",
        )
        val proxy = JSONObject(built.config).getJSONArray("outbounds").objects()
            .first { it.getString("tag") == "proxy" }
        assertEquals(
            listOf(
                "node-${fast.id}",
                "node-${medium.id}",
                "node-${slow.id}",
                "node-${unknown.id}",
            ),
            proxy.getJSONArray("outbounds").strings(),
        )
    }

    @Test
    fun otherRegionUrlTestCoversUnresolvedNodesAndInvalidRegionFallsBack() {
        val hk = regionProfile("hk-1", "Hong Kong 01")
        val other1 = regionProfile("other-1", "Plus 专线")
        val other2 = regionProfile("other-2", "No.1 高速节点")
        val profiles = listOf(hk, other1, other2)

        val built = ConfigBuilder.buildDetailed(
            profile = hk,
            routing = RoutingSettings(),
            profiles = profiles,
            selectedRegionCode = "OTHER",
        )
        val proxy = JSONObject(built.config).getJSONArray("outbounds").objects()
            .first { it.getString("tag") == "proxy" }
        assertEquals("urltest", proxy.getString("type"))
        assertEquals(
            listOf("node-${other1.id}", "node-${other2.id}"),
            proxy.getJSONArray("outbounds").strings(),
        )
        assertTrue(hk.id in built.outboundTagsByProfileId)

        val fallback = JSONObject(
            ConfigBuilder.buildDetailed(
                profile = hk,
                routing = RoutingSettings(),
                profiles = profiles,
                selectedRegionCode = "ZZ",
            ).config,
        ).getJSONArray("outbounds").objects()
            .first { it.getString("tag") == "proxy" }
        assertFalse(fallback.optString("type") == "urltest")
        assertEquals("socks", fallback.getString("type"))
    }

    @Test
    fun configFingerprintTracksRegionSelectionAndRegionMembers() {
        val hk1 = regionProfile("hk-1", "Hong Kong 01")
        val hk2 = regionProfile("hk-2", "香港 02")
        val jp = regionProfile("jp-1", "东京 01")
        val base = UiSnapshot(
            profiles = listOf(hk1, hk2, jp),
            selectedProfileId = hk1.id,
            selectedRegionCode = "HK",
        )
        val withLatency = base.copy(
            profiles = base.profiles.map { it.copy(latencyMs = 42, favorite = true) },
        )
        assertEquals(
            ConfigBuilder.configFingerprint(base),
            ConfigBuilder.configFingerprint(withLatency),
        )
        assertTrue(
            ConfigBuilder.configFingerprint(base) !=
                ConfigBuilder.configFingerprint(base.copy(selectedRegionCode = "JP")),
        )
        assertTrue(
            ConfigBuilder.configFingerprint(base) !=
                ConfigBuilder.configFingerprint(base.copy(selectedRegionCode = null)),
        )
        assertTrue(
            ConfigBuilder.configFingerprint(base) !=
                ConfigBuilder.configFingerprint(
                    base.copy(
                        profiles = base.profiles.map {
                            if (it.id == hk2.id) {
                                it.copy(
                                    outbound = """{"type":"socks","server":"changed.example.com","server_port":1080}""",
                                )
                            } else {
                                it
                            }
                        },
                    ),
                ),
        )
        assertTrue(
            ConfigBuilder.configFingerprint(base) !=
                ConfigBuilder.configFingerprint(
                    base.copy(profiles = base.profiles + regionProfile("hk-3", "香港 03")),
                ),
        )
    }

    private fun regionProfile(id: String, name: String): ProxyProfile = ProxyProfile(
        id = id,
        name = name,
        type = ProxyType.SOCKS,
        host = "$id.example.com",
        port = 1080,
        outbound = """{"type":"socks","server":"$id.example.com","server_port":1080}""",
    )

    private fun builtInBilibiliRule(): CustomRouteRule = CustomRouteRule(
        id = "builtin-bilibili",
        name = "哔哩哔哩",
        sourceUrl = RuleSources.bilibili,
        localPath = "files/builtin-bilibili.srs",
        format = RuleSetFormat.BINARY,
        targetProfileId = RouteTargetResolver.DIRECT_TARGET,
    )

    private fun sampleProfile(): ProxyProfile = ProxyProfile(
        id = "node-1",
        name = "Test",
        type = ProxyType.SOCKS,
        host = "example.com",
        port = 1080,
        outbound = """{"type":"socks","server":"example.com","server_port":1080}""",
    )

    private fun dnsServer(config: JSONObject, tag: String): JSONObject =
        config.getJSONObject("dns")
            .getJSONArray("servers")
            .objects()
            .first { it.getString("tag") == tag }

    private fun JSONArray.objects(): List<JSONObject> =
        (0 until length()).map { getJSONObject(it) }

    private fun JSONArray.strings(): List<String> =
        (0 until length()).map { getString(it) }
}
