package io.singbox.compose.ui.transit

import io.singbox.compose.data.RoutingMode

/**
 * 分流页线路里用户可以调整的规则，按内核配置里实际生效的先后排列。
 * 必须与 ConfigBuilder.buildWithRuntimeDetailed 写入 route.rules 的先后一致，
 * TransitRoutingModelTest 会生成一份真实配置来核对；调整内核里的规则顺序时这里也要改。
 */
internal enum class TransitRuleStep {
    ADS,
    LAN,
    YOUTUBE_QUIC,
    CUSTOM,
    GOOGLE_PLAY,
    CHINA_DOMAIN,
    CHINA_IP,
}

internal val TransitRuleOrder: List<TransitRuleStep> = listOf(
    TransitRuleStep.ADS,
    TransitRuleStep.LAN,
    TransitRuleStep.YOUTUBE_QUIC,
    TransitRuleStep.CUSTOM,
    TransitRuleStep.GOOGLE_PLAY,
    TransitRuleStep.CHINA_DOMAIN,
    TransitRuleStep.CHINA_IP,
)

internal enum class TransitFinalTarget {
    PROXY,
    DIRECT,
}

/** 未命中任何规则时的走向：规则分流与全局代理走主节点，全部直连直接出去。 */
internal fun transitFinalTarget(mode: RoutingMode): TransitFinalTarget =
    if (mode == RoutingMode.DIRECT) TransitFinalTarget.DIRECT else TransitFinalTarget.PROXY

/** 除局域网直连外，页面上的规则开关只在规则分流模式下生效。 */
internal fun transitStepAllowed(step: TransitRuleStep, mode: RoutingMode): Boolean =
    step == TransitRuleStep.LAN || mode == RoutingMode.RULES
