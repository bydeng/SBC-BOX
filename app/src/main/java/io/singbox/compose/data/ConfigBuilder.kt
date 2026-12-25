package io.singbox.compose.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.URI
import java.net.ServerSocket
import java.util.UUID

data class ConfigRuntimeValues(
    val clashApiPort: Int,
    val clashApiSecret: String,
) {
    companion object {
        fun create(excludedProxyPort: Int): ConfigRuntimeValues = ConfigRuntimeValues(
            clashApiPort = ConfigBuilder.findAvailablePort(excludedProxyPort),
            clashApiSecret = UUID.randomUUID().toString(),
        )
    }
}

object ConfigBuilder {
    fun build(
        profile: ProxyProfile,
        routing: RoutingSettings,
        appSettings: AppSettings = AppSettings(),
        profiles: List<ProxyProfile> = listOf(profile),
        customRules: List<CustomRouteRule> = emptyList(),
        selectedRegionCode: String? = null,
    ): String = buildDetailed(
        profile = profile,
        routing = routing,
        appSettings = appSettings,
        profiles = profiles,
        customRules = customRules,
        selectedRegionCode = selectedRegionCode,
    ).config

    fun buildDetailed(
        profile: ProxyProfile,
        routing: RoutingSettings,
        appSettings: AppSettings = AppSettings(),
        profiles: List<ProxyProfile> = listOf(profile),
        customRules: List<CustomRouteRule> = emptyList(),
        selectedRegionCode: String? = null,
    ): BuiltConfig = buildWithRuntimeDetailed(
        profile = profile,
        routing = routing,
        appSettings = appSettings,
        profiles = profiles,
        customRules = customRules,
        runtimeValues = ConfigRuntimeValues.create(appSettings.proxyPort),
        selectedRegionCode = selectedRegionCode,
    )

    fun buildWithRuntime(
        profile: ProxyProfile,
        routing: RoutingSettings,
        appSettings: AppSettings = AppSettings(),
        profiles: List<ProxyProfile> = listOf(profile),
        customRules: List<CustomRouteRule> = emptyList(),
        runtimeValues: ConfigRuntimeValues,
        selectedRegionCode: String? = null,
    ): String = buildWithRuntimeDetailed(
        profile = profile,
        routing = routing,
        appSettings = appSettings,
        profiles = profiles,
        customRules = customRules,
        runtimeValues = runtimeValues,
        selectedRegionCode = selectedRegionCode,
    ).config

