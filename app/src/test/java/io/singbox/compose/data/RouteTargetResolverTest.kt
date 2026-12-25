package io.singbox.compose.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteTargetResolverTest {
    @Test
    fun unmodifiedRuleAlwaysFollowsTheCurrentDefaultNode() {
        val hongKong = profile("hk", "香港 01")
        val singapore = profile("sg", "新加坡 01")
        val tokyo = profile("jp", "日本 东京 01")
        val rule = rule(name = "YouTube JP")

        assertEquals(
            "sg",
            RouteTargetResolver.resolve(
                rule,
                listOf(hongKong, singapore, tokyo),
                singapore,
            )?.id,
        )
        assertEquals(
            "jp",
            RouteTargetResolver.resolve(
                rule,
                listOf(hongKong, singapore, tokyo),
                tokyo,
            )?.id,
        )
        assertEquals(
            "跟随主节点",
            RouteTargetResolver.targetLabel(
                rule,
                listOf(hongKong, singapore, tokyo),
                tokyo,
            ),
        )
    }

    @Test
    fun manualNodeSelectionWinsAndSurvivesJsonRoundTrip() {
        val hongKong = profile("hk", "香港 01")
        val singapore = profile("sg", "新加坡 01")
        val tokyo = profile("jp", "日本 东京 01")
        val selected = rule(name = "AI", targetProfileId = "jp")
        val restored = CustomRouteRule.fromJson(JSONObject(selected.toJson().toString()))

        assertEquals("jp", restored.targetProfileId)
        assertEquals(
            "jp",
            RouteTargetResolver.resolve(
                restored,
                listOf(hongKong, singapore, tokyo),
                singapore,
            )?.id,
        )
        assertEquals(
            "日本 东京 01",
            RouteTargetResolver.targetLabel(
                restored,
                listOf(hongKong, singapore, tokyo),
                singapore,
            ),
        )
    }

    @Test
    fun missingManualNodeFallsBackToDefaultWithoutChangingTheSavedId() {
        val singapore = profile("sg", "新加坡 01")
        val rule = rule(name = "Google", targetProfileId = "removed-node")

        assertEquals(
            "sg",
            RouteTargetResolver.resolve(rule, listOf(singapore), singapore)?.id,
        )
        assertEquals(
            "removed-node",
            rule.targetProfileId,
        )
        assertEquals(
            "主节点（原节点不可用）",
            RouteTargetResolver.targetLabel(rule, listOf(singapore), singapore),
        )
    }

    @Test
    fun directTargetStaysDirectAndSurvivesJsonRoundTrip() {
        val singapore = profile("sg", "新加坡 01")
        val selected = rule(name = "哔哩哔哩", targetProfileId = RouteTargetResolver.DIRECT_TARGET)
        val restored = CustomRouteRule.fromJson(JSONObject(selected.toJson().toString()))

        assertTrue(RouteTargetResolver.isDirect(restored))
        assertNull(RouteTargetResolver.resolve(restored, listOf(singapore), singapore))
        assertEquals(
            "直连",
            RouteTargetResolver.targetLabel(restored, listOf(singapore), singapore),
        )
    }

    private fun rule(
        name: String,
        targetProfileId: String? = null,
    ): CustomRouteRule = CustomRouteRule(
        id = "rule-1",
        name = name,
        sourceUrl = "https://rules.example/rule.srs",
        localPath = "rule.srs",
        format = RuleSetFormat.BINARY,
        targetProfileId = targetProfileId,
    )

    private fun profile(id: String, name: String): ProxyProfile = ProxyProfile(
        id = id,
        name = name,
        type = ProxyType.SOCKS,
        host = "$id.example.com",
        port = 1080,
        outbound = """{"type":"socks","server":"$id.example.com","server_port":1080}""",
    )
}
