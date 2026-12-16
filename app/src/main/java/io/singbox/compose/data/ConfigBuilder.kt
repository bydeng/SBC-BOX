package io.singbox.compose.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.URI
import java.net.ServerSocket
import java.util.UUID

object ConfigBuilder {
    fun build(
        profile: ProxyProfile,
        routing: RoutingSettings,
        appSettings: AppSettings = AppSettings(),
        profiles: List<ProxyProfile> = listOf(profile),
        customRules: List<CustomRouteRule> = emptyList(),
    ): String {
        val proxy = OutboundSanitizer.sanitize(JSONObject(profile.outbound))
            .outbound
            .put("tag", "proxy")
        val outbounds = JSONArray()
            .put(proxy)
            .put(JSONObject().put("type", "direct").put("tag", "direct"))
            .put(JSONObject().put("type", "block").put("tag", "block"))
        val profileTags = mutableMapOf<String, String>()
        profiles.distinctBy { it.id }.forEach { node ->
            val tag = profileNodeTag(node.id)
            val outbound = runCatching {
                OutboundSanitizer.sanitize(JSONObject(node.outbound)).outbound.put("tag", tag)
            }.getOrNull() ?: return@forEach
            profileTags[node.id] = tag
            outbounds.put(outbound)
        }

        val rules = JSONArray()
            .put(JSONObject().put("port", 53).put("action", "hijack-dns"))
            .put(JSONObject().put("protocol", "dns").put("action", "hijack-dns"))
            .put(JSONObject().put("action", "sniff"))
        if (!appSettings.ipv6Enabled) {
            // Always capture IPv6 in the TUN, then reject it here. Without
            // an IPv6 route Android can send IPv6 traffic over the physical
            // network and bypass the VPN entirely.
            rules.put(
                JSONObject()
                    .put("ip_version", 6)
                    .put("action", "reject"),
            )
        }
        if (routing.mode != RoutingMode.DIRECT) {
            rules.put(
                JSONObject()
                    .put(
                        "domain_suffix",
                        JSONArray(forcedProxyDomains),
                    )
                    .put("outbound", "proxy"),
            )
        }
        val ruleSets = JSONArray()
        if (routing.bypassLan) {
            rules.put(
                JSONObject()
                    .put("ip_is_private", true)
                    .put("outbound", "direct"),
            )
            rules.put(
                JSONObject()
                    .put(
                        "domain_suffix",
                        JSONArray(
                            listOf(
                                "local",
                                "localhost",
                                "lan",
                                "home",
                                "home.arpa",
                                "corp",
                                "internal",
                                "intranet",
                                "localdomain",
                                "mshome.net",
                                "private",
                                "workgroup",
                            ),
                        ),
                    )
                    .put("outbound", "direct"),
            )
        }
        if (routing.mode == RoutingMode.RULES) {
            customRules.filter { it.enabled }.forEach { customRule ->
                val target = RouteTargetResolver.resolve(customRule, profiles, profile) ?: profile
                val outboundTag = if (target.id == profile.id) {
                    "proxy"
                } else {
                    profileTags[target.id] ?: "proxy"
                }
                val ruleSetTag = "custom-${customRule.id.replace("-", "")}"
                rules.put(
                    JSONObject()
                        .put("rule_set", ruleSetTag)
                        .put("outbound", outboundTag),
                )
                ruleSets.put(
                    JSONObject()
                        .put("type", "local")
                        .put("tag", ruleSetTag)
                        .put(
                            "format",
                            if (customRule.format == RuleSetFormat.BINARY) "binary" else "source",
                        )
                        .put("path", customRule.localPath),
                )
            }
            rules.put(
                JSONObject()
                    .put("domain_suffix", JSONArray(bilibiliDomains))
                    .put("outbound", "direct"),
            )
            if (routing.blockAds) {
                rules.put(ruleSetRule("ads", "block"))
                ruleSets.put(
                    remoteRuleSet(
                        tag = "ads",
                        url = RuleSources.ads,
                        initialFile = "geosite-category-ads-all.srs",
                    ),
                )
            }
            if (routing.googlePlay) {
                rules.put(
                    JSONObject()
                        .put("domain_suffix", JSONArray(googlePlayDomains))
                        .put("outbound", "proxy"),
                )
            }
            if (routing.chinaDomains) {
                rules.put(ruleSetRule("cn-domain", "direct"))
                ruleSets.put(
                    remoteRuleSet(
                        tag = "cn-domain",
                        url = RuleSources.chinaDomains,
                        initialFile = "geosite-cn.srs",
                    ),
                )
            }
            if (routing.chinaIp) {
                rules.put(ruleSetRule("cn-ip", "direct"))
                ruleSets.put(
                    remoteRuleSet(
                        tag = "cn-ip",
                        url = RuleSources.chinaIp,
                        initialFile = "geoip-cn.srs",
                    ),
                )
            }
            if (routing.blockQuic) {
                rules.put(
                    JSONObject()
                        .put("protocol", "quic")
                        .put("outbound", "block"),
                )
            }
        }

        val finalOutbound = when (routing.mode) {
            RoutingMode.RULES -> "proxy"
            RoutingMode.GLOBAL -> "proxy"
            RoutingMode.DIRECT -> "direct"
        }
        val (dnsOptions, resolverTag) = buildDnsOptions(appSettings, routing)
        val route = JSONObject()
            .put("rules", rules)
            .put("final", finalOutbound)
            .put("auto_detect_interface", true)
            .put("default_domain_resolver", resolverTag)
        if (ruleSets.length() > 0) route.put("rule_set", ruleSets)

        val inbounds = JSONArray()
        if (appSettings.runtimeMode == RuntimeMode.VPN) {
            val tunAddresses = buildList {
                add("172.19.0.1/30")
                add("fdfe:dcba:9876::1/126")
            }
            val tunRoutes = buildList {
                add("0.0.0.0/0")
                add("::/0")
            }
            val tunInbound = JSONObject()
                .put("type", "tun")
                .put("tag", "tun-in")
                .put("address", JSONArray(tunAddresses))
                .put("mtu", 9000)
                .put("auto_route", true)
                .put("strict_route", true)
                .put("dns_mode", "hijack")
                .put(
                    "stack",
                    when (appSettings.tunImplementation) {
                        TunImplementation.GVISOR -> "gvisor"
                        TunImplementation.SYSTEM -> "system"
                        TunImplementation.MIXED -> "mixed"
                    },
                )
                .put(
                    "route_address",
                    JSONArray(tunRoutes),
                )
                .apply {
                    if (routing.bypassLan) {
                        put("route_exclude_address", JSONArray(localIpv4BypassRoutes))
                    }
                }
            require(
                appSettings.appProxyMode != AppProxyMode.INCLUDE ||
                    appSettings.appPackages.isNotEmpty(),
            ) {
                "白名单模式下请至少选择一个应用"
            }
            if (appSettings.appPackages.isNotEmpty()) {
                when (appSettings.appProxyMode) {
                    AppProxyMode.INCLUDE -> tunInbound.put(
                        "include_package",
                        JSONArray(appSettings.appPackages.toList()),
                    )
                    AppProxyMode.EXCLUDE -> tunInbound.put(
                        "exclude_package",
                        JSONArray(appSettings.appPackages.toList()),
                    )
                    AppProxyMode.ALL -> Unit
                }
            }
            inbounds.put(tunInbound)
        }
        inbounds.put(
            JSONObject()
                .put("type", "mixed")
                .put("tag", "mixed-in")
                .put(
                    "listen",
                    if (appSettings.allowLan) {
                        AppNetworking.MIXED_PROXY_LAN_HOST
                    } else {
                        AppNetworking.MIXED_PROXY_HOST
                    },
                )
                .put("listen_port", appSettings.proxyPort),
        )

        val config = JSONObject()
            .put(
                "log",
                JSONObject()
                    .put("level", "warn")
                    .put("timestamp", true),
            )
            .put("dns", dnsOptions)
            .put("inbounds", inbounds)
            .put("outbounds", outbounds)
            .put("route", route)
            .put(
                "experimental",
                JSONObject()
                    .put(
                        "cache_file",
                        JSONObject()
                            .put("enabled", true)
                            .put("path", "cache.db"),
                    )
                    .put(
                        "clash_api",
                        JSONObject()
                            .put(
                                "external_controller",
                                "127.0.0.1:${findAvailablePort(appSettings.proxyPort)}",
                            )
                            .put("secret", UUID.randomUUID().toString()),
                    ),
            )
        return config.toString()
    }

