package io.singbox.compose.data

import org.json.JSONObject

enum class ProxyType(val label: String) {
    VLESS("VLESS"),
    VMESS("VMess"),
    TROJAN("Trojan"),
    SHADOWSOCKS("Shadowsocks"),
    SOCKS("SOCKS"),
    HTTP("HTTP"),
    HYSTERIA2("Hysteria2"),
    TUIC("TUIC"),
    WIREGUARD("WireGuard"),
    CUSTOM("自定义"),
}

data class ProxyProfile(
    val id: String,
    val name: String,
    val type: ProxyType,
    val host: String,
    val port: Int,
    val outbound: String,
    val sourceUri: String? = null,
    val latencyMs: Int? = null,
    val favorite: Boolean = false,
    val subscriptionId: String? = null,
    val addedAt: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("type", type.name)
        .put("host", host)
        .put("port", port)
        .put("outbound", outbound)
        .put("sourceUri", sourceUri)
        .put("latencyMs", latencyMs)
        .put("favorite", favorite)
        .put("subscriptionId", subscriptionId)
        .put("addedAt", addedAt)

    companion object {
        fun fromJson(value: JSONObject): ProxyProfile = ProxyProfile(
            id = value.getString("id"),
            name = value.optString("name", "未命名节点"),
            type = runCatching {
                ProxyType.valueOf(value.optString("type", ProxyType.CUSTOM.name))
            }.getOrDefault(ProxyType.CUSTOM),
            host = value.optString("host"),
            port = value.optInt("port"),
            outbound = value.getString("outbound"),
            sourceUri = value.optString("sourceUri").takeIf { it.isNotBlank() },
            latencyMs = value.optInt("latencyMs", 0).takeIf { it > 0 },
            favorite = value.optBoolean("favorite", false),
            subscriptionId = value.optString("subscriptionId").takeIf { it.isNotBlank() },
            addedAt = value.optLong("addedAt", System.currentTimeMillis()),
        )
    }
}

data class SubscriptionGroup(
    val id: String,
    val name: String,
    val url: String,
    val addedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = addedAt,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("url", url)
        .put("addedAt", addedAt)
        .put("updatedAt", updatedAt)

    companion object {
        fun fromJson(value: JSONObject): SubscriptionGroup = SubscriptionGroup(
            id = value.getString("id"),
            name = value.optString("name", "订阅"),
            url = value.getString("url"),
            addedAt = value.optLong("addedAt", System.currentTimeMillis()),
            updatedAt = value.optLong("updatedAt", System.currentTimeMillis()),
        )
    }
}

