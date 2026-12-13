package io.singbox.compose.data

object RouteTargetResolver {
    private val regions = listOf(
        listOf("hk", "hong kong", "香港", "港", "🇭🇰"),
        listOf("us", "united states", "美国", "美", "洛杉矶", "西雅图", "🇺🇸"),
        listOf("jp", "japan", "日本", "东京", "大阪", "🇯🇵"),
        listOf("tw", "taiwan", "台湾", "台北", "🇹🇼"),
        listOf("sg", "singapore", "新加坡", "狮城", "🇸🇬"),
        listOf("kr", "korea", "韩国", "首尔", "🇰🇷"),
        listOf("gb", "uk", "united kingdom", "英国", "伦敦", "🇬🇧"),
        listOf("de", "germany", "德国", "法兰克福", "🇩🇪"),
        listOf("fr", "france", "法国", "巴黎", "🇫🇷"),
        listOf("ca", "canada", "加拿大", "多伦多", "🇨🇦"),
        listOf("au", "australia", "澳大利亚", "悉尼", "🇦🇺"),
    )

    fun resolve(
        rule: CustomRouteRule,
        profiles: List<ProxyProfile>,
        fallback: ProxyProfile?,
    ): ProxyProfile? {
        rule.targetProfileId?.let { targetId ->
            profiles.firstOrNull { it.id == targetId }?.let { return it }
        }
        val ruleText = normalize("${rule.name} ${rule.sourceUrl}")
        val region = regions.firstOrNull { aliases ->
            aliases.any { alias -> containsAlias(ruleText, alias) }
        } ?: return fallback
        return profiles
            .map { profile ->
                val profileText = normalize(profile.name)
                val score = region.count { alias -> containsAlias(profileText, alias) }
                profile to score
            }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
            ?: fallback
    }

    fun targetLabel(
        rule: CustomRouteRule,
        profiles: List<ProxyProfile>,
        fallback: ProxyProfile?,
    ): String {
        val resolved = resolve(rule, profiles, fallback) ?: return "主节点"
        if (rule.targetProfileId != null) return resolved.name
        return if (resolved.id == fallback?.id) {
            "自动 · 主节点"
        } else {
            "自动 · ${resolved.name}"
        }
    }

    private fun normalize(value: String): String = value
        .lowercase()
        .replace('_', ' ')
        .replace('-', ' ')

    private fun containsAlias(text: String, alias: String): Boolean {
        if (alias.length <= 3 && alias.all { it.isLetterOrDigit() }) {
            return Regex("(^|[^a-z0-9])${Regex.escape(alias)}([^a-z0-9]|$)")
                .containsMatchIn(text)
        }
        return text.contains(alias)
    }
}
