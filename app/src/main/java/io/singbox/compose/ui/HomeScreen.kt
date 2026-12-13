package io.singbox.compose.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PowerSettingsNew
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.singbox.compose.BuildConfig
import io.singbox.compose.core.ConnectionStateBus
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.UiSnapshot
import io.nekohasekai.libbox.Libbox
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    snapshot: UiSnapshot,
    connection: VpnConnectionState,
    onToggleConnection: () -> Unit,
    onOpenNodes: () -> Unit,
    onOpenRouting: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onFavorite: (String, Boolean) -> Unit,
    onUpdateSubscription: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = snapshot.selectedProfile
    val favorites = snapshot.profiles.filter { it.favorite }
    val activeSubscription = selected?.subscriptionId
        ?.let { id -> snapshot.subscriptions.firstOrNull { it.id == id } }
        ?: snapshot.subscriptions.maxByOrNull { it.updatedAt }
    val coreVersion = remember {
        runCatching { Libbox.version() }
            .getOrNull()
            ?.takeUnless { it.isBlank() || it.equals("unknown", ignoreCase = true) }
            ?: BuildConfig.CORE_VERSION
    }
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeAction(
                title = "切换节点",
                subtitle = selected?.let {
                    "${it.listDisplayName()} · ${
                        it.latencyMs?.let { latency -> "$latency ms" } ?: "未测速"
                    }"
                } ?: "尚未选择节点",
                icon = {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = AppSemanticColors.blue)
                },
                modifier = Modifier.weight(1f),
                onClick = onOpenNodes,
            )
            HomeAction(
                title = "更新订阅",
                subtitle = activeSubscription?.name
                    ?: snapshot.subscriptionName.ifBlank { "尚未添加订阅" },
                icon = {
                    Icon(Icons.Rounded.Sync, contentDescription = null, tint = AppSemanticColors.sage)
                },
                modifier = Modifier.weight(1f),
                onClick = { activeSubscription?.let { onUpdateSubscription(it.id) } },
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                subtitle = "sing-box $coreVersion",
                icon = {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = AppSemanticColors.rose)
                },
                modifier = Modifier.weight(1f),
                onClick = {},
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "收藏节点",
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
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                favorites.forEach { profile ->
                    NodeCard(
                        profile = profile,
                        selected = profile.id == selected?.id,
                        onClick = { onSelectProfile(profile.id) },
                        onFavorite = { onFavorite(profile.id, !profile.favorite) },
                        onMore = onOpenNodes,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionHero(
    connection: VpnConnectionState,
    selected: ProxyProfile?,
    onToggle: () -> Unit,
) {
    val semantic = AppSemanticColors
    val accent by animateColorAsState(
        targetValue = when (connection.status) {
            VpnStatus.CONNECTED -> semantic.sage
            VpnStatus.CONNECTING -> semantic.blue
            VpnStatus.ERROR -> semantic.rose
            VpnStatus.DISCONNECTED -> semantic.warmGray
        },
        animationSpec = tween(280),
        label = "connection accent",
    )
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val traffic by ConnectionStateBus.traffic.collectAsStateWithLifecycle()
    LaunchedEffect(connection.status, connection.startedAt, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (connection.status == VpnStatus.CONNECTED) {
                now = System.currentTimeMillis()
                delay(1000)
            }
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
                    value = formatRate(traffic.uplink),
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
                    value = formatRate(traffic.downlink),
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
    val pulse = remember { Animatable(1f) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 520f),
        label = "orb press scale",
    )
    LaunchedEffect(status) {
        if (status == VpnStatus.CONNECTING) {
            pulse.animateTo(
                targetValue = 1.08f,
                animationSpec = infiniteRepeatable(
                    animation = tween(850),
                    repeatMode = RepeatMode.Reverse,
                ),
            )
        } else {
            pulse.animateTo(1f, tween(220))
        }
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(156.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = accent.copy(alpha = 0.08f),
                radius = size.minDimension * 0.5f * pulse.value,
                center = center,
            )
            drawCircle(
                color = accent.copy(alpha = 0.18f),
                radius = size.minDimension * 0.39f * pulse.value,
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
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                ),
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 9.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppSemanticColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun ProxyProfile.listDisplayName(): String {
    var value = name.trim()
    while (value.isNotEmpty()) {
        val first = value.codePointAt(0)
        if (first !in 0x1F1E6..0x1F1FF) break
        value = value.substring(Character.charCount(first)).trimStart()
    }
    return value.ifBlank { name }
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
