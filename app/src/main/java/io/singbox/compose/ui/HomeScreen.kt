package io.singbox.compose.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.UiSnapshot
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    snapshot: UiSnapshot,
    connection: VpnConnectionState,
    onToggleConnection: () -> Unit,
    onOpenNodes: () -> Unit,
    onOpenRouting: () -> Unit,
    onSelectProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = snapshot.selectedProfile
    val favorites = snapshot.profiles.filter { it.favorite }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 24.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        BrandHeader(
            title = "连接中心",
            eyebrow = "PRIVATE NETWORK",
            onMore = onOpenRouting,
        )
        Spacer(Modifier.height(18.dp))
        ConnectionHero(
            connection = connection,
            selected = selected,
            onToggle = onToggleConnection,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeAction(
                title = "切换节点",
                subtitle = selected?.type?.label ?: "未选择",
                icon = {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = AppSemanticColors.blue)
                },
                modifier = Modifier.weight(1f),
                onClick = onOpenNodes,
            )
            HomeAction(
                title = "更新订阅",
                subtitle = "${snapshot.profiles.size} 个节点",
                icon = {
                    Icon(Icons.Rounded.Sync, contentDescription = null, tint = AppSemanticColors.sage)
                },
                modifier = Modifier.weight(1f),
                onClick = onOpenNodes,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeAction(
                title = "分流模式",
                subtitle = when (snapshot.routing.mode) {
                    io.singbox.compose.data.RoutingMode.RULES -> "规则分流"
                    io.singbox.compose.data.RoutingMode.GLOBAL -> "全局代理"
                    io.singbox.compose.data.RoutingMode.DIRECT -> "直接连接"
                },
                icon = {
                    Icon(
                        Icons.Rounded.AccountTree,
                        contentDescription = null,
                        tint = AppSemanticColors.sand,
                    )
                },
                modifier = Modifier.weight(1f),
                onClick = onOpenRouting,
            )
            HomeAction(
                title = "运行状态",
                subtitle = if (connection.status == VpnStatus.CONNECTED) "内核正常" else "等待连接",
                icon = {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = AppSemanticColors.rose)
                },
                modifier = Modifier.weight(1f),
                onClick = {},
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.Star,
                contentDescription = null,
                tint = AppSemanticColors.sand,
                modifier = Modifier.size(18.dp),
            )
            Text(
                "收藏节点",
                modifier = Modifier.padding(start = 7.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "${favorites.size} 个",
                style = MaterialTheme.typography.labelSmall,
                color = AppSemanticColors.subtle,
            )
        }
        Spacer(Modifier.height(8.dp))
        if (favorites.isEmpty()) {
            SectionCard {
                Text(
                    "在节点列表点星标收藏常用节点，之后可从这里直接切换。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                favorites.forEach { profile ->
                    FavoriteNodeCard(
                        profile = profile,
                        selected = profile.id == selected?.id,
                        onClick = { onSelectProfile(profile.id) },
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SelectedNodeCard(
            profile = selected,
            onClick = onOpenNodes,
        )
    }
}

@Composable
private fun ConnectionHero(
    connection: VpnConnectionState,
    selected: ProxyProfile?,
    onToggle: () -> Unit,
) {
    val semantic = AppSemanticColors
    val accent = when (connection.status) {
        VpnStatus.CONNECTED -> semantic.sage
        VpnStatus.CONNECTING -> semantic.blue
        VpnStatus.ERROR -> semantic.rose
        VpnStatus.DISCONNECTED -> semantic.warmGray
    }
    val statusText = when (connection.status) {
        VpnStatus.CONNECTED -> "已连接"
        VpnStatus.CONNECTING -> "正在建立连接"
        VpnStatus.ERROR -> "连接没有完成"
        VpnStatus.DISCONNECTED -> "未连接"
    }
    val pillText = when (connection.status) {
        VpnStatus.CONNECTED -> "已连接 · 安全"
        VpnStatus.CONNECTING -> "正在连接"
        VpnStatus.ERROR -> "连接失败"
        VpnStatus.DISCONNECTED -> "未连接"
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connection.status, connection.startedAt) {
        while (connection.status == VpnStatus.CONNECTED) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val elapsed = if (connection.status == VpnStatus.CONNECTED && connection.startedAt > 0) {
        ((now - connection.startedAt) / 1000).coerceAtLeast(0)
    } else {
        0
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(semantic.heroStart, semantic.heroEnd),
                ),
            )
            .padding(horizontal = 17.dp, vertical = 16.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(pillText, accent)
                Text(
                    text = formatElapsed(elapsed),
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.muted,
                )
            }
            ConnectionOrb(
                status = connection.status,
                accent = accent,
                onClick = onToggle,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp),
            )
            AnimatedContent(targetState = statusText, label = "connection status") {
                Text(
                    text = it,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = connection.nodeName.ifBlank {
                    selected?.let { "${it.name} · ${it.type.label}" } ?: "请先导入一个节点"
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 5.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.muted,
                maxLines = 1,
            )
            if ((connection.status == VpnStatus.ERROR ||
                    connection.status == VpnStatus.DISCONNECTED) &&
                connection.message.isNotBlank()
            ) {
                Text(
                    text = connection.message,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (connection.status == VpnStatus.ERROR) {
                        semantic.rose
                    } else {
                        semantic.sand
                    },
                    maxLines = 3,
                )
            }
            Spacer(Modifier.height(14.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(1.dp)) {
                drawLine(
                    color = semantic.line.copy(alpha = 0.8f),
                    start = Offset.Zero,
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                TrafficValue(
                    label = "上传速度",
                    value = formatRate(connection.traffic.uplink),
                    icon = {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = semantic.muted,
                            modifier = Modifier.size(14.dp),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier
                        .widthOnePx()
                        .height(34.dp)
                        .background(semantic.line),
                )
                TrafficValue(
                    label = "下载速度",
                    value = formatRate(connection.traffic.downlink),
                    icon = {
                        Icon(
                            Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            tint = semantic.muted,
                            modifier = Modifier.size(14.dp),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ConnectionOrb(
    status: VpnStatus,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulse by animateFloatAsState(
        targetValue = if (status == VpnStatus.CONNECTING) 1.08f else 1f,
        label = "orb pulse",
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(156.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = accent.copy(alpha = 0.08f),
                radius = size.minDimension * 0.5f * pulse,
                center = center,
            )
            drawCircle(
                color = accent.copy(alpha = 0.18f),
                radius = size.minDimension * 0.39f * pulse,
                center = center,
            )
            drawCircle(
                color = accent.copy(alpha = 0.34f),
                radius = size.minDimension * 0.32f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }
        Surface(
            modifier = Modifier
                .size(86.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
            color = accent,
            shape = CircleShape,
            shadowElevation = 7.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.PowerSettingsNew,
                    contentDescription = if (status == VpnStatus.CONNECTED) "断开连接" else "连接",
                    tint = Color.White,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
    }
}

@Composable
private fun TrafficValue(
    label: String,
    value: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon()
            Text(
                text = " $value",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AppSemanticColors.subtle,
        )
    }
}

@Composable
private fun HomeAction(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
            Column(Modifier.padding(start = 9.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppSemanticColors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SelectedNodeCard(profile: ProxyProfile?, onClick: () -> Unit) {
    SectionCard(
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppSemanticColors.sageSoft),
                contentAlignment = Alignment.Center,
            ) {
                SingBoxPackageMark(Modifier.size(24.dp), AppSemanticColors.sage)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 11.dp),
            ) {
                Text(
                    text = profile?.name ?: "尚未导入节点",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
                Text(
                    text = profile?.let {
                        "${it.host}:${it.port} · ${it.type.label}"
                    } ?: "点击进入节点页，粘贴链接或订阅",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                    maxLines = 1,
                )
            }
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (profile != null) AppSemanticColors.sage else AppSemanticColors.subtle,
            )
        }
    }
}

@Composable
private fun FavoriteNodeCard(
    profile: ProxyProfile,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .width(176.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    profile.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                )
                Text(
                    "${profile.type.label} · ${profile.latencyMs?.let { "$it ms" } ?: profile.host}",
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppSemanticColors.muted,
                    maxLines = 1,
                )
            }
            if (selected) {
                Text(
                    "当前",
                    modifier = Modifier.padding(start = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppSemanticColors.sage,
                )
            }
        }
    }
}

private fun formatElapsed(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val remaining = seconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, remaining)
}

private fun Modifier.widthOnePx(): Modifier = this.then(
    Modifier.size(width = 1.dp, height = 1.dp),
)