    private fun ruleSetRule(tag: String, outbound: String): JSONObject = JSONObject()
        .put("rule_set", tag)
        .put("outbound", outbound)

    private fun remoteRuleSet(tag: String, url: String, initialFile: String): JSONObject = JSONObject()
        .put("type", "remote")
        .put("tag", tag)
        .put("format", "binary")
        .put("url", url)
        .put("initial_path", "rules/$initialFile")
        .put("download_detour", "proxy")
        .put("update_interval", "7d")

    fun dnsValidationError(value: String): String? = try {
        buildDnsServer(
            value = value,
            tag = "dns-validation",
            detour = "direct",
            bootstrapResolver = "dns-local",
        )
        null
    } catch (error: IllegalArgumentException) {
        error.message ?: "DNS 地址格式不正确"
    }

    private fun buildDnsOptions(
        appSettings: AppSettings,
        routing: RoutingSettings,
    ): Pair<JSONObject, String> {
        val localServer = JSONObject()
            .put("type", "local")
            .put("tag", "dns-local")
            .put("detour", "direct")
        val directServer = buildDnsServer(
            value = appSettings.directDns,
            tag = "dns-direct",
            detour = "direct",
            bootstrapResolver = "dns-local",
        )
        val remoteServer = buildDnsServer(
            value = appSettings.remoteDns,
            tag = "dns-remote",
            detour = if (routing.mode == RoutingMode.DIRECT) "direct" else "proxy",
            bootstrapResolver = "dns-direct",
        )
        val servers = JSONArray()
            .put(localServer)
            .put(directServer)
            .put(remoteServer)
        val rules = JSONArray()
        if (routing.bypassLan || routing.mode == RoutingMode.DIRECT) {
            rules.put(
                JSONObject()
                    .put("domain_suffix", JSONArray(localDomainSuffixes))
                    .put("server", "dns-local"),
            )
        }
        if (routing.mode != RoutingMode.DIRECT) {
            val forcedRemoteDomains = if (routing.googlePlay) {
                forcedProxyDomains + googlePlayDomains
            } else {
                forcedProxyDomains
            }.distinct()
            rules.put(
                JSONObject()
                    .put("domain_suffix", JSONArray(forcedRemoteDomains))
                    .put("server", "dns-remote"),
            )
        }
        if (routing.mode == RoutingMode.RULES) {
            rules.put(
                JSONObject()
                    .put("domain_suffix", JSONArray(bilibiliDomains))
                    .put("server", "dns-direct"),
            )
        }
        if (routing.mode == RoutingMode.RULES && routing.chinaDomains) {
            rules.put(
                JSONObject()
                    .put("rule_set", "cn-domain")
                    .put("server", "dns-direct"),
            )
        }
        if (appSettings.runtimeMode == RuntimeMode.VPN) {
            servers.put(
                JSONObject()
                    .put("type", "fakeip")
                    .put("tag", "dns-fake")
                    .put("inet4_range", "198.18.0.0/15")
                    .apply {
                        if (appSettings.ipv6Enabled) {
                            put("inet6_range", "fc00::/18")
                        }
                    },
            )
            rules.put(
                JSONObject()
                    .put("inbound", JSONArray(listOf("tun-in")))
                    .put("server", "dns-fake")
                    .put("disable_cache", true),
            )
        }
        return JSONObject()
            .put("servers", servers)
            .put("rules", rules)
            .put("final", "dns-remote")
            .put(
                "strategy",
                if (appSettings.ipv6Enabled) "prefer_ipv4" else "ipv4_only",
            ) to "dns-remote"
    }