    fun buildWithRuntimeDetailed(
        profile: ProxyProfile,
        routing: RoutingSettings,
        appSettings: AppSettings = AppSettings(),
        profiles: List<ProxyProfile> = listOf(profile),
        customRules: List<CustomRouteRule> = emptyList(),
        runtimeValues: ConfigRuntimeValues,
        selectedRegionCode: String? = null,
    ): BuiltConfig {
        val distinctProfiles = profiles.distinctBy { it.id }
        val selectedRegion = RegionCatalog.normalizeCode(selectedRegionCode)
            ?.let { code ->
                RegionCatalog.regionGroups(distinctProfiles)
                    .firstOrNull { it.code == code && it.profiles.isNotEmpty() }
            }
        val enabledCustomRules: List<CustomRouteRule> = if (routing.mode == RoutingMode.RULES) {
            customRules.filter { it.enabled }
        } else {
            emptyList()
        }
        val profileTags = LinkedHashMap<String, String>()
        val nodeOutbounds = mutableListOf<JSONObject>()
        val proxy: JSONObject
        if (selectedRegion != null) {
            distinctProfiles.forEach { node ->
                val sanitized = runCatching {
                    OutboundSanitizer.sanitizeCached(node.outbound)
                }.getOrNull() ?: return@forEach
                val tag = profileNodeTag(node.id)
                val outbound = sanitized.outbound
                    .put("tag", tag)
                    .applyBootstrapDomainResolver(sanitized.domainStrategy)
                profileTags[node.id] = tag
                nodeOutbounds += outbound
            }
            // urltest 在首次测速完成前直接使用列表首个成员，先按已知延迟排序避免落到失效节点。
            val regionTags = selectedRegion.profiles
                .sortedWith(
                    compareBy<ProxyProfile> { it.latencyMs == null }
                        .thenBy { it.latencyMs ?: Int.MAX_VALUE },
                )
                .mapNotNull { profileTags[it.id] }
            require(regionTags.isNotEmpty()) { "所选地区没有可用节点" }
            proxy = urlTestOutbound(regionTags)
        } else {
            val sanitizedProxy = OutboundSanitizer.sanitizeCached(profile.outbound)
            proxy = sanitizedProxy.outbound
                .put("tag", "proxy")
                .applyBootstrapDomainResolver(sanitizedProxy.domainStrategy)
            val referencedProfileIds = mutableSetOf<String>()
            enabledCustomRules.forEach { customRule ->
                val manualTargetId = customRule.targetProfileId?.trim().orEmpty()
                if (!RouteTargetResolver.isDirectTarget(manualTargetId) &&
                    manualTargetId.isNotEmpty() &&
                    manualTargetId != profile.id
                ) {
                    referencedProfileIds += manualTargetId
                }
            }
            distinctProfiles.forEach { node ->
                if (node.id == profile.id || node.id !in referencedProfileIds) return@forEach
                val sanitized = runCatching {
                    OutboundSanitizer.sanitizeCached(node.outbound)
                }.getOrNull() ?: return@forEach
                val tag = profileNodeTag(node.id)
                val outbound = sanitized.outbound
                    .put("tag", tag)
                    .applyBootstrapDomainResolver(sanitized.domainStrategy)
                profileTags[node.id] = tag
                nodeOutbounds += outbound
            }
        }
        val outbounds = JSONArray()
            .put(proxy)
            .put(
                JSONObject()
                    .put("type", "direct")
                    .put("tag", "direct")
                    .put("domain_resolver", "dns-direct"),
            )
        nodeOutbounds.forEach(outbounds::put)

        val rules = JSONArray()
        val ruleSets = JSONArray()
        fun addRemoteRuleSet(
            tag: String,
            url: String,
            format: String = "binary",
            initialFile: String? = null,
        ) {
            val exists = (0 until ruleSets.length()).any {
                ruleSets.getJSONObject(it).optString("tag") == tag
            }
            if (!exists) {
                ruleSets.put(remoteRuleSet(tag, url, format, initialFile))
            }
        }

        rules.put(
            JSONObject()
                .put("action", "sniff")
                .put("sniffer", JSONArray(listOf("http", "tls", "stun", "quic", "dns")))
                .put("timeout", "100ms"),
        )
        rules.put(JSONObject().put("port", 53).put("action", "hijack-dns"))
        rules.put(JSONObject().put("protocol", "dns").put("action", "hijack-dns"))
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
        if (routing.mode == RoutingMode.RULES && routing.blockAds) {
            rules.put(
                JSONObject()
                    .put("rule_set", "ads")
                    .put("action", "reject"),
            )
            addRemoteRuleSet(
                tag = "ads",
                url = RuleSources.ads,
                initialFile = "geosite-category-ads-all.srs",
            )
        }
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
            if (routing.mode == RoutingMode.RULES) {
                rules.put(ruleSetRule("dns-private", "direct"))
            }
        }
        if (routing.mode != RoutingMode.DIRECT) {
            rules.put(
                JSONObject()
                    .put("ip_cidr", JSONArray(listOf("8.218.1.244/32")))
                    .put("outbound", "direct"),
            )
        }
        rules.put(JSONObject().put("network", "icmp").put("action", "resolve"))
        rules.put(JSONObject().put("network", "icmp").put("outbound", "direct"))
        if (routing.mode == RoutingMode.RULES) {
            addRemoteRuleSet(
                tag = "cn-domain",
                url = RuleSources.chinaDomains,
                initialFile = "geosite-cn.srs",
            )
            addRemoteRuleSet(
                tag = "bilibili",
                url = RuleSources.bilibili,
                initialFile = "geosite-bilibili.srs",
            )
            addRemoteRuleSet(
                tag = "cn-ip",
                url = RuleSources.chinaIp,
                initialFile = "geoip-cn.srs",
            )
            addRemoteRuleSet(
                "dns-private",
                RuleSources.privateDomains,
                initialFile = "geosite-private.srs",
            )
            addRemoteRuleSet(
                "dns-ms-cn",
                RuleSources.microsoftCn,
                initialFile = "geosite-microsoft@cn.srs",
            )
            addRemoteRuleSet(
                "dns-fake-cn",
                RuleSources.fakeIpFilterCn,
                format = "source",
                initialFile = "fakeipfilter-cn.json",
            )
            addRemoteRuleSet(
                "dns-fake-foreign",
                RuleSources.fakeIpFilterNotCn,
                format = "source",
                initialFile = "fakeipfilter-!cn.json",
            )
            addRemoteRuleSet(
                "dns-not-cn",
                RuleSources.geolocationNotCn,
                initialFile = "geosite-geolocation-!cn.srs",
            )

            if (routing.chinaDomains) {
                // Reference-profile CN exceptions must win over the broader
                // Microsoft custom-rule category below.
                rules.put(ruleSetRule("dns-ms-cn", "direct"))
            }

            rules.put(
                JSONObject()
                    .put("domain_suffix", JSONArray(bilibiliSupplementaryDomains))
                    .put("outbound", "direct"),
            )
            rules.put(
                JSONObject()
                    .put("inbound", JSONArray(listOf("mixed-in")))
                    .put("action", "resolve"),
            )
            // Only YouTube QUIC is rejected so playback falls back to TCP.
            // Explicit direct rules above intentionally bypass this guard.
            if (routing.blockQuic) {
                addRemoteRuleSet(
                    tag = "youtube",
                    url = RuleSources.youtube,
                    initialFile = "geosite-youtube.srs",
                )
                rules.put(
                    JSONObject()
                        .put("type", "logical")
                        .put("mode", "and")
                        .put(
                            "rules",
                            JSONArray()
                                .put(JSONObject().put("rule_set", "youtube"))
                                .put(JSONObject().put("protocol", JSONArray(listOf("quic")))),
                        )
                        .put("action", "reject")
                        .put("no_drop", true),
                )
            }
            enabledCustomRules.forEach { customRule ->
                val manualTargetId = customRule.targetProfileId?.trim().orEmpty()
                val outboundTag = when {
                    RouteTargetResolver.isDirectTarget(manualTargetId) -> "direct"
                    manualTargetId.isEmpty() -> "proxy"
                    else -> profileTags[manualTargetId] ?: "proxy"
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
            if (routing.googlePlay) {
                rules.put(
                    JSONObject()
                        .put("domain_suffix", JSONArray(googlePlayDomains))
                        .put("outbound", "proxy"),
                )
            }
            rules.put(ruleSetRule("dns-not-cn", "proxy"))
            // Broad location-based fallbacks stay at the bottom so explicit
            // and user-defined rules can take precedence.
            if (routing.chinaDomains) {
                rules.put(ruleSetRule("cn-domain", "direct"))
            }
            if (routing.chinaIp) {
                rules.put(ruleSetRule("cn-ip", "direct"))
            }
        }

        val finalOutbound = when (routing.mode) {
            RoutingMode.RULES -> "proxy"
            RoutingMode.GLOBAL -> "proxy"
            RoutingMode.DIRECT -> "direct"
        }
        val dnsOptions = buildDnsOptions(appSettings, routing)
        val route = JSONObject()
            .put("rules", rules)
            .put("final", finalOutbound)
            .put("auto_detect_interface", true)
            .put("default_http_client", "rule-download")
            .put("default_domain_resolver", "dns-direct")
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
            .put(
                "http_clients",
                JSONArray().put(
                    JSONObject()
                        .put("tag", "rule-download")
                        .put("detour", "proxy"),
                ),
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
                            .put("path", "cache.db")
                            .put("store_dns", true)
                            .put("store_fakeip", true),
                    )
                    .put(
                        "clash_api",
                        JSONObject()
                            .put(
                                "external_controller",
                                "127.0.0.1:${runtimeValues.clashApiPort}",
                            )
                            .put("secret", runtimeValues.clashApiSecret),
                    ),
            )
        return BuiltConfig(
            config = config.toString(),
            outboundTagsByProfileId = if (selectedRegion != null) {
                LinkedHashMap(profileTags)
            } else {
                LinkedHashMap<String, String>().apply {
                    put(profile.id, "proxy")
                    putAll(profileTags)
                }
            },
        )
    }