data class SubscriptionDraft(
    val name: String,
    val url: String,
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class ThemeStyle {
    MORANDI,
    SEA_GLASS,
    HANDMADE,
    TRANSIT,
}

enum class NodeSortOrder(val label: String) {
    LATENCY("延迟"),
    REGION("地区"),
    NAME("名字"),
}

enum class RoutingMode {
    RULES,
    GLOBAL,
    DIRECT,
}

enum class AppProxyMode {
    ALL,
    INCLUDE,
    EXCLUDE,
}

enum class RuntimeMode {
    VPN,
    PROXY,
}

enum class TunImplementation {
    GVISOR,
    SYSTEM,
    MIXED,
}

object DnsDefaults {
    const val DIRECT_DNS = "https://223.5.5.5/dns-query"
    const val REMOTE_DNS = "https://8.8.8.8/dns-query"
    const val LEGACY_DIRECT_DNS = "local"
    const val LEGACY_REMOTE_DNS = "https://1.1.1.1/dns-query"
    const val POLICY_VERSION = 2
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeStyle: ThemeStyle = ThemeStyle.TRANSIT,
    val quickTileRequested: Boolean = false,
    val allowLan: Boolean = false,
    val proxyPort: Int = AppNetworking.DEFAULT_MIXED_PROXY_PORT,
    val appProxyMode: AppProxyMode = AppProxyMode.INCLUDE,
    val appPackages: Set<String> = ProxyAppDefaults.fallbackPackages,
    val appListAccessConfirmed: Boolean = false,
    val blockedWifiSsids: Set<String> = emptySet(),
    val directDns: String = DnsDefaults.DIRECT_DNS,
    val remoteDns: String = DnsDefaults.REMOTE_DNS,
    val runtimeMode: RuntimeMode = RuntimeMode.VPN,
    val tunImplementation: TunImplementation = TunImplementation.GVISOR,
    val ipv6Enabled: Boolean = false,
    val nodeSortOrder: NodeSortOrder = NodeSortOrder.LATENCY,
)

data class RoutingSettings(
    val mode: RoutingMode = RoutingMode.RULES,
    val bypassLan: Boolean = true,
    val blockQuic: Boolean = true,
    val blockAds: Boolean = true,
    val googlePlay: Boolean = true,
    val chinaDomains: Boolean = true,
    val chinaIp: Boolean = true,
)

enum class RuleSetFormat {
    BINARY,
    SOURCE,
}

data class CustomRouteRule(
    val id: String,
    val name: String,
    val sourceUrl: String,
    val localPath: String,
    val format: RuleSetFormat,
    val targetProfileId: String? = null,
    val enabled: Boolean = true,
    val addedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = addedAt,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("sourceUrl", sourceUrl)
        .put("localPath", localPath)
        .put("format", format.name)
        .put("targetProfileId", targetProfileId)
        .put("enabled", enabled)
        .put("addedAt", addedAt)
        .put("updatedAt", updatedAt)

    companion object {
        fun fromJson(value: JSONObject): CustomRouteRule {
            val addedAt = value.optLong("addedAt", System.currentTimeMillis())
            return CustomRouteRule(
                id = value.getString("id"),
                name = value.optString("name", "自定义规则"),
                sourceUrl = value.optString("sourceUrl"),
                localPath = value.optString("localPath"),
                format = runCatching {
                    RuleSetFormat.valueOf(value.optString("format", RuleSetFormat.BINARY.name))
                }.getOrDefault(RuleSetFormat.BINARY),
                targetProfileId = value.optString("targetProfileId").takeIf { it.isNotBlank() },
                enabled = value.optBoolean("enabled", true),
                addedAt = addedAt,
                updatedAt = value.optLong("updatedAt", addedAt),
            )
        }
    }
}

data class UiSnapshot(
    val profiles: List<ProxyProfile> = emptyList(),
    val selectedProfileId: String? = null,
    val selectedRegionCode: String? = null,
    val settings: AppSettings = AppSettings(),
    val routing: RoutingSettings = RoutingSettings(),
    val customRules: List<CustomRouteRule> = emptyList(),
    val subscriptionName: String = "",
    val subscriptions: List<SubscriptionGroup> = emptyList(),
    val restartRequired: Boolean = false,
) {
    val selectedProfile: ProxyProfile?
        get() = profiles.firstOrNull { it.id == selectedProfileId } ?: profiles.firstOrNull()

    val regionGroups: List<RegionGroup>
        get() = RegionCatalog.regionGroups(profiles)

    val selectedRegionGroup: RegionGroup?
        get() {
            val code = RegionCatalog.normalizeCode(selectedRegionCode) ?: return null
            return regionGroups.firstOrNull { it.code == code && it.profiles.isNotEmpty() }
        }

    val isRegionSelection: Boolean
        get() = selectedRegionGroup != null

    val selectedLineId: String?
        get() = selectedRegionGroup?.let { "region:${it.code}" } ?: selectedProfile?.id

    val selectedLineName: String
        get() = selectedRegionGroup?.let { "${it.displayName} · 自动选择" }
            ?: selectedProfile?.name.orEmpty()
}

data class TrafficSnapshot(
    val uplink: Long = 0,
    val downlink: Long = 0,
)

data class BuiltConfig(
    val config: String,
    val outboundTagsByProfileId: Map<String, String>,
)

data class ConfigBuildResult(
    val config: String,
    val nodeName: String,
    val profileTags: Map<String, String> = emptyMap(),
    val fingerprint: String = "",
) {
    fun toStartRequest(): StartRequest = StartRequest(
        config = config,
        nodeName = nodeName,
        profileTags = profileTags,
    )
}

data class StartRequest(
    val config: String,
    val nodeName: String,
    val profileTags: Map<String, String> = emptyMap(),
)
