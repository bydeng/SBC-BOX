package io.singbox.compose.ui

import io.singbox.compose.data.ConfigBuilder
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.ProxyType
import io.singbox.compose.data.RouteTargetResolver
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.RoutingSettings
import io.singbox.compose.data.RuleSetFormat
import io.singbox.compose.ui.transit.TransitFinalTarget
import io.singbox.compose.ui.transit.TransitRuleOrder
import io.singbox.compose.ui.transit.TransitRuleStep
import io.singbox.compose.ui.transit.transitFinalTarget
import io.singbox.compose.ui.transit.transitStepAllowed
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 分流页线路的先后顺序必须和 ConfigBuilder 写给内核的 route.rules 一致；
 * 内核里调整规则位置或模式适用范围时，这个测试会失败。
 */
class TransitRoutingModelTest {
    @Test
    fun ruleOrderMatchesGeneratedConfigForRulesMode() {
        val config = buildConfig(RoutingSettings(mode = RoutingMode.RULES))
        assertEquals(expectedOrder(customRuleCount = 0), classifyRules(config))
    }

    @Test
    fun customRulesSitBetweenYoutubeQuicAndGooglePlay() {
        val config = buildConfig(
            RoutingSettings(mode = RoutingMode.RULES),
            customRules = listOf(
                customRule("custom-a", "YouTube", "node-2"),
                customRule("custom-b", "哔哩哔哩", RouteTargetResolver.DIRECT_TARGET),
            ),
        )
        val kinds = classifyRules(config)
        assertEquals(expectedOrder(customRuleCount = 2), kinds)
        assertEquals(TransitRuleStep.CUSTOM, kinds[3])
        assertEquals(
            2,
            config.getJSONObject("route").getJSONArray("rules")
                .objects()
                .count { it.optString("rule_set").startsWith("custom-") },
        )
    }

    @Test
    fun onlyAdsAndLanExistInGlobalModeWithLanLastAmongAdjustable() {
        val config = buildConfig(RoutingSettings(mode = RoutingMode.GLOBAL))
        assertEquals(listOf(TransitRuleStep.LAN), classifyRules(config))
        assertEquals("proxy", config.getJSONObject("route").getString("final"))
        assertEquals(TransitFinalTarget.PROXY, transitFinalTarget(RoutingMode.GLOBAL))
    }

    @Test
    fun directModeOnlyKeepsLanRuleAndFinalIsDirect() {
        val config = buildConfig(RoutingSettings(mode = RoutingMode.DIRECT))
        assertEquals(listOf(TransitRuleStep.LAN), classifyRules(config))
        assertEquals("direct", config.getJSONObject("route").getString("final"))
        assertEquals(TransitFinalTarget.DIRECT, transitFinalTarget(RoutingMode.DIRECT))
    }

    @Test
    fun rulesModeFinalFollowsMainNode() {
        val config = buildConfig(RoutingSettings(mode = RoutingMode.RULES))
        assertEquals("proxy", config.getJSONObject("route").getString("final"))
        assertEquals(TransitFinalTarget.PROXY, transitFinalTarget(RoutingMode.RULES))
    }

    @Test
    fun stepAllowedDependsOnRoutingMode() {
        TransitRuleStep.entries.forEach { step ->
            assertTrue(transitStepAllowed(step, RoutingMode.RULES))
        }
        listOf(RoutingMode.GLOBAL, RoutingMode.DIRECT).forEach { mode ->
            TransitRuleStep.entries.forEach { step ->
                if (step == TransitRuleStep.LAN) {
                    assertTrue(transitStepAllowed(step, mode))
                } else {
                    assertFalse("$step 在 $mode 下不应生效", transitStepAllowed(step, mode))
                }
            }
        }
    }

    /** 没有自定义规则时配置里不会出现 CUSTOM 这一步；每条启用的自定义规则各占一个位置。 */
    private fun expectedOrder(customRuleCount: Int): List<TransitRuleStep> =
        TransitRuleOrder.flatMap { step ->
            if (step == TransitRuleStep.CUSTOM) {
                List(customRuleCount) { TransitRuleStep.CUSTOM }
            } else {
                listOf(step)
            }
        }

    private fun buildConfig(
        routing: RoutingSettings,
        customRules: List<CustomRouteRule> = emptyList(),
    ): JSONObject {
        val selected = sampleProfile("node-1", "socks")
        val other = sampleProfile("node-2", "socks").copy(
            host = "other.example.com",
            outbound = """{"type":"socks","server":"other.example.com","server_port":1080}""",
        )
        val built = ConfigBuilder.buildDetailed(
            profile = selected,
            routing = routing,
            profiles = listOf(selected, other),
            customRules = customRules,
        )
        return JSONObject(built.config)
    }

    private fun customRule(
        id: String,
        name: String,
        targetProfileId: String,
    ): CustomRouteRule = CustomRouteRule(
        id = id,
        name = name,
        sourceUrl = "https://example.com/$id.srs",
        localPath = "/tmp/$id.srs",
        format = RuleSetFormat.BINARY,
        targetProfileId = targetProfileId,
    )

    /** 把 route.rules 里属于分流页线路的规则按出现顺序归类。 */
    private fun classifyRules(config: JSONObject): List<TransitRuleStep> {
        val rules = config.getJSONObject("route").getJSONArray("rules")
        val result = mutableListOf<TransitRuleStep>()
        for (index in 0 until rules.length()) {
            val rule = rules.getJSONObject(index)
            val kind = classify(rule) ?: continue
            result += kind
        }
        return result
    }

    private fun classify(rule: JSONObject): TransitRuleStep? {
        val action = rule.optString("action")
        val ruleSet = rule.optString("rule_set")
        if (action == "sniff" || action == "hijack-dns" || action == "resolve") return null
        if (rule.has("ip_version")) return null
        if (rule.optBoolean("ip_is_private")) return TransitRuleStep.LAN
        if (rule.optString("network") == "icmp") return null
        if (rule.has("inbound")) return null
        if (rule.optString("type") == "logical") {
            val nested = rule.optJSONArray("rules")?.objects().orEmpty()
            val involvesYoutube = nested.any { it.optString("rule_set") == "youtube" }
            return if (involvesYoutube && action == "reject") TransitRuleStep.YOUTUBE_QUIC else null
        }
        if (ruleSet == "ads") return TransitRuleStep.ADS
        if (ruleSet.startsWith("custom-")) return TransitRuleStep.CUSTOM
        if (ruleSet == "cn-domain") return TransitRuleStep.CHINA_DOMAIN
        if (ruleSet == "cn-ip") return TransitRuleStep.CHINA_IP
        if (ruleSet.isNotBlank()) return null
         val suffixes = rule.optJSONArray("domain_suffix")?.strings().orEmpty()
        if ("googleapis.com" in suffixes) return TransitRuleStep.GOOGLE_PLAY
        // 局域网本地域名后缀、哔哩哔哩补充域名等与线路行无关的直连规则。
        return null
    }

    private fun sampleProfile(id: String, type: String): ProxyProfile = ProxyProfile(
        id = id,
        name = "Test",
        type = ProxyType.SOCKS,
        host = "example.com",
        port = 1080,
        outbound = """{"type":"$type","server":"example.com","server_port":1080}""",
    )
}

private fun JSONArray.objects(): List<JSONObject> =
    (0 until length()).map { getJSONObject(it) }

private fun JSONArray.strings(): List<String> =
    (0 until length()).map { optString(it) }