    /**
     * Stable fingerprint of every input that affects the generated runtime
     * config. UI-only preferences (theme, sorting, latency, favorites) are
     * intentionally excluded so changing them never reports a restart.
     */
    fun configFingerprint(snapshot: UiSnapshot): String {
        val profile = snapshot.selectedProfile
        val region = snapshot.selectedRegionGroup
        val settings = snapshot.settings
        val distinctProfiles = snapshot.profiles.distinctBy { it.id }
        return buildString {
            if (region != null) {
                append("region:").append(region.code).append('\u0000')
                region.profiles.forEach { append(it.id).append('|') }
                append('\u0000')
                distinctProfiles.forEach { node ->
                    append(node.id).append('|')
                    append(node.outbound).append('\u0000')
                }
            } else {
                append(profile?.id.orEmpty()).append('\u0000')
                append(profile?.outbound.orEmpty()).append('\u0000')
            }
            append(snapshot.routing).append('\u0000')
            append(settings.runtimeMode).append('|')
            append(settings.tunImplementation).append('|')
            append(settings.ipv6Enabled).append('|')
            append(settings.allowLan).append('|')
            append(settings.proxyPort).append('|')
            append(settings.appProxyMode).append('|')
            append(settings.appPackages.sorted().joinToString(",")).append('|')
            append(settings.directDns).append('|')
            append(settings.remoteDns).append('\u0000')
            if (snapshot.routing.mode == RoutingMode.RULES && profile != null) {
                snapshot.customRules.filter { it.enabled }.forEach { rule ->
                    append(rule.id).append('|')
                    append(rule.localPath).append('|')
                    append(rule.format.name).append('|')
                    append(rule.updatedAt).append('|')
                    val manualTargetId = rule.targetProfileId?.trim().orEmpty()
                    if (RouteTargetResolver.isDirectTarget(manualTargetId)) {
                        append("direct").append('\u0000')
                    } else if (manualTargetId.isEmpty()) {
                        append("proxy").append('\u0000')
                    } else {
                        val target = distinctProfiles.firstOrNull { it.id == manualTargetId }
                        append(target?.id ?: manualTargetId).append('|')
                        append(target?.outbound.orEmpty()).append('\u0000')
                    }
                }
            }
        }
    }

