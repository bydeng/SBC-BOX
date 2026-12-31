package io.singbox.compose.ui

import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.data.AppSettings
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.RoutingSettings
import io.singbox.compose.data.RuntimeMode
import io.singbox.compose.ui.transit.TransitHomeState
import io.singbox.compose.ui.transit.TransitLineTone
import io.singbox.compose.ui.transit.transitConnectedTitle
import io.singbox.compose.ui.transit.transitDeviceSummary
import io.singbox.compose.ui.transit.transitHomeState
import io.singbox.compose.ui.transit.transitRouteSpec
import io.singbox.compose.ui.transit.transitRouteSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitHomeModelTest {
    @Test
    fun connectedTitleGrowsFromMinutesToHoursToDays() {
        assertEquals("已连接", transitConnectedTitle(-5_000))
        assertEquals("已连接", transitConnectedTitle(0))
        assertEquals("已连接", transitConnectedTitle(59_999))
        assertEquals("已连接 1 分钟", transitConnectedTitle(60_000))
        assertEquals("已连接 14 分钟", transitConnectedTitle(14L * 60_000 + 30_000))
        assertEquals("已连接 59 分钟", transitConnectedTitle(59L * 60_000 + 59_000))
        assertEquals("已连接 1 小时", transitConnectedTitle(3_600_000))
        assertEquals("已连接 2 小时 14 分", transitConnectedTitle((2 * 60 + 14) * 60_000L))
        assertEquals("已连接 23 小时 59 分", transitConnectedTitle(23 * 3_600_000L + 59L * 60_000))
        assertEquals("已连接 1 天", transitConnectedTitle(86_400_000))
        assertEquals("已连接 1 天 3 小时", transitConnectedTitle(27 * 3_600_000L + 59L * 60_000))
    }

    @Test
    fun homeStateFollowsProfileAndConnectionStatus() {
        assertEquals(TransitHomeState.NO_NODES, transitHomeState(VpnStatus.DISCONNECTED, false))
        assertEquals(TransitHomeState.NO_NODES, transitHomeState(VpnStatus.ERROR, false))
        assertEquals(TransitHomeState.DISCONNECTED, transitHomeState(VpnStatus.DISCONNECTED, true))
        assertEquals(TransitHomeState.CONNECTING, transitHomeState(VpnStatus.CONNECTING, true))
        assertEquals(TransitHomeState.CONNECTED, transitHomeState(VpnStatus.CONNECTED, true))
        assertEquals(TransitHomeState.FAILED, transitHomeState(VpnStatus.ERROR, true))
    }

    @Test
    fun ruleModeBranchesToDomesticSitesAndRoutesThroughNode() {
        val spec = transitRouteSpec(
            TransitHomeState.CONNECTED,
            RoutingSettings(mode = RoutingMode.RULES, chinaDomains = true, chinaIp = true),
        )
        assertTrue(spec.hasBranch)
        assertEquals("国内网站直连", spec.branchLabel)
        assertTrue(spec.viaNode)
        assertEquals(TransitLineTone.PROXY, spec.mainTone)
        assertFalse(spec.nodeFailed)
    }

    @Test
    fun ruleModeFallsBackToLanBranchOrNone() {
        val chinaIpOnly = transitRouteSpec(
            TransitHomeState.CONNECTED,
            RoutingSettings(
                mode = RoutingMode.RULES,
                chinaDomains = false,
                chinaIp = true,
                bypassLan = false,
            ),
        )
        assertTrue(chinaIpOnly.hasBranch)
        assertEquals("国内网站直连", chinaIpOnly.branchLabel)

        val lanOnly = transitRouteSpec(
            TransitHomeState.CONNECTED,
            RoutingSettings(
                mode = RoutingMode.RULES,
                chinaDomains = false,
                chinaIp = false,
                bypassLan = true,
            ),
        )
        assertTrue(lanOnly.hasBranch)
        assertEquals("局域网直连", lanOnly.branchLabel)

        val none = transitRouteSpec(
            TransitHomeState.CONNECTED,
            RoutingSettings(
                mode = RoutingMode.RULES,
                chinaDomains = false,
                chinaIp = false,
                bypassLan = false,
            ),
        )
        assertFalse(none.hasBranch)
        assertEquals("", none.branchLabel)
        assertTrue(none.viaNode)
        assertEquals(TransitLineTone.PROXY, none.mainTone)
    }

    @Test
    fun globalModeBranchesOnlyForLan() {
        val withLan = transitRouteSpec(
            TransitHomeState.CONNECTED,
            RoutingSettings(mode = RoutingMode.GLOBAL, bypassLan = true, chinaDomains = true, chinaIp = true),
        )
        assertTrue(withLan.hasBranch)
        assertEquals("局域网直连", withLan.branchLabel)
        assertTrue(withLan.viaNode)
        assertEquals(TransitLineTone.PROXY, withLan.mainTone)

        val withoutLan = transitRouteSpec(
            TransitHomeState.CONNECTED,
            RoutingSettings(mode = RoutingMode.GLOBAL, bypassLan = false),
        )
        assertFalse(withoutLan.hasBranch)
        assertTrue(withoutLan.viaNode)
    }

    @Test
    fun directModeDrawsGreenLineWithoutNodeOrBranch() {
        val connected = transitRouteSpec(
            TransitHomeState.CONNECTED,
            RoutingSettings(mode = RoutingMode.DIRECT, bypassLan = true, chinaDomains = true, chinaIp = true),
        )
        assertFalse(connected.hasBranch)
        assertFalse(connected.viaNode)
        assertEquals(TransitLineTone.DIRECT, connected.mainTone)
        assertFalse(connected.nodeFailed)

        val idle = transitRouteSpec(
            TransitHomeState.DISCONNECTED,
            RoutingSettings(mode = RoutingMode.DIRECT),
        )
        assertFalse(idle.hasBranch)
        assertFalse(idle.viaNode)
        assertEquals(TransitLineTone.IDLE, idle.mainTone)
    }

    @Test
    fun idleAndFailedStatesKeepGrayLineAndMarkFailedNodeRed() {
        val routing = RoutingSettings(mode = RoutingMode.RULES)
        val idle = transitRouteSpec(TransitHomeState.NO_NODES, routing)
        assertTrue(idle.hasBranch)
        assertTrue(idle.viaNode)
        assertEquals(TransitLineTone.IDLE, idle.mainTone)
        assertFalse(idle.nodeFailed)

        val failed = transitRouteSpec(TransitHomeState.FAILED, routing)
        assertEquals(TransitLineTone.IDLE, failed.mainTone)
        assertTrue(failed.nodeFailed)

        val connecting = transitRouteSpec(TransitHomeState.CONNECTING, routing)
        assertEquals(TransitLineTone.IDLE, connecting.mainTone)
        assertFalse(connecting.nodeFailed)

        val failedDirect = transitRouteSpec(
            TransitHomeState.FAILED,
            RoutingSettings(mode = RoutingMode.DIRECT),
        )
        assertFalse("全部直连没有节点站点，不应标记节点失败", failedDirect.nodeFailed)
    }

    @Test
    fun deviceSummaryFollowsRuntimeAndProxyMode() {
        assertEquals(
            "仅本机代理，端口 2080",
            transitDeviceSummary(
                AppSettings(
                    runtimeMode = RuntimeMode.PROXY,
                    appProxyMode = AppProxyMode.INCLUDE,
                    appPackages = setOf("a", "b"),
                ),
            ),
        )
        assertEquals(
            "全部应用走代理",
            transitDeviceSummary(AppSettings(appProxyMode = AppProxyMode.ALL)),
        )
        assertEquals(
            "24 个应用走代理",
            transitDeviceSummary(
                AppSettings(
                    appProxyMode = AppProxyMode.INCLUDE,
                    appPackages = (1..24).map { "p$it" }.toSet(),
                ),
            ),
        )
        assertEquals(
            "除 3 个应用外都走代理",
            transitDeviceSummary(
                AppSettings(
                    appProxyMode = AppProxyMode.EXCLUDE,
                    appPackages = setOf("a", "b", "c"),
                ),
            ),
        )
    }

    @Test
    fun routeSummaryMatchesAccessibilityWording() {
        val routing = RoutingSettings(mode = RoutingMode.RULES)
        val connected = transitRouteSpec(TransitHomeState.CONNECTED, routing)
        assertEquals(
            "已连接，经东京 01，出口日本",
            transitRouteSummary(TransitHomeState.CONNECTED, connected, "东京 01", "日本"),
        )
        assertEquals(
            "已连接，经东京 01",
            transitRouteSummary(TransitHomeState.CONNECTED, connected, "东京 01", ""),
        )
        val direct = transitRouteSpec(TransitHomeState.CONNECTED, RoutingSettings(mode = RoutingMode.DIRECT))
        assertEquals(
            "已连接，不经过节点，出口日本",
            transitRouteSummary(TransitHomeState.CONNECTED, direct, "东京 01", "日本"),
        )
        assertEquals(
            "未连接",
            transitRouteSummary(TransitHomeState.DISCONNECTED, connected, "东京 01", ""),
        )
        assertEquals(
            "正在连接，东京 01",
            transitRouteSummary(
                TransitHomeState.CONNECTING,
                transitRouteSpec(TransitHomeState.CONNECTING, routing),
                "东京 01",
                "",
            ),
        )
        assertEquals(
            "还没有节点",
            transitRouteSummary(
                TransitHomeState.NO_NODES,
                transitRouteSpec(TransitHomeState.NO_NODES, routing),
                "",
                "",
            ),
        )
        assertEquals(
            "连接失败",
            transitRouteSummary(
                TransitHomeState.FAILED,
                transitRouteSpec(TransitHomeState.FAILED, routing),
                "东京 01",
                "",
            ),
        )
    }
}
