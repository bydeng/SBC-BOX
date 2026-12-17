package io.singbox.compose.ui.flclash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.core.ConnectionInfo
import io.singbox.compose.core.ConnectionLabels
import io.singbox.compose.core.ConnectionsBus
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.ui.withoutNodeFlagEmoji

private enum class FlClashConnectionGroup {
    CONNECTED,
    DISCONNECTED,
}

@Composable
internal fun FlClashConnectionsScreen(
    connection: VpnConnectionState,
    customRules: List<CustomRouteRule>,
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
    var group by rememberSaveable {
        mutableStateOf(FlClashConnectionGroup.CONNECTED)
    }
    var hideDirect by rememberSaveable { mutableStateOf(false) }
    var confirmDisconnectAll by remember { mutableStateOf(false) }
    val visibleActive = remember(active, hideDirect) {
        if (hideDirect) active.filterNot { it.direct } else active
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(FlClashDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(FlClashDimens.GridSpacing),
    ) {
        item(key = "connections-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        "连接",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        connection.nodeName.withoutNodeFlagEmoji().ifBlank {
                            when (connection.status) {
                                VpnStatus.CONNECTED -> "实时连接监视"
                                VpnStatus.CONNECTING -> "正在建立连接"
                                VpnStatus.ERROR -> "连接失败"
                                VpnStatus.DISCONNECTED -> "VPN 尚未连接"
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FlClashPillButton(
                    text = "全部断开",
                    onClick = { confirmDisconnectAll = true },
                    enabled = active.isNotEmpty(),
                    destructive = true,
                )
            }
        }

        item(key = "connections-summary") {
            FlClashCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlClashConnectionGroupChip(
                        text = "已连接 ${active.size}",
                        selected = group == FlClashConnectionGroup.CONNECTED,
                        modifier = Modifier.weight(1f),
                        onClick = { group = FlClashConnectionGroup.CONNECTED },
                    )
                    FlClashConnectionGroupChip(
                        text = "已断开 ${closed.size}",
                        selected = group == FlClashConnectionGroup.DISCONNECTED,
                        modifier = Modifier.weight(1f),
                        onClick = { group = FlClashConnectionGroup.DISCONNECTED },
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlClashTrafficPill(
                        text = "上传 ${ConnectionLabels.formatBytes(snapshot.activeUploadBytes)}",
                        emphasized = false,
                    )
                    FlClashTrafficPill(
                        text = "下载 ${ConnectionLabels.formatBytes(snapshot.activeDownloadBytes)}",
                        emphasized = true,
                    )
                }
            }
        }

        if (group == FlClashConnectionGroup.CONNECTED && active.isNotEmpty()) {
            item(key = "connections-toolbar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${visibleActive.size} 条活动连接",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlClashPillButton(
                        text = if (hideDirect) "显示直连" else "隐藏直连",
                        onClick = { hideDirect = !hideDirect },
                    )
                }
            }
        }

        val shown = when (group) {
            FlClashConnectionGroup.CONNECTED -> visibleActive
            FlClashConnectionGroup.DISCONNECTED -> closed
        }
        if (shown.isEmpty()) {
            item(key = "connections-empty") {
                FlClashCard {
                    Text(
                        when {
                            group == FlClashConnectionGroup.DISCONNECTED ->
                                "暂无已断开记录。本次 VPN 会话中关闭的连接会保留在这里，最多显示最近 50 条。"
                            active.isNotEmpty() && hideDirect ->
                                "已隐藏全部直连连接，点击“显示直连”即可恢复。"
                            connection.status == VpnStatus.CONNECTED ->
                                "暂无活动连接。打开应用或刷新网页后会实时显示。"
                            connection.status == VpnStatus.CONNECTING ->
                                "正在等待连接建立。"
                            else -> "连接 VPN 后会显示当前访问的域名、规则、节点和流量。"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(
                items = shown,
                key = { item ->
                    "${if (item.connected) "active" else "closed"}-${item.id}"
                },
            ) { item ->
                FlClashConnectionCard(
                    connection = item,
                    customRuleNames = customRuleNames,
                )
            }
        }
    }

    if (confirmDisconnectAll) {
        FlClashDialog(
            title = "断开所有连接？",
            onDismissRequest = { confirmDisconnectAll = false },
            confirmText = "全部断开",
            onConfirm = {
                onDisconnectAll()
                confirmDisconnectAll = false
            },
            dismissText = "取消",
        ) {
            Text(
                "将关闭当前 ${active.size} 条活动连接，VPN 本身保持连接。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FlClashConnectionGroupChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(FlClashDimens.PillCorner),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        ),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun FlClashTrafficPill(
    text: String,
    emphasized: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(FlClashDimens.PillCorner),
        color = if (emphasized) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (emphasized) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun FlClashConnectionCard(
    connection: ConnectionInfo,
    customRuleNames: Map<String, String>,
) {
    val ruleName = ConnectionLabels.ruleName(connection.rule, customRuleNames)
    val protocol = connection.network.trim().uppercase()
        .takeIf { it == "TCP" || it == "UDP" }
    FlClashCard(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        connection.host.ifBlank { connection.destination },
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (connection.connected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "›",
                        modifier = Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlClashMiniPill(
                        text = ruleName,
                        emphasized = connection.connected,
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FlClashMiniPill(
                        text = connection.nodeName.withoutNodeFlagEmoji().ifBlank { "未知节点" },
                        emphasized = connection.connected,
                    )
                    if (connection.direct && connection.connected) {
                        FlClashMiniPill(text = "直连", emphasized = false)
                    }
                }
            }
            Column(
                modifier = Modifier.padding(start = 8.dp),
                horizontalAlignment = Alignment.End,
            ) {
                if (protocol != null) {
                    FlClashMiniPill(
                        text = protocol,
                        emphasized = connection.connected,
                    )
                }
                Text(
                    "↑ ${ConnectionLabels.formatBytes(connection.uploadBytes)}",
                    modifier = Modifier.padding(top = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    "↓ ${ConnectionLabels.formatBytes(connection.downloadBytes)}",
                    modifier = Modifier.padding(top = 1.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FlClashMiniPill(
    text: String,
    emphasized: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(FlClashDimens.PillCorner),
        color = if (emphasized) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (emphasized) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
