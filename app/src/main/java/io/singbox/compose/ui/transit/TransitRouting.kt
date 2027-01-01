package io.singbox.compose.ui.transit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
import io.singbox.compose.ui.compactDisplayName
import io.singbox.compose.ui.withoutNodeFlagEmoji

private enum class ChainLine {
    FULL,
    FROM_ENTRY,
    TO_TERMINAL,
}

/**
 * 「线路」风格的分流页：顶部当前主节点交互卡片，下方为连续主干 + 圆角分岔轨道的规则流卡片。
 * 点击主节点卡片可高亮追踪所有经过当前主节点的规则。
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
    var tracePrimary by rememberSaveable { mutableStateOf(false) }
    val traceActive = tracePrimary && mode != RoutingMode.DIRECT

    val primaryTargetLabel = remember(snapshot.selectedLineName) {
        snapshot.selectedLineName.withoutNodeFlagEmoji().ifBlank { "主节点" }
    }
    val customPrimaryCount = remember(snapshot.customRules, snapshot.profiles, snapshot.selectedProfileId, mode) {
        if (mode != RoutingMode.RULES) {
            0
        } else {
            snapshot.customRules.count { rule ->
                rule.enabled && isPrimaryTargetRule(rule, snapshot)
            }
        }
    }
    val primaryRuleCount = when (mode) {
        RoutingMode.DIRECT -> 0
        RoutingMode.GLOBAL -> 0
        RoutingMode.RULES -> (if (routing.googlePlay) 1 else 0) + customPrimaryCount
    }
    val trunkColor = if (mode == RoutingMode.DIRECT) semantic.ok else semantic.sky

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 26.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 4.dp)
                .heightIn(min = 52.dp),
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
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            TransitSegmented(
                options = listOf(
                    RoutingMode.RULES to "规则分流",
                    RoutingMode.GLOBAL to "全局代理",
                    RoutingMode.DIRECT to "全部直连",
                ),
                selected = mode,
                onSelect = { next ->
                    if (next == RoutingMode.DIRECT) tracePrimary = false
                    onMode(next)
                },
            )
            if (updateMessage.isNotBlank()) {
                Text(
                    text = updateMessage,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                    style = TransitType.Body,
                    color = if (updatingRules || updateSucceeded) semantic.ink2 else semantic.rose,
                )
            }
            Spacer(Modifier.height(10.dp))
            TransitPrimaryNodeCard(
                snapshot = snapshot,
                mode = mode,
                routing = routing,
                primaryRuleCount = primaryRuleCount,
                traceActive = traceActive,
                onToggleTrace = {
                    if (mode != RoutingMode.DIRECT) tracePrimary = !tracePrimary
                },
            )
            Spacer(Modifier.height(12.dp))
        }

        TransitCard(
            modifier = Modifier.padding(horizontal = 16.dp),
            cornerRadius = 18.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            ) {
                // 入口站
                TransitEntryRow(
                    trunkColor = trunkColor,
                    traceActive = traceActive,
                )
                TransitRuleOrder.forEach { step ->
                    when (step) {
                        TransitRuleStep.ADS -> TransitRuleSwitchCardRow(
                            title = "广告与跟踪",
                            destLabel = "拦截丢弃",
                            tone = semantic.rose,
                            toneSoft = semantic.roseSoft,
                            checked = routing.blockAds,
                            allowed = transitStepAllowed(step, mode),
                            usesPrimary = false,
                            traceActive = traceActive,
                            trunkColor = trunkColor,
                            onCheckedChange = onBlockAds,
                        )
                        TransitRuleStep.LAN -> TransitRuleSwitchCardRow(
                            title = "局域网与本地域名",
                            destLabel = "本地直连",
                            tone = semantic.ok,
                            toneSoft = semantic.okSoft,
                            checked = routing.bypassLan,
                            allowed = transitStepAllowed(step, mode),
                            usesPrimary = false,
                            traceActive = traceActive,
                            trunkColor = trunkColor,
                            onCheckedChange = onBypassLan,
                        )
                        TransitRuleStep.YOUTUBE_QUIC -> TransitRuleSwitchCardRow(
                            title = "YouTube 的 QUIC",
                            destLabel = "拦截丢弃",
                            tone = semantic.rose,
                            toneSoft = semantic.roseSoft,
                            checked = routing.blockQuic,
                            allowed = transitStepAllowed(step, mode),
                            usesPrimary = false,
                            traceActive = traceActive,
                            trunkColor = trunkColor,
                            onCheckedChange = onBlockQuic,
                        )
                        TransitRuleStep.CUSTOM -> TransitCustomCardSection(
                            snapshot = snapshot,
                            routing = routing,
                            expanded = expandedCustom,
                            traceActive = traceActive,
                            trunkColor = trunkColor,
                            onToggleExpanded = { expandedCustom = !expandedCustom },
                            onAddCustomRule = onAddCustomRule,
                            onEditCustomRule = onEditCustomRule,
                            onToggleCustomRule = onToggleCustomRule,
                        )
                        TransitRuleStep.GOOGLE_PLAY -> TransitRuleSwitchCardRow(
                            title = "Google Play",
                            destLabel = "代理 · $primaryTargetLabel",
                            tone = semantic.sky,
                            toneSoft = semantic.skySoft,
                            checked = routing.googlePlay,
                            allowed = transitStepAllowed(step, mode),
                            usesPrimary = true,
                            traceActive = traceActive,
                            trunkColor = trunkColor,
                            onCheckedChange = onGooglePlay,
                        )
                        TransitRuleStep.CHINA_DOMAIN -> TransitRuleSwitchCardRow(
                            title = "中国域名",
                            destLabel = "本地直连",
                            tone = semantic.ok,
                            toneSoft = semantic.okSoft,
                            checked = routing.chinaDomains,
                            allowed = transitStepAllowed(step, mode),
                            usesPrimary = false,
                            traceActive = traceActive,
                            trunkColor = trunkColor,
                            onCheckedChange = onChinaDomains,
                        )
                        TransitRuleStep.CHINA_IP -> TransitRuleSwitchCardRow(
                            title = "中国 IP",
                            destLabel = "本地直连",
                            tone = semantic.ok,
                            toneSoft = semantic.okSoft,
                            checked = routing.chinaIp,
                            allowed = transitStepAllowed(step, mode),
                            usesPrimary = false,
                            traceActive = traceActive,
                            trunkColor = trunkColor,
                            onCheckedChange = onChinaIp,
                        )
                    }
                }
                TransitFinalCardRow(
                    snapshot = snapshot,
                    mode = mode,
                    traceActive = traceActive,
                    trunkColor = trunkColor,
                )
            }
        }
    }
}

private fun isPrimaryTargetRule(rule: CustomRouteRule, snapshot: UiSnapshot): Boolean {
    if (RouteTargetResolver.isDirect(rule)) return false
    val raw = rule.targetProfileId?.trim().orEmpty()
    if (raw.isEmpty()) return true
    val selected = snapshot.selectedProfile
    if (selected != null && raw == selected.id) return true
    return snapshot.profiles.none { it.id == raw }
}

@Composable
private fun TransitPrimaryNodeCard(
    snapshot: UiSnapshot,
    mode: RoutingMode,
    routing: RoutingSettings,
    primaryRuleCount: Int,
    traceActive: Boolean,
    onToggleTrace: () -> Unit,
) {
    val semantic = AppSemanticColors
    val isDirect = mode == RoutingMode.DIRECT
    val selectedRegion = snapshot.selectedRegionGroup
    val selectedProfile = snapshot.selectedProfile
    val title = when {
        selectedRegion != null -> "${selectedRegion.displayName} · 自动选择"
        selectedProfile != null -> selectedProfile.compactDisplayName()
        else -> "未选择主节点"
    }
    val latency = selectedRegion?.profiles?.mapNotNull { it.latencyMs }?.minOrNull()
        ?: selectedProfile?.latencyMs
    val summary = when (mode) {
        RoutingMode.DIRECT -> "全部直连模式下不经过主节点"
        RoutingMode.GLOBAL -> if (routing.bypassLan) "承接除局域网外的全部流量" else "承接全部出站流量"
        RoutingMode.RULES -> "承接 $primaryRuleCount 项规则 + 兜底流量"
    }
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isDirect) 0.7f else 1f)
            .clip(shape)
            .clickable(enabled = !isDirect, role = Role.Button, onClick = onToggleTrace),
        shape = shape,
        color = if (traceActive) semantic.skySoft else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (traceActive) 1.5.dp else 1.dp,
            color = if (traceActive) semantic.sky else semantic.line,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectedRegion != null || selectedProfile != null) {
                RegionBadge(
                    name = selectedRegion?.displayName ?: selectedProfile?.name.orEmpty(),
                    code = selectedRegion?.code,
                    size = 36.dp,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f, fill = false),
                        style = TransitType.ItemTitle.copy(fontWeight = FontWeight.Bold),
                        color = semantic.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "当前主节点",
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (traceActive) MaterialTheme.colorScheme.surface else semantic.skySoft)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        style = TransitType.Tab.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = semantic.sky,
                        maxLines = 1,
                    )
                }
                Text(
                    text = summary,
                    modifier = Modifier.padding(top = 2.dp),
                    style = TransitType.Body.copy(fontSize = 12.sp),
                    color = semantic.ink2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                latency?.let { ms ->
                    val latBg = if (ms >= 260) semantic.sandSoft else semantic.okSoft
                    val latFg = if (ms >= 260) semantic.sand else semantic.ok
                    Text(
                        text = "$ms ms",
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(latBg)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        style = TransitType.Latency.copy(fontSize = 11.5.sp),
                        color = latFg,
                        maxLines = 1,
                    )
                }
                if (!isDirect) {
                    Text(
                        text = if (traceActive) "● 追踪中" else "点此追踪去向",
                        modifier = Modifier.padding(top = if (latency != null) 4.dp else 0.dp),
                        style = TransitType.Tab.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = if (traceActive) semantic.sky else semantic.muted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TransitEntryRow(
    trunkColor: Color,
    traceActive: Boolean,
) {
    val semantic = AppSemanticColors
    val surface = MaterialTheme.colorScheme.surface
    val trunkAlpha = if (traceActive) 0.75f else 0.32f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val x = 12.dp.toPx()
                val cy = 11.dp.toPx()
                drawLine(
                    color = trunkColor.copy(alpha = trunkAlpha),
                    start = Offset(x, cy),
                    end = Offset(x, size.height),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(color = surface, radius = 6.5.dp.toPx(), center = Offset(x, cy))
                drawCircle(
                    color = if (traceActive) semantic.sky else semantic.ink,
                    radius = 4.5.dp.toPx(),
                    center = Offset(x, cy),
                )
            }
            .padding(start = 34.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "手机流量入口",
            style = TransitType.SectionTitle.copy(fontSize = 12.5.sp),
            color = semantic.ink,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (traceActive) "已高亮主节点路径" else "按顺序逐级分流",
            style = TransitType.Tab,
            color = if (traceActive) semantic.sky else semantic.muted,
        )
    }
}

@Composable
private fun TransitRuleSwitchCardRow(
    title: String,
    destLabel: String,
    tone: Color,
    toneSoft: Color,
    checked: Boolean,
    allowed: Boolean,
    usesPrimary: Boolean,
    traceActive: Boolean,
    trunkColor: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    val semantic = AppSemanticColors
    val active = allowed && checked
    val highlighted = traceActive && active && usesPrimary
    val dimmed = !allowed || (traceActive && !(active && usesPrimary))
    val branchColor = if (active) tone else semantic.iconMuted
    val badgeBg = when {
        !active -> semantic.surface2
        highlighted -> MaterialTheme.colorScheme.surface
        else -> toneSoft
    }
    val badgeFg = if (active) tone else semantic.muted
    val destText = when {
        !allowed -> "当前模式未启用"
        !checked -> "跳过 · 继续向下"
        else -> "→ $destLabel"
    }
    TransitFlowSlot(
        line = ChainLine.FULL,
        branchActive = active,
        branchColor = branchColor,
        branchHighlighted = highlighted,
        trunkColor = trunkColor,
        traceActive = traceActive,
        modifier = Modifier.alpha(if (dimmed) 0.42f else 1f),
    ) {
        val cardShape = RoundedCornerShape(12.dp)
        val cardBg = when {
            highlighted -> semantic.skySoft
            active -> MaterialTheme.colorScheme.background
            else -> Color.Transparent
        }
        val cardBorder = when {
            highlighted -> semantic.sky
            active -> semantic.line
            else -> semantic.lineSoft
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardBg)
                .border(if (highlighted) 1.5.dp else 1.dp, cardBorder, cardShape)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            ) {
                Text(
                    text = title,
                    style = TransitType.ItemTitle.copy(fontSize = 14.sp, lineHeight = 19.sp),
                    color = if (allowed) semantic.ink else semantic.ink2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = destText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(badgeBg)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    style = TransitType.Tab.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = badgeFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MorandiSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = allowed,
            )
        }
    }
}

@Composable
private fun TransitCustomCardSection(
    snapshot: UiSnapshot,
    routing: RoutingSettings,
    expanded: Boolean,
    traceActive: Boolean,
    trunkColor: Color,
    onToggleExpanded: () -> Unit,
    onAddCustomRule: () -> Unit,
    onEditCustomRule: (CustomRouteRule) -> Unit,
    onToggleCustomRule: (String, Boolean) -> Unit,
) {
    val semantic = AppSemanticColors
    val modeAllowed = transitStepAllowed(TransitRuleStep.CUSTOM, routing.mode)
    val rules = snapshot.customRules
    val enabledCount = rules.count { it.enabled }
    val hasPrimaryRule = modeAllowed && rules.any { it.enabled && isPrimaryTargetRule(it, snapshot) }
    val active = modeAllowed && enabledCount > 0
    val highlighted = traceActive && hasPrimaryRule
    val dimmed = !modeAllowed || (traceActive && !hasPrimaryRule)

    TransitFlowSlot(
        line = ChainLine.FULL,
        branchActive = active,
        branchColor = if (active) semantic.sky else semantic.iconMuted,
        branchHighlighted = highlighted,
        trunkColor = trunkColor,
        traceActive = traceActive,
        modifier = Modifier.alpha(if (dimmed) 0.45f else 1f),
    ) {
        val cardShape = RoundedCornerShape(12.dp)
        val cardBg = when {
            highlighted -> semantic.skySoft
            active -> MaterialTheme.colorScheme.background
            else -> Color.Transparent
        }
        val cardBorder = when {
            highlighted -> semantic.sky
            active -> semantic.line
            else -> semantic.lineSoft
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardBg)
                .border(if (highlighted) 1.5.dp else 1.dp, cardBorder, cardShape)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "自定义分流规则",
                        style = TransitType.ItemTitle.copy(fontSize = 14.sp, lineHeight = 19.sp),
                        color = if (modeAllowed) semantic.ink else semantic.ink2,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = when {
                            !modeAllowed -> "仅规则分流模式生效"
                            rules.isEmpty() -> "暂无规则"
                            else -> "→ $enabledCount / ${rules.size} 项生效"
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (highlighted) MaterialTheme.colorScheme.surface else if (active) semantic.skySoft else semantic.surface2)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        style = TransitType.Tab.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = if (active) semantic.sky else semantic.muted,
                        maxLines = 1,
                    )
                }
                TransitTextButton(
                    text = "新建",
                    onClick = onAddCustomRule,
                    iconRes = R.drawable.ic_add,
                )
            }
            if (rules.isNotEmpty()) {
                val showAll = rules.size <= CUSTOM_PREVIEW_LIMIT + 1 || expanded
                val visible = if (showAll) rules else rules.take(CUSTOM_PREVIEW_LIMIT)
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = semantic.lineSoft, thickness = 1.dp)
                Spacer(Modifier.height(6.dp))
                visible.forEach { rule ->
                    val isDirect = RouteTargetResolver.isDirect(rule)
                    val rawLabel = RouteTargetResolver.targetLabel(
                        rule = rule,
                        profiles = snapshot.profiles,
                        fallback = snapshot.selectedProfile,
                    ).withoutNodeFlagEmoji()
                    val ruleUsesPrimary = isPrimaryTargetRule(rule, snapshot)
                    val ruleEffective = modeAllowed && rule.enabled
                    val ruleDimmed = traceActive && !(ruleEffective && ruleUsesPrimary)
                    val tone = if (isDirect) semantic.ok else semantic.sky
                    val toneSoft = if (isDirect) semantic.okSoft else semantic.skySoft
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (ruleDimmed) 0.35f else 1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) { onEditCustomRule(rule) }
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = rule.name,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp),
                            style = TransitType.Body.copy(fontWeight = FontWeight.Medium),
                            color = if (ruleEffective) semantic.ink else semantic.ink2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                !modeAllowed -> "未生效"
                                !rule.enabled -> "已关闭"
                                else -> "→ $rawLabel"
                            },
                            modifier = Modifier
                                .widthIn(max = 128.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    when {
                                        !ruleEffective -> semantic.surface2
                                        traceActive && ruleUsesPrimary -> MaterialTheme.colorScheme.surface
                                        else -> toneSoft
                                    },
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            style = TransitType.Tab.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = if (ruleEffective) tone else semantic.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(6.dp))
                        MorandiSwitch(
                            checked = rule.enabled,
                            onCheckedChange = { onToggleCustomRule(rule.id, it) },
                            enabled = modeAllowed,
                        )
                    }
                }
                if (rules.size > CUSTOM_PREVIEW_LIMIT + 1) {
                    val hiddenCount = rules.size - CUSTOM_PREVIEW_LIMIT
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        TransitTextButton(
                            text = if (expanded) "收起" else "展开其余 $hiddenCount 条",
                            onClick = onToggleExpanded,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransitFinalCardRow(
    snapshot: UiSnapshot,
    mode: RoutingMode,
    traceActive: Boolean,
    trunkColor: Color,
) {
    val semantic = AppSemanticColors
    val target = transitFinalTarget(mode)
    val isDirect = target == TransitFinalTarget.DIRECT
    val lineName = snapshot.selectedLineName.withoutNodeFlagEmoji()
    val destText = when {
        isDirect -> "兜底 → 本地直连"
        lineName.isNotBlank() -> "兜底 → 代理 · $lineName"
        else -> "兜底 → 默认代理"
    }
    val tone = if (isDirect) semantic.ok else semantic.sky
    val toneSoft = if (isDirect) semantic.okSoft else semantic.skySoft
    val borderColor = when {
        traceActive -> semantic.sky
        isDirect -> semantic.ok
        else -> semantic.skyLine
    }

    TransitFlowSlot(
        line = ChainLine.TO_TERMINAL,
        branchActive = true,
        branchColor = tone,
        branchHighlighted = traceActive,
        trunkColor = trunkColor,
        traceActive = traceActive,
        bottomPadding = 0.dp,
    ) {
        val shape = RoundedCornerShape(12.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(toneSoft)
                .border(if (traceActive) 1.5.dp else 1.dp, borderColor, shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            ) {
                Text(
                    text = "其余未命中流量",
                    style = TransitType.ItemTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = semantic.ink,
                    maxLines = 1,
                )
                Text(
                    text = destText,
                    modifier = Modifier.padding(top = 2.dp),
                    style = TransitType.Tab.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    color = tone,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "终点",
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                style = TransitType.Tab.copy(fontWeight = FontWeight.Bold),
                color = tone,
                maxLines = 1,
            )
        }
    }
}

/**
 * 统一的左侧主干 + 圆角分岔轨道容器：
 * - 主干贯通不断裂
 * - 启用项从圆点中心顺滑弯出圆角弧线，直接接入右侧规则卡片左缘（圆点上方无凸起）
 * - 终点站与其余站点使用完全一致的空心圆环 + 顶段主干 + 圆角弧线
 */
