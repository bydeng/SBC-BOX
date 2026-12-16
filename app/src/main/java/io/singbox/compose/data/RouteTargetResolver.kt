package io.singbox.compose.data

object RouteTargetResolver {
    /**
     * A rule without an explicit target follows the app's current default
     * node. A manually chosen node is kept by stable profile id and remains
     * fixed until the user changes it back to "follow default".
     */
    fun resolve(
        rule: CustomRouteRule,
        profiles: List<ProxyProfile>,
        fallback: ProxyProfile?,
    ): ProxyProfile? {
        val manualTargetId = rule.targetProfileId?.trim().orEmpty()
        if (manualTargetId.isNotEmpty()) {
            profiles.firstOrNull { it.id == manualTargetId }?.let { return it }
        }
        return fallback
    }

    fun targetLabel(
        rule: CustomRouteRule,
        profiles: List<ProxyProfile>,
        fallback: ProxyProfile?,
    ): String {
        val manualTargetId = rule.targetProfileId?.trim().orEmpty()
        if (manualTargetId.isEmpty()) return "跟随主节点"
        return profiles.firstOrNull { it.id == manualTargetId }?.name
            ?: "主节点（原节点不可用）"
    }
}