    private fun buildDnsServer(
        value: String,
        tag: String,
        detour: String,
        bootstrapResolver: String,
    ): JSONObject {
        val normalized = value.trim().ifBlank { "local" }
        if (normalized.equals("local", ignoreCase = true)) {
            return JSONObject()
                .put("type", "local")
                .put("tag", tag)
                .put("detour", detour)
        }
        val withScheme = if ("://" in normalized) normalized else "udp://$normalized"
        val uri = runCatching { URI(withScheme) }
            .getOrElse { throw IllegalArgumentException("DNS 地址格式不正确：$value") }
        val host = uri.host ?: throw IllegalArgumentException("DNS 地址缺少主机：$value")
        val server = JSONObject()
            .put("tag", tag)
            .put("server", host.removeSurrounding("[", "]"))
            .put("detour", detour)
        uri.port.takeIf { it > 0 }?.let { server.put("server_port", it) }
        when (uri.scheme?.lowercase()) {
            "https" -> {
                server.put("type", "https")
                server.put("path", uri.path.ifBlank { "/dns-query" })
                val serverName = when (host) {
                    "1.1.1.1", "1.0.0.1" -> "cloudflare-dns.com"
                    else -> host
                }
                server.put(
                    "tls",
                    JSONObject()
                        .put("enabled", true)
                        .put("server_name", serverName),
                )
            }
            "tls" -> {
                server.put("type", "tls")
                server.put(
                    "tls",
                    JSONObject()
                        .put("enabled", true)
                        .put("server_name", host),
                )
            }
            "tcp" -> server.put("type", "tcp")
            "udp" -> server.put("type", "udp")
            else -> throw IllegalArgumentException("不支持的 DNS 协议：${uri.scheme}")
        }
        if (!isIpAddress(host.removeSurrounding("[", "]"))) {
            server.put("domain_resolver", bootstrapResolver)
        }
        return server
    }