@Composable
private fun TransitFlowSlot(
    line: ChainLine,
    branchActive: Boolean,
    branchColor: Color,
    branchHighlighted: Boolean,
    trunkColor: Color,
    traceActive: Boolean,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 8.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    val muted = AppSemanticColors.iconMuted
    val trunkAlpha = if (traceActive) 0.75f else 0.32f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val x = 12.dp.toPx()
                val dotY = 12.dp.toPx()
                val bendY = 27.dp.toPx()
                val radius = 10.dp.toPx()
                val cardStartX = 34.dp.toPx()
                val trunkWidth = 3.5.dp.toPx()

                // 1. 连续主干
                when (line) {
                    ChainLine.FULL -> drawLine(
                        color = trunkColor.copy(alpha = trunkAlpha),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = trunkWidth,
                    )
                    ChainLine.FROM_ENTRY -> drawLine(
                        color = trunkColor.copy(alpha = trunkAlpha),
                        start = Offset(x, dotY),
                        end = Offset(x, size.height),
                        strokeWidth = trunkWidth,
                    )
                    ChainLine.TO_TERMINAL -> drawLine(
                        color = trunkColor.copy(alpha = trunkAlpha),
                        start = Offset(x, 0f),
                        end = Offset(x, dotY),
                        strokeWidth = trunkWidth,
                    )
                }

                // 2. 平滑圆角分岔弧线（从圆点中心引出，直接连到卡片左缘）
                if (branchActive) {
                    val path = Path().apply {
                        moveTo(x, dotY)
                        lineTo(x, bendY - radius)
                        quadraticTo(x, bendY, x + radius, bendY)
                        lineTo(cardStartX, bendY)
                    }
                    drawPath(
                        path = path,
                        color = branchColor,
                        style = Stroke(
                            width = if (branchHighlighted) 3.5.dp.toPx() else 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                    // 3. 统一空心圆环站点
                    val r = 4.5.dp.toPx()
                    drawCircle(color = surface, radius = r, center = Offset(x, dotY))
                    drawCircle(
                        color = branchColor,
                        radius = r,
                        center = Offset(x, dotY),
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                } else {
                    // 未启用/跳过：在卡片中线处绘制灰色直通空心环
                    val passY = (size.height - bottomPadding.toPx()) / 2f
                    val r = 4.5.dp.toPx()
                    drawCircle(color = surface, radius = r, center = Offset(x, passY))
                    drawCircle(
                        color = muted,
                        radius = r,
                        center = Offset(x, passY),
                        style = Stroke(width = 2.2.dp.toPx()),
                    )
                }
            }
            .padding(start = 34.dp, bottom = bottomPadding),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

private const val CUSTOM_PREVIEW_LIMIT = 3
