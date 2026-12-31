package io.singbox.compose.ui.transit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.R
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.data.RouteTargetResolver
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.RoutingSettings
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.ui.AppSemanticColors
import io.singbox.compose.ui.MorandiSwitch
import io.singbox.compose.ui.RegionBadge
import io.singbox.compose.ui.withoutNodeFlagEmoji

private enum class ChainLine {
    FULL,
    FROM_STATION,
    TO_STATION,
}

private data class ChainStation(
    val centerX: Dp,
    val radius: Dp,
    val stroke: Dp,
    val color: Color,
)

/**
 * 「线路」风格的分流页：把规则按内核里实际匹配的先后排成一条竖线，
 * 从广告拦截一路走到「其余流量」。
 */
@Composable
internal fun TransitRoutingBody(
    snapshot: UiSnapshot,
    updatingRules: Boolean,
    updateMessage: String,
    updateSucceeded: Boolean,
    onMode: (RoutingMode) -> Unit,
    onBypassLan: (Boolean) -> Unit,
    onBlockQuic: (Boolean) -> Unit,
    onBlockAds: (Boolean) -> Unit,
    onGooglePlay: (Boolean) -> Unit,
    onChinaDomains: (Boolean) -> Unit,
    onChinaIp: (Boolean) -> Unit,
    onUpdateRules: () -> Unit,
    onAddCustomRule: () -> Unit,
    onEditCustomRule: (CustomRouteRule) -> Unit,
    onToggleCustomRule: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val routing = snapshot.routing
    val mode = routing.mode
    var expandedCustom by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 26.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp)
                .heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "分流",
                modifier = Modifier.weight(1f),
                style = TransitType.PageTitle,
                color = semantic.ink,
                maxLines = 1,
            )
            TransitTextButton(
                text = if (updatingRules) "更新中…" else "更新规则",
                onClick = onUpdateRules,
                enabled = !updatingRules,
                iconRes = R.drawable.ic_sync,
            )
        }
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            TransitSegmented(
                options = listOf(
                    RoutingMode.RULES to "规则分流",
                    RoutingMode.GLOBAL to "全局代理",
                    RoutingMode.DIRECT to "全部直连",
                ),
                selected = mode,
                onSelect = onMode,
            )
            Text(
                text = "从上往下匹配，先命中的生效。只列出可以调整的规则。",
                modifier = Modifier.padding(top = 10.dp),
                style = TransitType.Body,
                color = semantic.ink2,
            )
            if (updateMessage.isNotBlank()) {
                Text(
                    text = updateMessage,
                    modifier = Modifier.padding(top = 4.dp),
                    style = TransitType.Body,
                    color = if (updatingRules || updateSucceeded) semantic.ink2 else semantic.rose,
                )
            }
            Spacer(Modifier.height(6.dp))
        }
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            TransitRuleOrder.forEach { step ->
                when (step) {
                    TransitRuleStep.ADS -> TransitRuleSwitchRow(
                        line = ChainLine.FROM_STATION,
                        title = "广告与跟踪",
                        valueLabel = "拦截",
                        tone = semantic.rose,
                        checked = routing.blockAds,
                        allowed = transitStepAllowed(step, mode),
                        onCheckedChange = onBlockAds,
                    )
                    TransitRuleStep.LAN -> TransitRuleSwitchRow(
                        line = ChainLine.FULL,
                        title = "局域网与本地域名",
                        valueLabel = "直连",
                        tone = semantic.ok,
                        checked = routing.bypassLan,
                        allowed = transitStepAllowed(step, mode),
                        onCheckedChange = onBypassLan,
                    )
                    TransitRuleStep.YOUTUBE_QUIC -> TransitRuleSwitchRow(
                        line = ChainLine.FULL,
                        title = "YouTube 的 QUIC",
                        valueLabel = "拦截",
                        tone = semantic.rose,
                        checked = routing.blockQuic,
                        allowed = transitStepAllowed(step, mode),
                        onCheckedChange = onBlockQuic,
                    )
                    TransitRuleStep.CUSTOM -> TransitCustomSection(
                        snapshot = snapshot,
                        routing = routing,
                        expanded = expandedCustom,
                        onToggleExpanded = { expandedCustom = !expandedCustom },
                        onAddCustomRule = onAddCustomRule,
                        onEditCustomRule = onEditCustomRule,
                        onToggleCustomRule = onToggleCustomRule,
                    )
                    TransitRuleStep.GOOGLE_PLAY -> TransitRuleSwitchRow(
                        line = ChainLine.FULL,
                        title = "Google Play",
                        valueLabel = "代理",
                        tone = semantic.sky,
                        checked = routing.googlePlay,
                        allowed = transitStepAllowed(step, mode),
                        onCheckedChange = onGooglePlay,
                    )
                    TransitRuleStep.CHINA_DOMAIN -> TransitRuleSwitchRow(
                        line = ChainLine.FULL,
                        title = "中国域名",
                        valueLabel = "直连",
                        tone = semantic.ok,
                        checked = routing.chinaDomains,
                        allowed = transitStepAllowed(step, mode),
                        onCheckedChange = onChinaDomains,
                    )
                    TransitRuleStep.CHINA_IP -> TransitRuleSwitchRow(
                        line = ChainLine.FULL,
                        title = "中国 IP",
                        valueLabel = "直连",
                        tone = semantic.ok,
                        checked = routing.chinaIp,
                        allowed = transitStepAllowed(step, mode),
                        onCheckedChange = onChinaIp,
                    )
                }
            }
            TransitFinalRow(snapshot = snapshot, mode = mode)
        }
    }
}