    private fun ruleSetRule(tag: String, outbound: String): JSONObject = JSONObject()
        .put("rule_set", tag)
        .put("outbound", outbound)

    private fun remoteRuleSet(
        tag: String,
        url: String,
        format: String = "binary",
        initialFile: String? = null,
    ): JSONObject = JSONObject()
        .put("type", "remote")
        .put("tag", tag)
        .put("format", format)
        .put("url", url)
        .apply {
            if (!initialFile.isNullOrBlank()) {
                put("initial_path", "rules/$initialFile")
            }
        }
        .put("update_interval", "7d")

    private fun JSONObject.applyBootstrapDomainResolver(domainStrategy: String?): JSONObject =
        if (domainStrategy == null) {
            put("domain_resolver", "dns-bootstrap")
        } else {
            put(
                "domain_resolver",
                JSONObject()
                    .put("server", "dns-bootstrap")
                    .put("strategy", domainStrategy),
            )
        }

    fun dnsValidationError(value: String): String? = try {
        buildDnsServer(
            value = value,
            tag = "dns-validation",
            detour = null,
            bootstrapResolver = "dns-local",
        )
        null
    } catch (error: IllegalArgumentException) {
        error.message ?: "DNS 地址格式不正确"
    }

    private fun buildDnsOptions(
        appSettings: AppSettings,
        routing: RoutingSettings,
    ): JSONObject {
        val fakeIpEnabled =
            appSettings.runtimeMode == RuntimeMode.VPN && routing.mode != RoutingMode.DIRECT
        val localServer = JSONObject()
            .put("type", "local")
            .put("tag", "dns-local")
        val bootstrapServer = buildDnsServer(
            value = "https://223.5.5.5/dns-query",
            tag = "dns-bootstrap",
            detour = null,
            bootstrapResolver = "dns-local",
        )
        val directServer = buildDnsServer(
            value = appSettings.directDns,
            tag = "dns-direct",
            detour = null,
            bootstrapResolver = "dns-bootstrap",
        )
        val remoteServer = buildDnsServer(
            value = appSettings.remoteDns,
            tag = "dns-remote",
            detour = if (routing.mode == RoutingMode.DIRECT) null else "proxy",
            bootstrapResolver = "dns-bootstrap",
        )
        val servers = JSONArray()
            .put(localServer)
            .put(bootstrapServer)
            .put(directServer)
            .put(remoteServer)
        if (fakeIpEnabled) {
            servers.put(
                JSONObject()
                    .put("type", "fakeip")
                    .put("tag", "dns-fake")
                    .put("inet4_range", "198.19.0.0/16")
                    .apply {
                        if (appSettings.ipv6Enabled) {
                            put("inet6_range", "fc00::/18")
                        }
                    },
            )
        }
        val rules = JSONArray()
        rules.put(
            JSONObject()
                .put("query_type", JSONArray(listOf("HTTPS", "SVCB")))
                .put("action", "reject"),
        )
        if (routing.bypassLan || routing.mode == RoutingMode.DIRECT) {
            rules.put(
                JSONObject()
                    .put("domain_suffix", JSONArray(localDomainSuffixes))
                    .put("action", "route")
                    .put("server", "dns-local"),
            )
        }
        val finalResolver = when (routing.mode) {
            RoutingMode.DIRECT -> "dns-direct"
            RoutingMode.GLOBAL -> {
                if (fakeIpEnabled) {
                    rules.put(
                        JSONObject()
                            .put("query_type", JSONArray(listOf("A", "AAAA")))
                            .put("action", "route")
                            .put("server", "dns-fake")
                            .put("rewrite_ttl", 1),
                    )
                }
                "dns-remote"
            }
            RoutingMode.RULES -> {
                val forcedRemoteDomains = if (routing.googlePlay) {
                    forcedRemoteDnsDomains + googlePlayDomains
                } else {
                    forcedRemoteDnsDomains
                }.distinct()
                rules.put(
                    JSONObject()
                        .put("domain_suffix", JSONArray(forcedRemoteDomains))
                        .put("action", "route")
                        .put("server", "dns-remote"),
                )
                rules.put(
                    JSONObject()
                        .put("domain_suffix", JSONArray(bilibiliSupplementaryDomains))
                        .put("action", "route")
                        .put("server", "dns-direct"),
                )
                val directRuleSets = buildList {
                    add("bilibili")
                    add("dns-fake-cn")
                    add("cn-domain")
                    add("dns-ms-cn")
                    if (routing.bypassLan) add("dns-private")
                }
                rules.put(
                    JSONObject()
                        .put("rule_set", JSONArray(directRuleSets))
                        .put("action", "route")
                        .put("server", "dns-direct"),
                )
                rules.put(
                    JSONObject()
                        .put("rule_set", "dns-fake-foreign")
                        .put("action", "route")
                        .put("server", "dns-remote"),
                )
                rules.put(
                    JSONObject()
                        .put("type", "logical")
                        .put("mode", "and")
                        .put(
                            "rules",
                            JSONArray()
                                .put(
                                    JSONObject()
                                        .put("query_type", JSONArray(listOf("A", "AAAA"))),
                                )
                                .put(
                                    JSONObject()
                                        .put("rule_set", "dns-not-cn")
                                        .put("invert", true),
                                ),
                        )
                        .put("action", "evaluate")
                        .put("server", "dns-remote")
                        .put("client_subnet", "223.5.5.0/24")
                        .put("timeout", "2s"),
                )
                rules.put(
                    JSONObject()
                        .put("match_response", true)
                        .put("rule_set", "cn-ip")
                        .put("action", "route")
                        .put("server", "dns-direct"),
                )
                if (fakeIpEnabled) {
                    rules.put(
                        JSONObject()
                            .put("query_type", JSONArray(listOf("A", "AAAA")))
                            .put("action", "route")
                            .put("server", "dns-fake")
                            .put("rewrite_ttl", 1),
                    )
                }
                "dns-remote"
            }
        }
        return JSONObject()
            .put("servers", servers)
            .put("rules", rules)
            .put("final", finalResolver)
            .put(
                "strategy",
                if (appSettings.ipv6Enabled) "prefer_ipv4" else "ipv4_only",
            )
            .put("cache_capacity", 8192)
            .put("optimistic", JSONObject().put("enabled", true))
            .put("reverse_mapping", true)
    }

