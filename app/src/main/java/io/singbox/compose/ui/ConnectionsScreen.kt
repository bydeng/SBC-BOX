package io.singbox.compose.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.R
import io.singbox.compose.core.ConnectionInfo
import io.singbox.compose.core.ConnectionLabels
import io.singbox.compose.core.ConnectionsBus
import io.singbox.compose.core.ServiceController
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.CustomRouteRule

private enum class ConnectionGroupTab {
    CONNECTED,
    DISCONNECTED,
}

@Composable
fun ConnectionsScreen(
    connection: VpnConnectionState,
    customRules: List<CustomRouteRule> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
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
    var showDisconnectAllConfirm by rememberSaveable { mutableStateOf(false) }
    val visibleActive = remember(active, hideDirect) {
        if (hideDirect) active.filterNot { it.direct } else active
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 26.dp),
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
            ) {
                Spacer(Modifier.height(9.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    ) {
                        Text(
                            "连接",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 26.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            connection.nodeName.ifBlank {
                                when (connection.status) {
                                    VpnStatus.CONNECTED -> "实时连接监视"
                                    VpnStatus.CONNECTING -> "正在建立连接"
                                    VpnStatus.ERROR -> "连接失败"
                                    VpnStatus.DISCONNECTED -> "实时连接监视"
                                }
                            },
                            modifier = Modifier.padding(top = 2.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = AppSemanticColors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ConnectionGroupChip(
                                iconRes = R.drawable.ic_nav_connections,
                                text = "已连接 ${active.size}",
                                selected = selectedGroup == ConnectionGroupTab.CONNECTED,
                                onClick = { selectedGroup = ConnectionGroupTab.CONNECTED },
                            )
                            ConnectionGroupChip(
                                iconRes = R.drawable.ic_close,
                                text = "已断开 ${closed.size}",
                                selected = selectedGroup == ConnectionGroupTab.DISCONNECTED,
                                onClick = { selectedGroup = ConnectionGroupTab.DISCONNECTED },
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TrafficCapsule(
                                iconRes = R.drawable.ic_arrow_up,
                                value = ConnectionLabels.formatBytes(snapshot.activeUploadBytes),
                                contentDescription = "当前上传",
                                tint = AppSemanticColors.blue,
                            )
                            TrafficCapsule(
                                iconRes = R.drawable.ic_arrow_down,
                                value = ConnectionLabels.formatBytes(snapshot.activeDownloadBytes),
                                contentDescription = "当前下载",
                                tint = AppSemanticColors.sage,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        when (selectedGroup) {
            ConnectionGroupTab.CONNECTED -> {
                if (active.isEmpty()) {
                    item(key = "active-empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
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
                            totalCount = active.size,
                            hideDirect = hideDirect,
                            onToggleDirect = { hideDirect = !hideDirect },
                            onDisconnectAll = { showDisconnectAllConfirm = true },
                        )
                    }
                    if (visibleActive.isEmpty()) {
                        item(key = "active-filter-empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp),
                            ) {
                                ConnectionEmptyCard(
                                    title = "已隐藏全部直连连接",
                                    detail = "点击上方“显示直连”即可恢复查看。",
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = visibleActive,
                            key = { _, item -> "active-${item.id}" },
                            contentType = { _, _ -> "connection-row" },
                        ) { index, item ->
                            VirtualizedConnectionRow(
                                connection = item,
                                index = index,
                                count = visibleActive.size,
                                customRuleNames = customRuleNames,
                            )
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
                                .padding(horizontal = 18.dp),
                        ) {
                            ConnectionEmptyCard(
                                title = "暂无已断开记录",
                                detail = "本次 VPN 会话中关闭的连接会保留在这里，最多显示最近 50 条。",
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = closed,
                        key = { _, item -> "closed-${item.id}" },
                        contentType = { _, _ -> "connection-row" },
                    ) { index, item ->
                        VirtualizedConnectionRow(
                            connection = item,
                            index = index,
                            count = closed.size,
                            customRuleNames = customRuleNames,
                        )
                    }
                    item(key = "closed-footer") {
                        Text(
                            "保留本次会话最近 50 条已断开连接",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(top = 7.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = AppSemanticColors.subtle,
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
                ServiceController.closeConnections(context)
                showDisconnectAllConfirm = false
            },
        ) {
            Text(
                "将关闭当前 ${active.size} 条活动连接，VPN 本身保持连接。",
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.muted,
            )
        }
    }
}

@Composable
private fun ConnectionGroupChip(
    iconRes: Int,
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val dark = LocalIsDarkTheme.current
    val deep = if (dark) MaterialTheme.colorScheme.primary else Color(0xFF416B58)
    val contentColor = if (selected) {
        if (dark) MaterialTheme.colorScheme.onPrimary else Color.White
    } else {
        AppSemanticColors.muted
    }
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(13.dp),
        color = if (selected) deep else MaterialTheme.colorScheme.surface.copy(alpha = 0.76f),
        border = if (selected) {
            null
        } else {
            BorderStroke(1.dp, AppSemanticColors.line.copy(alpha = 0.9f))
        },
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ConnectionToolbar(
    visibleCount: Int,
    totalCount: Int,
    hideDirect: Boolean,
    onToggleDirect: () -> Unit,
    onDisconnectAll: () -> Unit,
) {
    val semantic = AppSemanticColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .padding(top = 1.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$visibleCount 条活动连接",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
            ),
            color = semantic.muted,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ConnectionActionChip(
                iconRes = if (hideDirect) R.drawable.ic_eye else R.drawable.ic_eye_off,
                text = if (hideDirect) "显示直连" else "隐藏直连",
                tint = semantic.blue,
                background = semantic.blueSoft,
                border = semantic.blue.copy(alpha = 0.24f),
                onClick = onToggleDirect,
            )
            ConnectionActionChip(
                iconRes = R.drawable.ic_unlink,
                text = "断开所有连接",
                tint = semantic.rose,
                background = semantic.roseSoft,
                border = semantic.rose.copy(alpha = 0.28f),
                enabled = totalCount > 0,
                onClick = onDisconnectAll,
            )
        }
    }
}

@Composable
private fun ConnectionActionChip(
    iconRes: Int,
    text: String,
    tint: Color,
    background: Color,
    border: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.45f
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = background.copy(alpha = if (enabled) 1f else 0.55f),
        border = BorderStroke(1.dp, border.copy(alpha = border.alpha * alpha)),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = tint.copy(alpha = alpha),
                modifier = Modifier.size(11.dp),
            )
            Text(
                text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.8.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.sp,
                ),
                color = tint.copy(alpha = alpha),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun VirtualizedConnectionRow(
    connection: ConnectionInfo,
    index: Int,
    count: Int,
    customRuleNames: Map<String, String>,
) {
    val first = index == 0
    val last = index == count - 1
    val shape = RoundedCornerShape(
        topStart = if (first) 22.dp else 0.dp,
        topEnd = if (first) 22.dp else 0.dp,
        bottomStart = if (last) 22.dp else 0.dp,
        bottomEnd = if (last) 22.dp else 0.dp,
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (first || last) 2.dp else 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column {
            if (!first) CompactDivider()
            ConnectionRow(connection, customRuleNames)
        }
    }
}

@Composable
private fun TrafficCapsule(
    iconRes: Int,
    value: String,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = CircleShape,
        color = tint.copy(alpha = 0.14f),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                painterResource(iconRes),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(12.dp),
            )
            Text(
                value,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = tint,
                fontWeight = FontWeight.Bold,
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
            MiniBadge(
                tint = semantic.subtle,
                background = semantic.line.copy(alpha = 0.22f),
                iconRes = R.drawable.ic_nav_connections,
                size = 38.dp,
                corner = 13.dp,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 11.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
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

private enum class RuleTone {
    BLUE,
    SAND,
    SAGE,
    GRAY,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectionRow(
    connection: ConnectionInfo,
    customRuleNames: Map<String, String>,
) {
    val semantic = AppSemanticColors
    val ruleName = ConnectionLabels.ruleName(connection.rule, customRuleNames)
    val networkLabel = connection.network.trim().uppercase()
        .takeIf { it == "TCP" || it == "UDP" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    connection.host,
                    modifier = Modifier.align(Alignment.CenterVertically),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                    ),
                    color = if (connection.connected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        semantic.muted
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_arrow_right),
                        contentDescription = null,
                        tint = semantic.muted,
                        modifier = Modifier.size(12.dp),
                    )
                    ConnectionRulePill(
                        name = ruleName,
                        connected = connection.connected,
                    )
                }
            }
            Row(
                modifier = Modifier.padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ConnectionNodePill(
                    nodeName = connection.nodeName,
                    connected = connection.connected,
                )
            }
        }
        Column(
            modifier = Modifier.padding(start = 8.dp),
            horizontalAlignment = Alignment.End,
        ) {
            if (networkLabel != null) {
                ConnectionProtocolPill(
                    label = networkLabel,
                    connected = connection.connected,
                )
            }
            Row(
                modifier = Modifier.padding(
                    top = if (networkLabel != null) 3.dp else 0.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InlineTraffic(
                    iconRes = R.drawable.ic_arrow_up,
                    label = "上传",
                    value = ConnectionLabels.formatBytes(connection.uploadBytes),
                    tint = if (connection.connected) semantic.blue else semantic.subtle,
                )
                InlineTraffic(
                    iconRes = R.drawable.ic_arrow_down,
                    label = "下载",
                    value = ConnectionLabels.formatBytes(connection.downloadBytes),
                    tint = if (connection.connected) semantic.sage else semantic.subtle,
                )
            }
        }
    }
}

@Composable
private fun ConnectionNodePill(
    nodeName: String,
    connected: Boolean,
) {
    val semantic = AppSemanticColors
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (connected) {
            semantic.sageSoft
        } else {
            semantic.line.copy(alpha = 0.22f)
        },
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_nav_nodes),
                contentDescription = null,
                tint = if (connected) semantic.sage else semantic.subtle,
                modifier = Modifier.size(10.dp),
            )
            Text(
                nodeName,
                modifier = Modifier
                    .padding(start = 3.dp)
                    .widthIn(max = 108.dp),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.sp,
                ),
                color = if (connected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    semantic.muted
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ConnectionRulePill(
    name: String,
    connected: Boolean,
) {
    val semantic = AppSemanticColors
    val tone = if (connected) connectionRuleTone(name) else RuleTone.GRAY
    val background: Color
    val foreground: Color
    when (tone) {
        RuleTone.BLUE -> {
            background = semantic.blueSoft
            foreground = semantic.blue
        }
        RuleTone.SAND -> {
            background = semantic.sandSoft
            foreground = semantic.sand
        }
        RuleTone.SAGE -> {
            background = semantic.sageSoft
            foreground = semantic.sage
        }
        RuleTone.GRAY -> {
            background = semantic.line.copy(alpha = 0.24f)
            foreground = semantic.muted
        }
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = background,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_nav_routing),
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(9.dp),
            )
            Text(
                name,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(start = 2.dp),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.6.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 0.sp,
                ),
                color = foreground,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ConnectionProtocolPill(
    label: String,
    connected: Boolean,
) {
    val semantic = AppSemanticColors
    val background = when {
        !connected -> semantic.line.copy(alpha = 0.22f)
        label == "UDP" -> semantic.sandSoft
        else -> semantic.blueSoft
    }
    val foreground = when {
        !connected -> semantic.muted
        label == "UDP" -> semantic.sand
        else -> semantic.blue
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = background,
        tonalElevation = 0.dp,
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.5.sp,
                lineHeight = 11.sp,
                letterSpacing = 0.25.sp,
            ),
            color = foreground,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

private fun connectionRuleTone(name: String): RuleTone = when {
    name.contains("YouTube", ignoreCase = true) ||
        name.contains("Microsoft", ignoreCase = true) ||
        name.contains("OneDrive", ignoreCase = true) ||
        name.equals("AI", ignoreCase = true) -> RuleTone.BLUE
    name.contains("Google", ignoreCase = true) -> RuleTone.SAND
    name.contains("GitHub", ignoreCase = true) ||
        name.contains("Telegram", ignoreCase = true) ||
        name.contains("Steam", ignoreCase = true) ||
        name.contains("Apple", ignoreCase = true) -> RuleTone.SAGE
    name.contains("直连") ||
        name.contains("默认") ||
        name.contains("国外") ||
        name.contains("局域网") -> RuleTone.GRAY
    else -> RuleTone.BLUE
}

@Composable
private fun InlineTraffic(
    iconRes: Int,
    label: String,
    value: String,
    tint: androidx.compose.ui.graphics.Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(10.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                lineHeight = 11.sp,
            ),
            color = tint,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
