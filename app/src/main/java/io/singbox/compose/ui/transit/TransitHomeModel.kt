package io.singbox.compose.ui.transit

import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.data.AppSettings
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.RoutingSettings
import io.singbox.compose.data.RuntimeMode

/** 首页上半区的五种状态。 */
internal enum class TransitHomeState {
    NO_NODES,
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    FAILED,
}

internal fun transitHomeState(status: VpnStatus, hasProfile: Boolean): TransitHomeState = when {
    !hasProfile -> TransitHomeState.NO_NODES
    status == VpnStatus.CONNECTED -> TransitHomeState.CONNECTED
    status == VpnStatus.CONNECTING -> TransitHomeState.CONNECTING
    status == VpnStatus.ERROR -> TransitHomeState.FAILED
    else -> TransitHomeState.DISCONNECTED
}

/**
 * 已连接状态的标题：不足 1 分钟只写「已连接」，之后按分钟、小时、天递增。
 * 例如「已连接 14 分钟」「已连接 2 小时 14 分」「已连接 1 天 3 小时」。
 */
internal fun transitConnectedTitle(elapsedMs: Long): String {
    val total = elapsedMs.coerceAtLeast(0)
    val minutes = total / 60_000
    if (minutes < 1) return "已连接"
    if (minutes < 60) return "已连接 $minutes 分钟"
    val hours = total / 3_600_000
    val restMinutes = (total % 3_600_000) / 60_000
    if (hours < 24) {
        return if (restMinutes > 0) "已连接 $hours 小时 $restMinutes 分" else "已连接 $hours 小时"
    }
    val days = total / 86_400_000
    val restHours = (total % 86_400_000) / 3_600_000
    return if (restHours > 0) "已连接 $days 天 $restHours 小时" else "已连接 $days 天"
}

/** 线路主线的含义：未启用（灰）、代理（蓝）、直连（绿）。 */
internal enum class TransitLineTone {
    IDLE,
    PROXY,
    DIRECT,
}

/** 线路图在各状态与分流模式下的站点和走线。 */
internal data class TransitRouteSpec(
    val hasBranch: Boolean,
    val branchLabel: String,
    val viaNode: Boolean,
    val mainTone: TransitLineTone,
    val nodeFailed: Boolean,
)

internal fun transitRouteSpec(
    state: TransitHomeState,
    routing: RoutingSettings,
): TransitRouteSpec {
    val directBranch = routing.mode == RoutingMode.RULES &&
        (routing.chinaDomains || routing.chinaIp)
    val lanBranch = routing.bypassLan && routing.mode != RoutingMode.DIRECT
    val hasBranch = directBranch || lanBranch
    val branchLabel = when {
        directBranch -> "国内网站直连"
        lanBranch -> "局域网直连"
        else -> ""
    }
    val connected = state == TransitHomeState.CONNECTED
    val viaNode = routing.mode != RoutingMode.DIRECT
    val mainTone = when {
        !connected -> TransitLineTone.IDLE
        routing.mode == RoutingMode.DIRECT -> TransitLineTone.DIRECT
        else -> TransitLineTone.PROXY
    }
    return TransitRouteSpec(
        hasBranch = hasBranch,
        branchLabel = branchLabel,
        viaNode = viaNode,
        mainTone = mainTone,
        nodeFailed = state == TransitHomeState.FAILED && viaNode,
    )
}

/** 手机站点副标题：当前代理范围。 */
internal fun transitDeviceSummary(settings: AppSettings): String = when {
    settings.runtimeMode == RuntimeMode.PROXY ->
        "仅本机代理，端口 ${settings.proxyPort}"
    settings.appProxyMode == AppProxyMode.ALL -> "全部应用走代理"
    settings.appProxyMode == AppProxyMode.INCLUDE ->
        "${settings.appPackages.size} 个应用走代理"
    else -> "除 ${settings.appPackages.size} 个应用外都走代理"
}

/** 整张线路图合并成的一段无障碍描述，如「已连接，经东京 01，出口日本」。 */
internal fun transitRouteSummary(
    state: TransitHomeState,
    spec: TransitRouteSpec,
    lineName: String,
    exitCountry: String,
): String = buildString {
    when (state) {
        TransitHomeState.NO_NODES -> {
            append("还没有节点")
            return@buildString
        }
        TransitHomeState.DISCONNECTED -> append("未连接")
        TransitHomeState.CONNECTING -> {
            append("正在连接")
            if (lineName.isNotBlank()) append("，$lineName")
            return@buildString
        }
        TransitHomeState.FAILED -> {
            append("连接失败")
            return@buildString
        }
        TransitHomeState.CONNECTED -> {
            append("已连接")
            if (spec.viaNode) {
                if (lineName.isNotBlank()) append("，经$lineName")
            } else {
                append("，不经过节点")
            }
            if (exitCountry.isNotBlank()) append("，出口$exitCountry")
        }
    }
}