@Composable
private fun TransitRuleSwitchRow(
    line: ChainLine,
    title: String,
    valueLabel: String,
    tone: Color,
    checked: Boolean,
    allowed: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val semantic = AppSemanticColors
    val effective = allowed && checked
    val station = if (effective) {
        ChainStation(centerX = 10.dp, radius = 9.dp, stroke = 5.dp, color = tone)
    } else {
        ChainStation(centerX = 10.dp, radius = 7.dp, stroke = 2.5.dp, color = semantic.iconMuted)
    }
    val label = when {
        !allowed -> "当前模式不生效"
        !checked -> "已关闭"
        else -> valueLabel
    }
    val labelColor = if (effective) tone else semantic.ink2
    TransitChainRow(
        line = line,
        minHeight = 52.dp,
        contentStart = 40.dp,
        station = station,
    ) {
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            style = TransitType.ItemTitle,
            color = if (allowed) semantic.ink else semantic.ink2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            modifier = Modifier.padding(end = 8.dp),
            style = TransitType.Action.copy(fontWeight = FontWeight.Bold),
            color = labelColor,
            maxLines = 1,
        )
        MorandiSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = allowed,
        )
    }
}

@Composable
private fun TransitCustomSection(
    snapshot: UiSnapshot,
    routing: RoutingSettings,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onAddCustomRule: () -> Unit,
    onEditCustomRule: (CustomRouteRule) -> Unit,
    onToggleCustomRule: (String, Boolean) -> Unit,
) {
    val semantic = AppSemanticColors
    val modeAllowed = transitStepAllowed(TransitRuleStep.CUSTOM, routing.mode)
    val rules = snapshot.customRules

    TransitChainRow(line = ChainLine.FULL, minHeight = 44.dp, contentStart = 40.dp) {
        Text(
            text = "自定义规则",
            modifier = Modifier.weight(1f),
            style = TransitType.SectionTitle,
            color = semantic.ink2,
            maxLines = 1,
        )
        TransitTextButton(
            text = "新建",
            onClick = onAddCustomRule,
            iconRes = R.drawable.ic_add,
        )
    }
    if (!modeAllowed && rules.isNotEmpty()) {
        TransitChainRow(line = ChainLine.FULL, minHeight = 36.dp, contentStart = 40.dp) {
            Text(
                text = "自定义规则仅在“规则分流”模式下生效",
                style = TransitType.Body,
                color = semantic.sand,
                maxLines = 2,
            )
        }
    }
    if (rules.isEmpty()) {
        TransitChainRow(line = ChainLine.FULL, minHeight = 44.dp, contentStart = 40.dp) {
            Text(
                text = "暂无自定义规则",
                style = TransitType.Body,
                color = semantic.ink2,
            )
        }
    } else {
        val showAll = rules.size <= CUSTOM_PREVIEW_LIMIT + 1 || expanded
        val visible = if (showAll) rules else rules.take(CUSTOM_PREVIEW_LIMIT)
        visible.forEach { rule ->
            val isDirect = RouteTargetResolver.isDirect(rule)
            val rawLabel = RouteTargetResolver.targetLabel(
                rule = rule,
                profiles = snapshot.profiles,
                fallback = snapshot.selectedProfile,
            ).withoutNodeFlagEmoji()
            val targetMissing = rawLabel == "主节点（原节点不可用）"
            val tone = if (isDirect) semantic.ok else semantic.sky
            val effective = modeAllowed && rule.enabled
            val station = if (effective) {
                ChainStation(centerX = 40.dp, radius = 9.dp, stroke = 5.dp, color = tone)
            } else {
                ChainStation(centerX = 40.dp, radius = 7.dp, stroke = 2.5.dp, color = semantic.iconMuted)
            }
            val label = when {
                !modeAllowed -> "未生效"
                !rule.enabled -> "已关闭"
                else -> rawLabel
            }
            val labelColor = when {
                !effective -> semantic.ink2
                targetMissing -> semantic.sand
                else -> tone
            }
            TransitChainRow(
                line = ChainLine.FULL,
                modifier = Modifier.clickable(role = Role.Button) { onEditCustomRule(rule) },
                minHeight = 52.dp,
                contentStart = 68.dp,
                station = station,
                connector = true,
            ) {
                Text(
                    text = rule.name,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    style = TransitType.ItemTitle,
                    color = if (modeAllowed) semantic.ink else semantic.ink2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = label,
                    modifier = Modifier
                        .widthIn(max = 132.dp)
                        .padding(end = 8.dp),
                    style = TransitType.Action.copy(fontWeight = FontWeight.Bold),
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MorandiSwitch(
                    checked = rule.enabled,
                    onCheckedChange = { onToggleCustomRule(rule.id, it) },
                    enabled = modeAllowed,
                )
            }
        }
        if (rules.size > CUSTOM_PREVIEW_LIMIT + 1) {
            val hiddenCount = rules.size - CUSTOM_PREVIEW_LIMIT
            TransitChainRow(line = ChainLine.FULL, minHeight = 44.dp, contentStart = 68.dp) {
                TransitTextButton(
                    text = if (expanded) "收起" else "展开其余 $hiddenCount 条",
                    onClick = onToggleExpanded,
                )
            }
        }
    }
}

@Composable
private fun TransitFinalRow(
    snapshot: UiSnapshot,
    mode: RoutingMode,
) {
    val semantic = AppSemanticColors
    val target = transitFinalTarget(mode)
    val lineName = snapshot.selectedLineName
    val subtitle = when {
        target == TransitFinalTarget.DIRECT -> "直连"
        lineName.isNotBlank() -> "走主节点 $lineName"
        else -> "走主节点"
    }
    val tone = if (target == TransitFinalTarget.DIRECT) semantic.ok else semantic.sky
    val station = ChainStation(centerX = 10.dp, radius = 9.dp, stroke = 5.dp, color = tone)
    TransitChainRow(
        line = ChainLine.TO_STATION,
        minHeight = 58.dp,
        contentStart = 40.dp,
        station = station,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        ) {
            Text(
                text = "其余流量",
                style = TransitType.ItemTitle,
                color = semantic.ink,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                modifier = Modifier.padding(top = 2.dp),
                style = TransitType.Body,
                color = semantic.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (target == TransitFinalTarget.PROXY) {
            val profile = snapshot.selectedProfile
            val region = snapshot.selectedRegionGroup
            if (profile != null) {
                RegionBadge(
                    name = region?.displayName ?: profile.name,
                    code = region?.code,
                    size = 28.dp,
                    fontSize = 10.sp,
                )
            }
        }
    }
}

@Composable
private fun TransitChainRow(
    line: ChainLine,
    modifier: Modifier = Modifier,
    minHeight: Dp = 52.dp,
    contentStart: Dp = 40.dp,
    station: ChainStation? = null,
    connector: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val semantic = AppSemanticColors
    val pageBackground = MaterialTheme.colorScheme.background
    val lineColor = semantic.trackOff
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .drawBehind {
                val lineX = 10.dp.toPx()
                val cy = size.height / 2f
                val lineWidth = 6.dp.toPx()
                when (line) {
                    ChainLine.FULL -> drawLine(
                        color = lineColor,
                        start = Offset(lineX, 0f),
                        end = Offset(lineX, size.height),
                        strokeWidth = lineWidth,
                    )
                    ChainLine.FROM_STATION -> drawLine(
                        color = lineColor,
                        start = Offset(lineX, cy),
                        end = Offset(lineX, size.height),
                        strokeWidth = lineWidth,
                    )
                    ChainLine.TO_STATION -> drawLine(
                        color = lineColor,
                        start = Offset(lineX, 0f),
                        end = Offset(lineX, cy),
                        strokeWidth = lineWidth,
                    )
                }
                if (connector && station != null) {
                    val subX = station.centerX.toPx()
                    val diagonal = 14.dp.toPx()
                    val path = Path().apply {
                        moveTo(lineX, (cy - diagonal).coerceAtLeast(0f))
                        lineTo(lineX + diagonal, cy)
                        lineTo(subX, cy)
                    }
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(
                            width = 5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
                if (station != null) {
                    val center = Offset(station.centerX.toPx(), cy)
                    val outer = station.radius.toPx()
                    drawCircle(color = pageBackground, radius = outer, center = center)
                    drawCircle(
                        color = station.color,
                        radius = outer - station.stroke.toPx() / 2f,
                        center = center,
                        style = Stroke(width = station.stroke.toPx()),
                    )
                }
            }
            .padding(start = contentStart),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

private const val CUSTOM_PREVIEW_LIMIT = 3