    private val localDomainSuffixes = listOf(
        "local",
        "lan",
        "home",
        "home.arpa",
        "internal",
        "intranet",
        "localdomain",
        "workgroup",
    )

    private val forcedProxyDomains = listOf(
        "browserleaks.com",
        "browserleaks.org",
        "api.github.com",
        "github.com",
        "githubusercontent.com",
    )

    private val googlePlayDomains = listOf(
        "googleapis.com",
        "googleapis.cn",
        "android.clients.google.com",
        "play.google.com",
        "dl.google.com",
        "gvt1.com",
        "gvt2.com",
        "ggpht.com",
        "gstatic.com",
        "googleusercontent.com",
    )

    private val bilibiliDomains = listOf(
        "bilibili.com",
        "bilibili.tv",
        "biliapi.net",
        "biliapi.com",
        "hdslb.com",
        "bilivideo.com",
        "bilivideo.cn",
        "bstarstatic.com",
        "b23.tv",
    )

    private val localIpv4BypassRoutes = listOf(
        "0.0.0.0/8",
        "10.0.0.0/8",
        "100.64.0.0/10",
        "127.0.0.0/8",
        "169.254.0.0/16",
        "172.16.0.0/12",
        "192.168.0.0/16",
        "224.0.0.0/4",
    )

    fun profileNodeTag(profileId: String): String = "node-$profileId"

    private fun isIpAddress(value: String): Boolean {
        if (value.contains(':')) {
            return value.matches(Regex("""[0-9a-fA-F:]+"""))
        }
        val parts = value.split('.')
        return parts.size == 4 && parts.all { part ->
            part.toIntOrNull()?.let { it in 0..255 } == true
        }
    }

    private fun findAvailablePort(excludedPort: Int): Int {
        repeat(16) {
            val candidate = ServerSocket(
                0,
                1,
                InetAddress.getByName("127.0.0.1"),
            ).use { it.localPort }
            if (candidate != excludedPort) return candidate
        }
        error("无法分配本地控制端口")
    }
}
