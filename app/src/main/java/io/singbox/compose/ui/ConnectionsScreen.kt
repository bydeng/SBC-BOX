package io.singbox.compose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.R
import io.singbox.compose.core.ConnectionInfo
import io.singbox.compose.core.ConnectionLabels
import io.singbox.compose.core.ConnectionsBus
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.ui.transit.TransitConnectionTab
import io.singbox.compose.ui.transit.TransitConnectionsBody
import io.singbox.compose.data.ThemeStyle
import kotlinx.coroutines.delay

private enum class ConnectionGroupTab {
    CONNECTED,
    DISCONNECTED,
}

@Composable
fun ConnectionsScreen(
    connection: VpnConnectionState,
    modifier: Modifier = Modifier,
    customRules: List<CustomRouteRule> = emptyList(),
    onDisconnectAll: () -> Unit,
) {
    val snapshot by ConnectionsBus.state.collectAsStateWithLifecycle()
    val active = snapshot.activeConnections
    val closed = snapshot.closedConnections
    val customRuleNames = remember(customRules) {
        customRules.associate { rule ->
            "custom-${rule.id.replace("-", "")}" to rule.name
        }
    }
    var selectedGroup by rememberSaveable {
        mutableStateOf(ConnectionGroupTab.CONNECTED)
    }
    var hideDirect by rememberSaveable { mutableStateOf(false) }
    var sortByTraffic by rememberSaveable { mutableStateOf(false) }
    var showDisconnectAllConfirm by rememberSaveable { mutableStateOf(false) }
    val visibleActive = remember(active, hideDirect, sortByTraffic) {
        val filtered = if (hideDirect) active.filterNot { it.direct } else active
        if (sortByTraffic) {
            filtered.sortedByDescending { it.uploadBytes + it.downloadBytes }
        } else {
            filtered
        }
    }
    val semantic = AppSemanticColors
    val handmade = LocalThemeStyle.current == ThemeStyle.HANDMADE

    if (LocalThemeStyle.current == ThemeStyle.TRANSIT) {
        TransitConnectionsBody(
            connection = connection,
            active = active,
            closed = closed,
            visibleActive = visibleActive,
            selectedGroup = if (selectedGroup == ConnectionGroupTab.CONNECTED) {
                TransitConnectionTab.CONNECTED
            } else {
                TransitConnectionTab.DISCONNECTED
            },
            onSelectGroup = { tab ->
                selectedGroup = if (tab == TransitConnectionTab.CONNECTED) {
                    ConnectionGroupTab.CONNECTED
                } else {
                    ConnectionGroupTab.DISCONNECTED
                }
            },
            hideDirect = hideDirect,
            onToggleDirect = { hideDirect = !hideDirect },
            sortByTraffic = sortByTraffic,
            onToggleSort = { sortByTraffic = !sortByTraffic },
            onDisconnectAll = { showDisconnectAllConfirm = true },
            customRuleNames = customRuleNames,
            modifier = modifier,
        )
    } else {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 26.dp),
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppDimens.ScreenHorizontal),
            ) {
                Spacer(Modifier.height(8.dp))
                ScreenHeader(
                    title = "连接",
                    subtitle = if (handmade) "实时统计 · 每秒刷新" else "实时流量与活动连接",
                    actions = {
                        if (handmade) {
                            HeaderIconButton(
                                onClick = { showDisconnectAllConfirm = true },
                                iconRes = R.drawable.ic_close,
                                contentDescription = "关闭全部连接",
                                enabled = active.isNotEmpty(),
                            )
                        } else {
                            HeaderCapsuleButton(
                                text = "全部断开",
                                onClick = { showDisconnectAllConfirm = true },
                                enabled = active.isNotEmpty(),
                                destructive = true,
                                iconRes = R.drawable.ic_unlink,
                            )
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
                ConnectionSummaryCard(
                    connection = connection,
                    activeCount = active.size,
                    closedCount = closed.size,
                    selectedGroup = selectedGroup,
                    onSelectGroup = { selectedGroup = it },
                    uploadBytes = snapshot.activeUploadBytes,
                    downloadBytes = snapshot.activeDownloadBytes,
                )
                Spacer(Modifier.height(9.dp))
            }
        }
        when (selectedGroup) {
            ConnectionGroupTab.CONNECTED -> {
                if (active.isEmpty()) {
                    item(key = "active-empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppDimens.ScreenHorizontal),
                        ) {
                            ConnectionEmptyCard(
                                title = when (connection.status) {
                                    VpnStatus.CONNECTED -> "暂无活动连接"
                                    VpnStatus.CONNECTING -> "正在等待连接建立"
                                    else -> "VPN 尚未连接"
                                },
                                detail = when (connection.status) {
                                    VpnStatus.CONNECTED -> "打开应用或刷新网页后，连接会实时出现在这里。"
                                    VpnStatus.CONNECTING -> "连接建立后会自动显示域名、节点和流量。"
                                    else -> "连接 VPN 后，这里会显示当前访问的域名和流量。"
                                },
                            )
                        }
                    }
                } else {
                    item(key = "connected-toolbar", contentType = "toolbar") {
                        ConnectionToolbar(
                            visibleCount = visibleActive.size,
                            hideDirect = hideDirect,
                            onToggleDirect = { hideDirect = !hideDirect },
                            sortByTraffic = sortByTraffic,
                            onToggleSort = { sortByTraffic = !sortByTraffic },
                        )
                    }
                    if (visibleActive.isEmpty()) {
                        item(key = "active-filter-empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppDimens.ScreenHorizontal),
                            ) {
                                ConnectionEmptyCard(
                                    title = "已隐藏全部直连连接",
                                    detail = "点击上方“显示直连”即可恢复查看。",
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = visibleActive.chunked(12),
                            key = { _, chunk -> "active-chunk-${chunk.firstOrNull()?.id.orEmpty()}" },
                            contentType = { _, _ -> "connection-chunk" },
                        ) { _, chunk ->
                            GroupedCard(
                                modifier = Modifier
                                    .padding(horizontal = AppDimens.ScreenHorizontal)
                                    .padding(bottom = 8.dp),
                            ) {
                                chunk.forEachIndexed { index, item ->
                                    if (index > 0) CompactDivider()
                                    ConnectionRow(
                                        connection = item,
                                        customRuleNames = customRuleNames,
                                        dimmed = !item.connected,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            ConnectionGroupTab.DISCONNECTED -> {
                if (closed.isEmpty()) {
                    item(key = "closed-empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppDimens.ScreenHorizontal),
                        ) {
                            ConnectionEmptyCard(
                                title = "暂无已断开记录",
                                detail = "本次 VPN 会话中关闭的连接会保留在这里，最多显示最近 50 条。",
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = closed.chunked(12),
                        key = { _, chunk -> "closed-chunk-${chunk.firstOrNull()?.id.orEmpty()}" },
                        contentType = { _, _ -> "connection-chunk" },
                    ) { _, chunk ->
                        GroupedCard(
                            modifier = Modifier
                                .padding(horizontal = AppDimens.ScreenHorizontal)
                                .padding(bottom = 8.dp),
                        ) {
                            chunk.forEachIndexed { index, item ->
                                if (index > 0) CompactDivider()
                                ConnectionRow(
                                    connection = item,
                                    customRuleNames = customRuleNames,
                                    dimmed = true,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (handmade && selectedGroup == ConnectionGroupTab.CONNECTED && active.isNotEmpty()) {
            item(key = "disconnect-all") {
                Row(
                    modifier = Modifier
                        .padding(horizontal = AppDimens.ScreenHorizontal)
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, semantic.roseLine, RoundedCornerShape(14.dp))
                        .clickable { showDisconnectAllConfirm = true },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_unlink),
                        contentDescription = null,
                        tint = semantic.roseInk,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "关闭全部连接",
                        style = TextStyle(
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = semantic.roseInk,
                    )
                }
            }
        }
    }
    }

    if (showDisconnectAllConfirm) {
        UnifiedDialog(
            title = "断开所有连接？",
            onDismissRequest = { showDisconnectAllConfirm = false },
            confirmText = "全部断开",
            onConfirm = {
                onDisconnectAll()
                showDisconnectAllConfirm = false
            },
        ) {
            Text(
                "将关闭当前 ${active.size} 条活动连接，VPN 本身保持连接。",
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.muted,
            )
        }
    }
}

@Composable
private fun ConnectionSummaryCard(
    connection: VpnConnectionState,
    activeCount: Int,
    closedCount: Int,
    selectedGroup: ConnectionGroupTab,
    onSelectGroup: (ConnectionGroupTab) -> Unit,
    uploadBytes: Long,
    downloadBytes: Long,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val handmade = LocalThemeStyle.current == ThemeStyle.HANDMADE
    val shape = RoundedCornerShape(if (handmade) 20.dp else 24.dp)
    val background = if (handmade) {
        Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface),
        )
    } else if (dark) {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, semantic.surface2))
    } else {
        Brush.linearGradient(listOf(semantic.skySoft.copy(alpha = 0.55f), semantic.skySoft))
    }
    val bars = remember { mutableStateListOf<Long>() }
    LaunchedEffect(Unit) {
        while (true) {
            val traffic = io.singbox.compose.core.ConnectionStateBus.traffic.value
            bars.add(traffic.uplink + traffic.downlink)
            while (bars.size > 10) bars.removeAt(0)
            delay(1_000)
        }
    }
    val nodeLabel = connection.nodeName.withoutNodeFlagEmoji()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.dp, semantic.cardBorderStrong, shape)
            .padding(
                start = if (handmade) 14.dp else 12.dp,
                end = if (handmade) 14.dp else 12.dp,
                top = if (handmade) 13.dp else 11.dp,
                bottom = if (handmade) 12.dp else 10.dp,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(if (handmade) 50.dp else 12.dp))
                    .then(
                        if (handmade) {
                            Modifier
                        } else {
                            Modifier.background(semantic.surface2).padding(3.dp)
                        },
                    ),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SummaryTab(
                    label = "已连接",
                    count = activeCount,
                    active = selectedGroup == ConnectionGroupTab.CONNECTED,
                    onClick = { onSelectGroup(ConnectionGroupTab.CONNECTED) },
                )
                SummaryTab(
                    label = "已断开",
                    count = closedCount,
                    active = selectedGroup == ConnectionGroupTab.DISCONNECTED,
                    onClick = { onSelectGroup(ConnectionGroupTab.DISCONNECTED) },
                )
            }
            if (nodeLabel.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 150.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, semantic.cardBorderStrong, RoundedCornerShape(50))
                        .padding(start = 4.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RegionBadge(
                        name = nodeLabel,
                        size = 18.dp,
                        fontSize = 8.sp,
                    )
                    Text(
                        nodeLabel,
                        modifier = Modifier.padding(start = 5.dp),
                        style = TextStyle(
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = semantic.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp)
                .height(1.dp)
                .background(semantic.lineSoft),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SummaryMetric(
                label = "上传",
                value = ConnectionLabels.formatBytes(uploadBytes),
                dotColor = semantic.sky,
            )
            Spacer(Modifier.size(12.dp))
            SummaryMetric(
                label = "下载",
                value = ConnectionLabels.formatBytes(downloadBytes),
                dotColor = semantic.coral,
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.height(22.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                val max = bars.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                repeat(10) { index ->
                    val sample = bars.getOrNull(index)
                    val ratio = if (sample != null) {
                        (sample.toFloat() / max.toFloat()).coerceIn(0.18f, 1f)
                    } else {
                        0.3f + ((index * 37) % 11) / 20f
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 3.dp, height = (22f * ratio).dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (index % 3 == 0) semantic.coral.copy(alpha = 0.75f) else semantic.sky.copy(alpha = 0.75f),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryTab(
    label: String,
    count: Int,
    active: Boolean,
    onClick: () -> Unit,
) {
    val semantic = AppSemanticColors
    val handmade = LocalThemeStyle.current == ThemeStyle.HANDMADE
    val shape = RoundedCornerShape(if (handmade) 50.dp else 9.dp)
    Row(
        modifier = Modifier
            .height(if (handmade) 30.dp else 28.dp)
            .clip(shape)
            .then(if (active) Modifier.background(appGradientBrush()) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = if (handmade) 12.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = TextStyle(
                fontSize = if (handmade) 12.sp else 11.5.sp,
                lineHeight = if (handmade) 14.sp else 13.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = if (active) semantic.onAccent else if (handmade) semantic.ink2 else semantic.muted,
            maxLines = 1,
        )
        Spacer(Modifier.size(5.dp))
        Text(
            count.toString(),
            style = TextStyle(
                fontSize = if (handmade) 12.sp else 11.5.sp,
                lineHeight = if (handmade) 14.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = if (active) semantic.onAccent else if (handmade) semantic.ink2 else semantic.muted,
            maxLines = 1,
        )
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    dotColor: androidx.compose.ui.graphics.Color,
) {
    val semantic = AppSemanticColors
    val handmade = LocalThemeStyle.current == ThemeStyle.HANDMADE
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            label,
            modifier = Modifier.padding(start = 4.dp),
            style = TextStyle(
                fontSize = if (handmade) 12.sp else 10.5.sp,
                lineHeight = if (handmade) 14.sp else 13.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = semantic.muted,
            maxLines = 1,
        )
        Text(
            value,
            modifier = Modifier.padding(start = 4.dp),
            style = TextStyle(
                fontSize = if (handmade) 13.sp else 11.5.sp,
                lineHeight = if (handmade) 16.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = semantic.ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun ConnectionToolbar(
    visibleCount: Int,
    hideDirect: Boolean,
    onToggleDirect: () -> Unit,
    sortByTraffic: Boolean = false,
    onToggleSort: (() -> Unit)? = null,
) {
    val semantic = AppSemanticColors
    val handmade = LocalThemeStyle.current == ThemeStyle.HANDMADE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppDimens.ScreenHorizontal)
            .padding(top = 1.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (handmade) "活跃连接" else "$visibleCount 条活动连接",
            modifier = Modifier.weight(1f),
            style = if (handmade) {
                TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
            } else {
                TextStyle(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
            },
            color = if (handmade) semantic.ink else semantic.muted,
            maxLines = 1,
        )
        if (handmade && onToggleSort != null) {
            val activeShape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(activeShape)
                    .then(
                        if (sortByTraffic) {
                            Modifier.background(appGradientBrush())
                        } else {
                            Modifier
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, semantic.line, activeShape)
                        },
                    )
                    .clickable(onClick = onToggleSort)
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "按流量排序",
                    style = TextStyle(
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.sp,
                    ),
                    color = if (sortByTraffic) semantic.onAccent else semantic.muted,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.size(6.dp))
        }
        val shape = RoundedCornerShape(if (handmade) 50.dp else 9.dp)
        Row(
            modifier = Modifier
                .height(if (handmade) 28.dp else 26.dp)
                .clip(shape)
                .background(semantic.skySoft)
                .border(1.dp, semantic.skyLine, shape)
                .clickable(onClick = onToggleDirect)
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                painterResource(if (hideDirect) R.drawable.ic_eye else R.drawable.ic_eye_off),
                contentDescription = null,
                tint = semantic.skyInk,
                modifier = Modifier.size(11.dp),
            )
            Text(
                if (hideDirect) "显示直连" else "隐藏直连",
                style = TextStyle(
                    fontSize = if (handmade) 11.5.sp else 10.5.sp,
                    lineHeight = if (handmade) 14.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp,
                ),
                color = semantic.skyInk,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ConnectionEmptyCard(
    title: String,
    detail: String,
) {
    val semantic = AppSemanticColors
    GroupedCard {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToneTile(
                tone = AppTone.GRAY,
                size = 34.dp,
                corner = 11.dp,
                iconRes = R.drawable.ic_nav_connections,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 11.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = semantic.ink,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    detail,
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = semantic.muted,
                    letterSpacing = 0.sp,
                )
            }
        }
    }
}

@Composable
private fun ConnectionRow(
    connection: ConnectionInfo,
    customRuleNames: Map<String, String>,
    dimmed: Boolean,
) {
    val semantic = AppSemanticColors
    val ruleName = ConnectionLabels.ruleName(connection.rule, customRuleNames)
    val networkLabel = connection.network.trim().uppercase()
        .takeIf { it == "TCP" || it == "UDP" }
    val tone = connectionTone(connection.host)
    val nodeText = connection.nodeName.withoutNodeFlagEmoji()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .alpha(if (dimmed) 0.72f else 1f)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToneTile(
            tone = tone,
            size = 30.dp,
            corner = 10.dp,
            iconRes = R.drawable.ic_globe,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 9.dp, end = 6.dp),
        ) {
            Text(
                connection.host,
                style = TextStyle(
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = semantic.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tagShape = RoundedCornerShape(5.dp)
                Text(
                    if (connection.direct) "直连" else nodeText.ifBlank { "未知节点" },
                    modifier = Modifier
                        .widthIn(max = 96.dp)
                        .clip(tagShape)
                        .background(if (connection.direct) semantic.surface2 else semantic.sageSoft)
                        .border(
                            1.dp,
                            if (connection.direct) semantic.line else semantic.accentLine,
                            tagShape,
                        )
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    style = TextStyle(
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (connection.direct) semantic.muted else semantic.onAccentSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(networkLabel, ruleName.takeIf { it.isNotBlank() })
                    .joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        meta,
                        modifier = Modifier.padding(start = 5.dp),
                        style = TextStyle(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = semantic.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "↑ ${ConnectionLabels.formatBytes(connection.uploadBytes)}",
                style = TextStyle(
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = semantic.muted,
                maxLines = 1,
            )
            Text(
                "↓ ${ConnectionLabels.formatBytes(connection.downloadBytes)}",
                modifier = Modifier.padding(top = 2.dp),
                style = TextStyle(
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = if (connection.connected) semantic.ok else semantic.muted,
                maxLines = 1,
            )
        }
    }
}

private fun connectionTone(host: String): AppTone {
    val tones = listOf(
        AppTone.SKY,
        AppTone.OK,
        AppTone.ROSE,
        AppTone.SAND,
        AppTone.ORANGE,
        AppTone.GRAY,
        AppTone.ACCENT,
    )
    val hash = host.fold(0) { acc, ch -> (acc * 31 + ch.code) and 0x7fffffff }
    return tones[hash % tones.size]
}
