package io.singbox.compose.ui.transit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.R
import io.singbox.compose.core.ConnectionInfo
import io.singbox.compose.core.ConnectionLabels
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.ui.AppSemanticColors
import io.singbox.compose.ui.withoutNodeFlagEmoji

internal enum class TransitConnectionTab {
    CONNECTED,
    DISCONNECTED,
}

/**
 * 「线路」风格的连接页：进行中 / 已断开标签、代理与直连比例条、
 * 左缘色条（绿=直连、红=拦截、蓝=代理）的通栏连接列表。
 */
@Composable
internal fun TransitConnectionsBody(
    connection: VpnConnectionState,
    active: List<ConnectionInfo>,
    closed: List<ConnectionInfo>,
    visibleActive: List<ConnectionInfo>,
    selectedGroup: TransitConnectionTab,
    onSelectGroup: (TransitConnectionTab) -> Unit,
    hideDirect: Boolean,
    onToggleDirect: () -> Unit,
    sortByTraffic: Boolean,
    onToggleSort: () -> Unit,
    onDisconnectAll: () -> Unit,
    customRuleNames: Map<String, String>,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val groups = listOf(
        TransitTabLabel("connected", "进行中 ${active.size}"),
        TransitTabLabel("disconnected", "已断开 ${closed.size}"),
    )
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "header") {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 16.dp, top = 4.dp)
                        .heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "连接",
                        modifier = Modifier.weight(1f),
                        style = TransitType.PageTitle,
                        color = semantic.ink,
                        maxLines = 1,
                    )
                    TransitTextButton(
                        text = "全部断开",
                        onClick = onDisconnectAll,
                        enabled = active.isNotEmpty(),
                        color = semantic.rose,
                        backgroundColor = if (active.isNotEmpty()) semantic.roseSoft else null,
                        borderColor = if (active.isNotEmpty()) semantic.roseLine else null,
                    )
                }
                TransitUnderlineTabs(
                    tabs = groups,
                    selectedId = if (selectedGroup == TransitConnectionTab.CONNECTED) {
                        "connected"
                    } else {
                        "disconnected"
                    },
                    onSelect = { id ->
                        onSelectGroup(
                            if (id == "connected") {
                                TransitConnectionTab.CONNECTED
                            } else {
                                TransitConnectionTab.DISCONNECTED
                            },
                        )
                    },
                )
            }
        }
        when (selectedGroup) {
            TransitConnectionTab.CONNECTED -> {
                if (active.isEmpty()) {
                    item(key = "active-empty") {
                        TransitEmptyState(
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
                } else {
                    item(key = "ratio") {
                        TransitConnectionRatio(active = active)
                    }
                    item(key = "toolbar") {
                        TransitConnectionToolbar(
                            hideDirect = hideDirect,
                            onToggleDirect = onToggleDirect,
                            sortByTraffic = sortByTraffic,
                            onToggleSort = onToggleSort,
                        )
                    }
                    if (visibleActive.isEmpty()) {
                        item(key = "active-filter-empty") {
                            TransitEmptyState(
                                title = "已隐藏全部直连连接",
                                detail = "点击上方“显示直连”即可恢复查看。",
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = visibleActive,
                            key = { _, item -> item.id },
                        ) { index, item ->
                            val isFirst = index == 0
                            val isLast = index == visibleActive.lastIndex
                            val shape = RoundedCornerShape(
                                topStart = if (isFirst) 16.dp else 0.dp,
                                topEnd = if (isFirst) 16.dp else 0.dp,
                                bottomStart = if (isLast) 16.dp else 0.dp,
                                bottomEnd = if (isLast) 16.dp else 0.dp,
                            )
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = 16.dp)
                                    .clip(shape)
                                    .background(androidx.compose.material3.MaterialTheme.colorScheme.surface)
                                    .border(1.dp, semantic.line, shape),
                            ) {
                                TransitConnectionRow(
                                    connection = item,
                                    customRuleNames = customRuleNames,
                                    dimmed = false,
                                )
                                if (!isLast) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 18.dp),
                                        color = semantic.lineSoft,
                                        thickness = 1.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            TransitConnectionTab.DISCONNECTED -> {
                if (closed.isEmpty()) {
                    item(key = "closed-empty") {
                        TransitEmptyState(
                            title = "暂无已断开记录",
                            detail = "本次 VPN 会话中关闭的连接会保留在这里，最多显示最近 50 条。",
                        )
                    }
                } else {
                    item(key = "closed-spacer") { Spacer(Modifier.height(12.dp)) }
                    itemsIndexed(
                        items = closed,
                        key = { _, item -> item.id },
                    ) { index, item ->
                        val isFirst = index == 0
                        val isLast = index == closed.lastIndex
                        val shape = RoundedCornerShape(
                            topStart = if (isFirst) 16.dp else 0.dp,
                            topEnd = if (isFirst) 16.dp else 0.dp,
                            bottomStart = if (isLast) 16.dp else 0.dp,
                            bottomEnd = if (isLast) 16.dp else 0.dp,
                        )
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .clip(shape)
                                .background(androidx.compose.material3.MaterialTheme.colorScheme.surface)
                                .border(1.dp, semantic.line, shape),
                        ) {
                            TransitConnectionRow(
                                connection = item,
                                customRuleNames = customRuleNames,
                                dimmed = true,
                            )
                            if (!isLast) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 18.dp),
                                    color = semantic.lineSoft,
                                    thickness = 1.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransitEmptyState(
    title: String,
    detail: String,
) {
    val semantic = AppSemanticColors
    TransitCard(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp),
        ) {
            Text(title, style = TransitType.ItemTitle, color = semantic.ink)
            Text(
                detail,
                modifier = Modifier.padding(top = 4.dp),
                style = TransitType.Body,
                color = semantic.ink2,
            )
        }
    }
}

@Composable
private fun TransitConnectionRatio(active: List<ConnectionInfo>) {
    val semantic = AppSemanticColors
    val directCount = active.count { it.direct }
    val proxyCount = active.size - directCount
    val nodeNames = active
        .filterNot { it.direct }
        .map { it.nodeName.withoutNodeFlagEmoji() }
        .filter { it.isNotBlank() && it != "直连" && it != "拦截" }
        .distinct()
    val proxySubtitle = when {
        nodeNames.isEmpty() -> "走主节点"
        nodeNames.size == 1 -> nodeNames[0]
        else -> "${nodeNames[0]} 等 ${nodeNames.size} 个节点"
    }
    TransitCard(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "代理 $proxyCount",
                    style = TransitType.Action.copy(fontWeight = FontWeight.Bold),
                    color = semantic.sky,
                    maxLines = 1,
                )
                Text(
                    text = "直连 $directCount",
                    style = TransitType.Action.copy(fontWeight = FontWeight.Bold),
                    color = semantic.ok,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(semantic.surface2),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (proxyCount > 0) {
                    Box(
                        modifier = Modifier
                            .weight(proxyCount.toFloat())
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(semantic.sky),
                    )
                }
                if (directCount > 0) {
                    Box(
                        modifier = Modifier
                            .weight(directCount.toFloat())
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(semantic.ok),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = proxySubtitle,
                    modifier = Modifier.weight(1f),
                    style = TransitType.Tab,
                    color = semantic.ink2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "不经过节点",
                    style = TransitType.Tab,
                    color = semantic.ink2,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TransitConnectionToolbar(
    hideDirect: Boolean,
    onToggleDirect: () -> Unit,
    sortByTraffic: Boolean,
    onToggleSort: () -> Unit,
) {
    val semantic = AppSemanticColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TransitTextButton(
            text = if (hideDirect) "显示直连" else "隐藏直连",
            onClick = onToggleDirect,
            color = if (hideDirect) semantic.sky else semantic.ink2,
            backgroundColor = if (hideDirect) semantic.skySoft else null,
            borderColor = if (hideDirect) semantic.skyLine else null,
            iconRes = if (hideDirect) R.drawable.ic_eye else R.drawable.ic_eye_off,
        )
        TransitTextButton(
            text = "按流量排序",
            onClick = onToggleSort,
            color = if (sortByTraffic) semantic.sky else semantic.ink2,
            backgroundColor = if (sortByTraffic) semantic.skySoft else null,
            borderColor = if (sortByTraffic) semantic.skyLine else null,
            iconRes = if (sortByTraffic) R.drawable.ic_check else null,
        )
    }
}

@Composable
private fun TransitConnectionRow(
    connection: ConnectionInfo,
    customRuleNames: Map<String, String>,
    dimmed: Boolean,
) {
    val semantic = AppSemanticColors
    val ruleName = ConnectionLabels.ruleName(connection.rule, customRuleNames)
    val nodeText = connection.nodeName.withoutNodeFlagEmoji()
    val blocked = nodeText == "拦截"
    val barColor = when {
        connection.direct -> semantic.ok
        blocked -> semantic.rose
        else -> semantic.sky
    }
    val nodeLabel = nodeText.ifBlank { if (connection.direct) "直连" else "未知节点" }
    val subtitle = listOf(nodeLabel, ruleName.takeIf { it.isNotBlank() })
        .filterNotNull()
        .joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .then(if (dimmed) Modifier.alpha(0.72f) else Modifier)
            .drawBehind {
                val top = 10.dp.toPx()
                val bottom = (size.height - 10.dp.toPx()).coerceAtLeast(top)
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(0f, top),
                    size = Size(3.5.dp.toPx(), bottom - top),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            .padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = connection.host,
                style = TransitType.ItemTitle.copy(fontSize = 14.sp),
                color = semantic.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                modifier = Modifier.padding(top = 2.dp),
                style = TransitType.Tab,
                color = semantic.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "↓ ${ConnectionLabels.formatBytes(connection.downloadBytes)}",
                style = TransitType.Latency,
                color = semantic.ink,
                maxLines = 1,
            )
            Text(
                text = "↑ ${ConnectionLabels.formatBytes(connection.uploadBytes)}",
                modifier = Modifier.padding(top = 2.dp),
                style = TransitType.Tab.copy(fontFeatureSettings = "tnum"),
                color = semantic.muted,
                maxLines = 1,
            )
        }
    }
}
