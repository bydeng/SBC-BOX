package io.singbox.compose.data

import org.json.JSONArray
import org.json.JSONObject

object ConfigBuilder {
    fun build(
        profile: ProxyProfile,
        routing: RoutingSettings,
        appSettings: AppSettings = AppSettings(),
        profiles: List<ProxyProfile> = listOf(profile),
        customRules: List<CustomRouteRule> = emptyList(),
    ): String {
        val proxy = JSONObject(profile.outbound).put("tag", "proxy")
        val outbounds = JSONArray()
            .put(proxy)
            .put(JSONObject().put("type", "direct").put("tag", "direct"))
            .put(JSONObject().put("type", "block").put("tag", "block"))

        val rules = JSONArray()
            .put(JSONObject().put("action", "sniff"))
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
            val customOutboundTags = mutableMapOf<String, String>()
            customRules.filter { it.enabled }.forEach { customRule ->
                val target = RouteTargetResolver.resolve(customRule, profiles, profile) ?: profile
                val outboundTag = if (target.id == profile.id) {
                    "proxy"
                } else {
                    customOutboundTags.getOrPut(target.id) {
                        val tag = "node-${target.id.replace("-", "")}"
                        outbounds.put(JSONObject(target.outbound).put("tag", tag))
                        tag
                    }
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
            if (routing.blockQuic) {
                rules.put(
                    JSONObject()
                        .put("protocol", "quic")
                        .put("outbound", "block"),
                )
            }
            if (routing.blockAds) {
                rules.put(ruleSetRule("ads", "block"))
                ruleSets.put(
                    remoteRuleSet(
                        tag = "ads",
                        url = "https://raw.githubusercontent.com/SagerNet/sing-geosite/rule-set/geosite-category-ads-all.srs",
                        initialFile = "geosite-category-ads-all.srs",
                    ),
                )
            }
            if (routing.googlePlay) {
                rules.put(
                    JSONObject()
                        .put("domain_suffix", JSONArray(listOf("googleapis.cn")))
                        .put("outbound", "proxy"),
                )
            }
            if (routing.chinaDomains) {
                rules.put(ruleSetRule("cn-domain", "direct"))
                ruleSets.put(
                    remoteRuleSet(
                        tag = "cn-domain",
                        url = "https://raw.githubusercontent.com/SagerNet/sing-geosite/rule-set/geosite-cn.srs",
                        initialFile = "geosite-cn.srs",
                    ),
                )
            }
            if (routing.chinaIp) {
                rules.put(ruleSetRule("cn-ip", "direct"))
                ruleSets.put(
                    remoteRuleSet(
                        tag = "cn-ip",
                        url = "https://raw.githubusercontent.com/SagerNet/sing-geoip/rule-set/geoip-cn.srs",
                        initialFile = "geoip-cn.srs",
                    ),
                )
            }
        }

        val finalOutbound = when (routing.mode) {
            RoutingMode.RULES -> "proxy"
            RoutingMode.GLOBAL -> "proxy"
            RoutingMode.DIRECT -> "direct"
        }
        val route = JSONObject()
            .put("rules", rules)
            .put("final", finalOutbound)
            .put("auto_detect_interface", true)
        if (ruleSets.length() > 0) route.put("rule_set", ruleSets)
        if (routing.mode == RoutingMode.RULES) {
            route.put("default_domain_resolver", "dns-local")
        }

        val tunInbound = JSONObject()
            .put("type", "tun")
            .put("tag", "tun-in")
            .put(
                "address",
                JSONArray(listOf("172.19.0.1/30", "fdfe:dcba:9876::1/126")),
            )
            .put("mtu", 9000)
            .put("auto_route", true)
            .put("strict_route", true)
            .put("stack", "gvisor")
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

        val config = JSONObject()
            .put(
                "log",
                JSONObject()
                    .put("level", "warn")
                    .put("timestamp", true),
            )
            .put(
                "dns",
                JSONObject()
                    .put(
                        "servers",
                        JSONArray().put(
                            JSONObject()
                                .put("type", "local")
                                .put("tag", "dns-local"),
                        ),
                    )
                    .put("final", "dns-local")
                    .put("strategy", "prefer_ipv4"),
            )
            .put("inbounds", JSONArray().put(tunInbound))
            .put("outbounds", outbounds)
            .put("route", route)
            .put(
                "experimental",
                JSONObject().put(
                    "cache_file",
                    JSONObject()
                        .put("enabled", true)
                        .put("path", "cache.db"),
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
}
