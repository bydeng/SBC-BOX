package io.singbox.compose.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.singbox.compose.core.ConnectionsSnapshot
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus

@Composable
fun ConnectionsScreen(
    connection: VpnConnectionState,
    modifier: Modifier = Modifier,
) {
    val snapshot by ConnectionsBus.state.collectAsStateWithLifecycle()
    val active = snapshot.activeConnections
    val closed = snapshot.closedConnections
    val semantic = AppSemanticColors

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 26.dp),
    ) {
        Spacer(Modifier.height(9.dp))
        ScreenHeader(
            title = "连接",
            subtitle = when (connection.status) {
                VpnStatus.CONNECTED -> "${active.size} 个已连接"
                VpnStatus.CONNECTING -> "正在建立连接"
                VpnStatus.ERROR -> "连接失败"
                VpnStatus.DISCONNECTED -> "实时连接监视"
            },
        )
        Spacer(Modifier.height(11.dp))
        ConnectionOverview(
            snapshot = snapshot,
            connection = connection,
        )
        Spacer(Modifier.height(15.dp))
        SectionLabel(
            text = "已连接",
            modifier = Modifier.padding(horizontal = 4.dp),
            trailing = {
                ConnectionCount(active.size, semantic.blue)
            },
        )
        Spacer(Modifier.height(6.dp))
        if (active.isEmpty()) {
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
        } else {
            GroupedCard {
                active.forEachIndexed { index, item ->
                    if (index > 0) CompactDivider()
                    ConnectionRow(item)
                }
            }
        }

        Spacer(Modifier.height(15.dp))
        SectionLabel(
            text = "已断开",
            modifier = Modifier.padding(horizontal = 4.dp),
            trailing = {
                ConnectionCount(closed.size, semantic.subtle)
            },
        )
        Spacer(Modifier.height(6.dp))
        if (closed.isEmpty()) {
            ConnectionEmptyCard(
                title = "暂无已断开记录",
                detail = "本次 VPN 会话中关闭的连接会保留在这里，最多显示最近 50 条。",
            )
        } else {
            GroupedCard {
                closed.forEachIndexed { index, item ->
                    if (index > 0) CompactDivider()
                    ConnectionRow(item)
                }
            }
            Text(
                "保留本次会话最近 50 条已断开连接",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 7.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = semantic.subtle,
            )
        }
    }
}

@Composable
private fun ConnectionOverview(
    snapshot: ConnectionsSnapshot,
    connection: VpnConnectionState,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val connected = connection.status == VpnStatus.CONNECTED
    val statusTint = when {
        connected -> semantic.blue
        connection.status == VpnStatus.CONNECTING -> semantic.sand
        connection.status == VpnStatus.ERROR -> semantic.rose
        else -> semantic.subtle
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        tonalElevation = 0.dp,
        border = if (dark) BorderStroke(1.dp, semantic.line.copy(alpha = 0.55f)) else null,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiniBadge(
                    tint = statusTint,
                    background = statusTint.copy(alpha = 0.14f),
                    iconRes = R.drawable.ic_nav_connections,
                    size = 36.dp,
                    corner = 12.dp,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp),
                ) {
                    Text(
                        "实时连接",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        connection.nodeName.ifBlank { "等待节点连接" },
                        modifier = Modifier.padding(top = 1.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = semantic.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${snapshot.activeConnections.size} 已连接",
                        style = MaterialTheme.typography.labelLarge,
                        color = semantic.blue,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${snapshot.closedConnections.size} 已断开",
                        modifier = Modifier.padding(top = 1.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = semantic.subtle,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            CompactDivider()
            Spacer(Modifier.height(9.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrafficMetric(
                    iconRes = R.drawable.ic_arrow_up,
                    value = ConnectionLabels.formatBytes(snapshot.activeUploadBytes),
                    label = "当前上传",
                    tint = semantic.blue,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier
                        .size(width = 1.dp, height = 28.dp)
                        .background(semantic.line.copy(alpha = 0.55f)),
                )
                TrafficMetric(
                    iconRes = R.drawable.ic_arrow_down,
                    value = ConnectionLabels.formatBytes(snapshot.activeDownloadBytes),
                    label = "当前下载",
                    tint = semantic.sage,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TrafficMetric(
    iconRes: Int,
    value: String,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp),
        )
        Column(modifier = Modifier.padding(start = 6.dp)) {
            Text(
                value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = AppSemanticColors.muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ConnectionCount(count: Int, tint: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = tint.copy(alpha = 0.14f),
        tonalElevation = 0.dp,
    ) {
        Text(
            count.toString(),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Bold,
        )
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

@Composable
private fun ConnectionRow(connection: ConnectionInfo) {
    val semantic = AppSemanticColors
    val accent = if (connection.connected) semantic.blue else semantic.subtle
    val transport = buildList {
        connection.network.takeIf { it.isNotBlank() }?.let { add(it.uppercase()) }
        connection.protocol.takeIf { it.isNotBlank() }?.let { add(it.uppercase()) }
        connection.destination
            .takeIf { it.isNotBlank() && it != connection.host }
            ?.let { add(it) }
    }.distinct().joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(35.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(
                    if (connection.connected) {
                        R.drawable.ic_globe
                    } else {
                        R.drawable.ic_network
                    },
                ),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
        ) {
            Text(
                connection.host,
                style = MaterialTheme.typography.titleMedium,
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
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (connection.connected) {
                        semantic.sageSoft
                    } else {
                        semantic.line.copy(alpha = 0.22f)
                    },
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_nav_nodes),
                            contentDescription = null,
                            tint = if (connection.connected) semantic.sage else semantic.subtle,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            connection.nodeName,
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .widthIn(max = 122.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = if (connection.connected) {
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
                if (transport.isNotBlank()) {
                    Text(
                        transport,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = semantic.subtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
private fun InlineTraffic(
    iconRes: Int,
    label: String,
    value: String,
    tint: androidx.compose.ui.graphics.Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp),
        )
        Text(
            " $label ",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = AppSemanticColors.subtle,
        )
        Text(
            value,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = tint,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
