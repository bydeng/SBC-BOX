package io.singbox.compose.data

object RouteTargetResolver {
    const val DIRECT_TARGET = "__direct__"

    fun isDirectTarget(value: String?): Boolean = value?.trim() == DIRECT_TARGET

    fun isDirect(rule: CustomRouteRule): Boolean = isDirectTarget(rule.targetProfileId)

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
        if (isDirect(rule)) return null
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
        if (isDirect(rule)) return "直连"
        val manualTargetId = rule.targetProfileId?.trim().orEmpty()
        if (manualTargetId.isEmpty()) return "跟随主节点"
        return profiles.firstOrNull { it.id == manualTargetId }?.name
            ?: "主节点（原节点不可用）"
    }
}