    private fun buildDnsServer(
        value: String,
        tag: String,
        detour: String?,
        bootstrapResolver: String,
    ): JSONObject {
        val detourTag = detour?.trim()?.takeIf {
            it.isNotEmpty() && !it.equals("direct", ignoreCase = true)
        }
        val normalized = value.trim().ifBlank { "local" }
        if (normalized.equals("local", ignoreCase = true)) {
            return JSONObject()
                .put("type", "local")
                .put("tag", tag)
        }
        val withScheme = if ("://" in normalized) normalized else "udp://$normalized"
        val uri = runCatching { URI(withScheme) }
            .getOrElse { throw IllegalArgumentException("DNS 地址格式不正确：$value") }
        val host = uri.host ?: throw IllegalArgumentException("DNS 地址缺少主机：$value")
        val server = JSONObject()
            .put("tag", tag)
            .put("server", host.removeSurrounding("[", "]"))
            .apply {
                detourTag?.let { put("detour", it) }
            }
        val explicitPort = uri.port
        if (explicitPort != -1) {
            require(explicitPort in 1..65535) {
                "DNS 端口必须在 1-65535 之间：$value"
            }
            server.put("server_port", explicitPort)
        }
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

    private val forcedRemoteDnsDomains = listOf(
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

    private val bilibiliSupplementaryDomains = listOf(
        "szbdyd.com",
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

    private fun urlTestOutbound(memberTags: List<String>): JSONObject = JSONObject()
        .put("type", "urltest")
        .put("tag", "proxy")
        .put("outbounds", JSONArray(memberTags))
        .put("url", URL_TEST_PROBE_URL)
        .put("interval", "3m")
        .put("tolerance", 50)
        .put("idle_timeout", "30m")

    private const val URL_TEST_PROBE_URL = "https://www.gstatic.com/generate_204"

    private fun isIpAddress(value: String): Boolean {
        if (value.contains(':')) {
            return value.matches(Regex("""[0-9a-fA-F:]+"""))
        }
        val parts = value.split('.')
        return parts.size == 4 && parts.all { part ->
            part.toIntOrNull()?.let { it in 0..255 } == true
        }
    }

    internal fun findAvailablePort(excludedPort: Int): Int {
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
