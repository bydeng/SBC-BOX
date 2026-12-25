package io.singbox.compose.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.R
import io.singbox.compose.core.ConnectionStateBus
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.core.connectionRouteKey
import io.singbox.compose.data.IpLookupState
import io.singbox.compose.data.NetworkInsights
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.ThemeStyle
import io.singbox.compose.data.TunImplementation
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.data.UnlockState
import io.singbox.compose.data.UnlockStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    snapshot: UiSnapshot,
    connection: VpnConnectionState,
    onToggleConnection: () -> Unit,
    onOpenNodes: () -> Unit,
    onOpenUnlock: () -> Unit,
    onRestartKernel: () -> Unit,
    onUpdateAllSubscriptions: () -> Unit,
) {
    val selected = snapshot.selectedProfile
    val connected = connection.status == VpnStatus.CONNECTED
    val routeKey = connectionRouteKey(selected?.id, connection)

    val rawIpState by NetworkInsights.ipState.collectAsStateWithLifecycle()
    val ipState = rawIpState.forRoute(routeKey)
    val unlockState by NetworkInsights.unlockState.collectAsStateWithLifecycle()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    LaunchedEffect(connected, routeKey, ipState) {
        if (connected && ipState is IpLookupState.Idle) {
            NetworkInsights.refreshExitIp(routeKey)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppDimens.ScreenHorizontal)
            .padding(bottom = 24.dp),
    ) {
        Spacer(Modifier.height(10.dp))
        BrandHeader(
            title = "SBC-BOX",
            eyebrow = "sing-box ${coreVersion()} · arm64-v8a",
            onMore = if (snapshot.subscriptions.isNotEmpty()) {
                onUpdateAllSubscriptions
            } else {
                null
            },
            actionDescription = "更新全部订阅",
        )
        Spacer(Modifier.height(10.dp))
        ConnectionHero(
            connection = connection,
            selected = selected,
            tunMode = snapshot.settings.tunImplementation,
            onToggle = onToggleConnection,
            onOpenNodes = onOpenNodes,
        )
        Spacer(Modifier.height(9.dp))
        TrafficRow(connectionStatus = connection.status)
        Spacer(Modifier.height(9.dp))
        CurrentLineCard(
            profile = selected,
            routingMode = snapshot.routing.mode,
            onOpenNodes = onOpenNodes,
        )
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            ExitIpModule(
                state = ipState,
                connected = connected,
                onRetry = {
                    if (connected) {
                        scope.launch { NetworkInsights.refreshExitIp(routeKey, force = true) }
                    }
                },
                modifier = Modifier.weight(1f),
            )
            UnlockModule(
                state = if (unlockState.routeKey == routeKey) unlockState else UnlockState(),
                onClick = onOpenUnlock,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(9.dp))
        KernelCard(
            snapshot = snapshot,
            connectionStatus = connection.status,
            onRestart = onRestartKernel,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ConnectionHero(
    connection: VpnConnectionState,
    selected: ProxyProfile?,
    tunMode: TunImplementation,
    onToggle: () -> Unit,
    onOpenNodes: () -> Unit,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val connected = connection.status == VpnStatus.CONNECTED
    val connecting = connection.status == VpnStatus.CONNECTING
    val statusText = when (connection.status) {
        VpnStatus.CONNECTED -> "已连接"
        VpnStatus.CONNECTING -> "正在连接"
        VpnStatus.ERROR -> "连接失败"
        VpnStatus.DISCONNECTED -> "未连接"
    }
    val statusColor = when (connection.status) {
        VpnStatus.CONNECTED -> semantic.ok
        VpnStatus.CONNECTING -> semantic.sky
        VpnStatus.ERROR -> semantic.rose
        VpnStatus.DISCONNECTED -> semantic.muted
    }
    val statusTextColor = when (connection.status) {
        VpnStatus.CONNECTED -> semantic.ok
        VpnStatus.CONNECTING -> semantic.skyInk
        VpnStatus.ERROR -> semantic.roseInk
        VpnStatus.DISCONNECTED -> semantic.muted
    }
    val statusBackground = when (connection.status) {
        VpnStatus.CONNECTED -> if (dark) semantic.surface2 else semantic.okSoft
        VpnStatus.CONNECTING -> semantic.skySoft
        VpnStatus.ERROR -> semantic.roseSoft
        VpnStatus.DISCONNECTED -> semantic.surface2
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connection.status, connection.startedAt) {
        while (connection.status == VpnStatus.CONNECTED) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val elapsed = if (connected && connection.startedAt > 0) {
        ((now - connection.startedAt) / 1_000).coerceAtLeast(0)
    } else {
        0L
    }
    val label = when (connection.status) {
        VpnStatus.CONNECTED -> "已连接时长"
        VpnStatus.CONNECTING -> "正在建立连接"
        VpnStatus.ERROR -> "连接失败"
        VpnStatus.DISCONNECTED -> "连接时长"
    }
    val timeText = when {
        connected -> formatElapsed(elapsed)
        connection.status == VpnStatus.ERROR -> "--:--:--"
        connection.status == VpnStatus.CONNECTING -> "--:--:--"
        else -> "00:00:00"
    }
    val actionLabel = when (connection.status) {
        VpnStatus.CONNECTED -> "断开连接"
        VpnStatus.CONNECTING -> "取消连接"
        VpnStatus.ERROR -> "重新连接"
        VpnStatus.DISCONNECTED -> "立即连接"
    }
    val tunLabel = when (tunMode) {
        TunImplementation.GVISOR -> "gVisor"
        TunImplementation.SYSTEM -> "System"
        TunImplementation.MIXED -> "Mixed"
    }
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(218.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd)))
            .border(1.dp, semantic.heroBorder, shape),
    ) {
        HeroWaves(
            modifier = Modifier.matchParentSize(),
            dark = dark,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 14.dp, top = 13.dp, bottom = 14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(50))
                        .background(statusBackground)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(statusTextColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(statusTextColor),
                        )
                    }
                    Spacer(Modifier.size(5.dp))
                    Text(
                        statusText,
                        style = TextStyle(
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = statusTextColor,
                    )
                }
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(50))
                        .background(semantic.heroChipBg)
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "TUN · $tunLabel",
                        style = TextStyle(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp,
                        ),
                        color = semantic.heroMuted,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    label,
                    style = TextStyle(
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = semantic.heroMuted,
                )
                Text(
                    timeText,
                    modifier = Modifier.padding(top = 3.dp),
                    style = TextStyle(
                        fontSize = 44.sp,
                        lineHeight = 46.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = semantic.heroText,
                    maxLines = 1,
                )
                Spacer(Modifier.height(7.dp))
                val nodeShape = RoundedCornerShape(50)
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(nodeShape)
                        .background(semantic.heroNodeBg)
                        .border(1.dp, semantic.heroNodeBorder, nodeShape)
                        .clickable(onClick = onOpenNodes)
                        .padding(start = 5.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selected != null) {
                        RegionBadge(
                            name = selected.name,
                            size = 24.dp,
                            fontSize = 10.sp,
                        )
                        Text(
                            selected.compactDisplayName(),
                            modifier = Modifier
                                .padding(start = 7.dp)
                                .width(112.dp),
                            style = TextStyle(
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = semantic.heroText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        selected.latencyMs?.let { latency ->
                            Spacer(Modifier.width(7.dp))
                            Text(
                                "$latency ms",
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(semantic.sageSoft)
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = semantic.heroPrimaryInk,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Text(
                            "尚未选择节点 · 点击选择",
                            modifier = Modifier.padding(horizontal = 8.dp),
                            style = TextStyle(
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = semantic.heroText,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(semantic.heroActionStart, semantic.heroActionEnd),
                        ),
                    )
                    .clickable(onClick = onToggle),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(
                        if (connecting) R.drawable.ic_power_connecting else R.drawable.ic_power,
                    ),
                    contentDescription = null,
                    tint = semantic.heroActionInk,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.size(7.dp))
                Text(
                    actionLabel,
                    style = TextStyle(
                        fontSize = 13.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp,
                    ),
                    color = semantic.heroActionInk,
                )
            }
        }
    }
}

@Composable
private fun HeroWaves(
    modifier: Modifier = Modifier,
    dark: Boolean,
) {
    val semantic = AppSemanticColors
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sx = w / 358f
        val sy = h / 218f
        fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
        drawCircle(
            color = semantic.coral.copy(alpha = if (dark) 0.28f else 0.80f),
            radius = 20f * sx,
            center = p(304f, 132f),
        )
        val alphas = if (dark) listOf(0.08f, 0.10f, 0.12f) else listOf(0.16f, 0.24f, 0.32f)
        fun wavePath(points: List<Pair<Float, Float>>): Path = Path().apply {
            moveTo(points.first().first * sx, points.first().second * sy)
            var index = 1
            while (index + 1 < points.size) {
                val c1 = points[index]
                val c2 = points[index + 1]
                val end = points[index + 2]
                cubicTo(
                    c1.first * sx, c1.second * sy,
                    c2.first * sx, c2.second * sy,
                    end.first * sx, end.second * sy,
                )
                index += 3
            }
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        val paths = listOf(
            wavePath(
                listOf(
                    0f to 152f,
                    52f to 138f, 108f to 164f, 180f to 152f,
                    252f to 140f, 300f to 144f, 358f to 130f,
                ),
            ),
            wavePath(
                listOf(
                    0f to 170f,
                    64f to 156f, 128f to 182f, 202f to 170f,
                    268f to 160f, 316f to 164f, 358f to 152f,
                ),
            ),
            wavePath(
                listOf(
                    0f to 190f,
                    68f to 178f, 134f to 200f, 208f to 188f,
                    274f to 178f, 322f to 180f, 358f to 170f,
                ),
            ),
        )
        for (index in paths.indices) {
            drawPath(
                path = paths[index],
                color = semantic.sky.copy(alpha = alphas[index]),
            )
        }
    }
}

@Composable
private fun TrafficRow(connectionStatus: VpnStatus) {
    val traffic by ConnectionStateBus.traffic.collectAsStateWithLifecycle()
    val upHistory = remember { mutableStateListOf<Long>() }
    val downHistory = remember { mutableStateListOf<Long>() }
    LaunchedEffect(connectionStatus) {
        while (true) {
            val snapshot = ConnectionStateBus.traffic.value
            upHistory.add(snapshot.uplink)
            downHistory.add(snapshot.downlink)
            while (upHistory.size > 16) upHistory.removeAt(0)
            while (downHistory.size > 16) downHistory.removeAt(0)
            delay(900)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        TrafficCard(
            iconRes = R.drawable.ic_arrow_up,
            label = "上传",
            value = formatRateParts(traffic.uplink),
            up = true,
            history = upHistory,
            modifier = Modifier.weight(1f),
        )
        TrafficCard(
            iconRes = R.drawable.ic_arrow_down,
            label = "下载",
            value = formatRateParts(traffic.downlink),
            up = false,
            history = downHistory,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TrafficCard(
    @DrawableRes iconRes: Int,
    label: String,
    value: Pair<String, String>,
    up: Boolean,
    history: List<Long>,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(18.dp)
    val tint = if (up) semantic.sky else semantic.coral
    val labelTint = if (up) semantic.skyInk else semantic.coralInk
    val background = if (dark) {
        if (up) {
            Brush.linearGradient(listOf(semantic.surface2, semantic.surface2))
        } else {
            Brush.linearGradient(listOf(semantic.coralSoft, semantic.coralSoft))
        }
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surface,
                if (up) semantic.skySoft else semantic.coralSoft,
            ),
        )
    }
    val borderColor = if (up) {
        semantic.skyLine
    } else {
        semantic.coral.copy(alpha = if (dark) 0.28f else 0.38f)
    }
    Column(
        modifier = modifier
            .height(66.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 7.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = labelTint,
                    modifier = Modifier.size(11.dp),
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    label,
                    style = TextStyle(
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = labelTint,
                    maxLines = 1,
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    value.first,
                    style = TextStyle(
                        fontSize = 17.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = semantic.ink,
                    maxLines = 1,
                )
                Text(
                    value.second,
                    modifier = Modifier.padding(start = 2.dp, bottom = 1.dp),
                    style = TextStyle(
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = semantic.muted,
                    maxLines = 1,
                )
            }
        }
        Sparkline(
            values = history,
            color = tint,
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp),
        )
    }
}

@Composable
private fun Sparkline(
    values: List<Long>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val baseline = AppSemanticColors.line.copy(alpha = 0.55f)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        if (values.size < 2) {
            drawLine(
                color = baseline,
                start = Offset(0f, h - 1f),
                end = Offset(w, h - 1f),
                strokeWidth = 1.4.dp.toPx(),
            )
            return@Canvas
        }
        val max = values.max().coerceAtLeast(1L).toFloat()
        val step = w / (values.size - 1).toFloat()
        val pad = 2.dp.toPx()
        val usable = (h - pad * 2f).coerceAtLeast(1f)
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = index * step
            val ratio = (value / max).coerceIn(0f, 1f)
            val y = h - pad - ratio * usable
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
private fun CurrentLineCard(
    profile: ProxyProfile?,
    routingMode: RoutingMode,
    onOpenNodes: () -> Unit,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(22.dp)
    val background = if (dark) {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface))
    } else {
        Brush.linearGradient(listOf(semantic.skySoft, MaterialTheme.colorScheme.surface))
    }
    val modeLabel = when (routingMode) {
        RoutingMode.RULES -> "规则分流"
        RoutingMode.GLOBAL -> "全局代理"
        RoutingMode.DIRECT -> "直接连接"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, semantic.cardBorderStrong, shape)
            .clickable(onClick = onOpenNodes)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RegionBadge(
            name = profile?.name.orEmpty(),
            size = 34.dp,
            fontSize = 11.sp,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
        ) {
            Text(
                if (profile != null) {
                    "当前线路 · ${profile.compactDisplayName()}"
                } else {
                    "尚未选择线路"
                },
                style = TextStyle(
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = semantic.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    if (profile != null) {
                        append(profile.type.label)
                        profile.latencyMs?.let { append(" · $it ms") }
                        append(" · ")
                    }
                    append(modeLabel)
                },
                modifier = Modifier.padding(top = 2.dp),
                style = TextStyle(
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = semantic.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, semantic.cardBorderStrong, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_arrow_forward),
                contentDescription = null,
                tint = semantic.link,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun ExitIpModule(
    state: IpLookupState,
    connected: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    var hideIp by rememberSaveable { mutableStateOf(true) }
    val shape = RoundedCornerShape(20.dp)
    val background = if (dark) {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface))
    } else {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, semantic.skySoft.copy(alpha = 0.72f)))
    }
    Column(
        modifier = modifier
            .height(114.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, semantic.cardBorderStrong, shape)
            .clickable(enabled = state is IpLookupState.Failed && connected, onClick = onRetry)
            .padding(start = 12.dp, end = 10.dp, top = 11.dp, bottom = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToneTile(
                    tone = AppTone.SKY,
                    size = 24.dp,
                    corner = 8.dp,
                    iconRes = R.drawable.ic_globe,
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    "出口 IP",
                    style = TextStyle(
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = semantic.ink2,
                    maxLines = 1,
                )
            }
            Icon(
                painterResource(if (hideIp) R.drawable.ic_eye else R.drawable.ic_eye_off),
                contentDescription = if (hideIp) "显示出口 IP" else "隐藏出口 IP",
                tint = semantic.iconMuted,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable { hideIp = !hideIp }
                    .padding(2.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        when {
            !connected -> {
                Text(
                    "未连接",
                    style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                    color = semantic.ink,
                    maxLines = 1,
                )
                Text(
                    "连接后显示出口 IP",
                    modifier = Modifier.padding(top = 5.dp),
                    style = TextStyle(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                    color = semantic.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            state is IpLookupState.Loading -> {
                Text(
                    "查询中…",
                    style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                    color = semantic.ink,
                    maxLines = 1,
                )
                Text(
                    "正在获取出口信息",
                    modifier = Modifier.padding(top = 5.dp),
                    style = TextStyle(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                    color = semantic.muted,
                    maxLines = 1,
                )
            }
            state is IpLookupState.Ready -> {
                val info = state.info
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RegionBadge(
                        name = info.countryName,
                        code = info.countryCode,
                        size = 24.dp,
                        fontSize = 10.sp,
                    )
                    Text(
                        info.countryName,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 5.dp),
                        style = TextStyle(
                            fontSize = 14.5.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = semantic.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (info.countryCode.isNotBlank()) {
                        Text(
                            info.countryCode,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(semantic.okSoft)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            style = TextStyle(
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = semantic.ok,
                        )
                    }
                }
                Text(
                    if (hideIp) info.maskedIp else info.ip,
                    modifier = Modifier.padding(top = 5.dp),
                    style = TextStyle(
                        fontSize = 15.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = semantic.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(info.asn, info.isp).filter(String::isNotBlank).joinToString(" · ")
                        .ifBlank { "未知运营商" },
                    modifier = Modifier.padding(top = 5.dp),
                    style = TextStyle(
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = semantic.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            state is IpLookupState.Failed -> {
                Text(
                    "暂不可用",
                    style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                    color = semantic.ink,
                    maxLines = 1,
                )
                Text(
                    "点击重试 · ${state.message}",
                    modifier = Modifier.padding(top = 5.dp),
                    style = TextStyle(fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                    color = semantic.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            else -> {
                Text(
                    "等待查询",
                    style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                    color = semantic.ink,
                    maxLines = 1,
                )
                Text(
                    "连接后自动获取",
                    modifier = Modifier.padding(top = 5.dp),
                    style = TextStyle(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                    color = semantic.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun UnlockModule(
    state: UnlockState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(20.dp)
    val background = if (dark) {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface))
    } else {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, semantic.coralSoft.copy(alpha = 0.6f)))
    }
    val borderColor = if (dark) semantic.cardBorderStrong else semantic.coral.copy(alpha = 0.24f)
    val total = NetworkInsights.services.size
    val hasResult = state.results.isNotEmpty()
    Column(
        modifier = modifier
            .height(114.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 10.dp, top = 11.dp, bottom = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToneTile(
                    tone = AppTone.ORANGE,
                    size = 24.dp,
                    corner = 8.dp,
                    iconRes = R.drawable.ic_play,
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    "解锁测试",
                    style = TextStyle(
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = semantic.ink2,
                    maxLines = 1,
                )
            }
            Icon(
                painterResource(R.drawable.ic_arrow_forward),
                contentDescription = null,
                tint = semantic.iconMuted,
                modifier = Modifier.size(15.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                if (hasResult) state.unlockedCount.toString() else "—",
                style = TextStyle(
                    fontSize = 30.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    fontFeatureSettings = "tnum",
                ),
                color = semantic.ink,
                maxLines = 1,
            )
            Text(
                if (state.running) " / 测试中…" else " / $total 项支持",
                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                style = TextStyle(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = semantic.muted,
                maxLines = 1,
            )
        }
        Column(
            modifier = Modifier.padding(top = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(2) { rowIndex ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(7) { columnIndex ->
                        val index = rowIndex * 7 + columnIndex
                        val spec = NetworkInsights.services.getOrNull(index)
                        val status = spec?.let { state.statusOf(it.key) }
                        val color = when {
                            spec == null -> Color.Transparent
                            status == UnlockStatus.UNLOCKED -> semantic.ok
                            status == UnlockStatus.LOCKED -> semantic.rose
                            else -> semantic.surface3
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(7.dp)
                                .clip(RoundedCornerShape(50))
                                .background(color),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KernelCard(
    snapshot: UiSnapshot,
    connectionStatus: VpnStatus,
    onRestart: () -> Unit,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(22.dp)
    val running = connectionStatus == VpnStatus.CONNECTED ||
        connectionStatus == VpnStatus.CONNECTING
    val background = if (dark) {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, semantic.surface2))
    } else {
        Brush.linearGradient(listOf(semantic.skySoft.copy(alpha = 0.62f), semantic.skySoft))
    }
    val tunLabel = when (snapshot.settings.tunImplementation) {
        TunImplementation.GVISOR -> "gVisor"
        TunImplementation.SYSTEM -> "System"
        TunImplementation.MIXED -> "Mixed"
    }
    val ruleCount = BuiltInRuleCount + snapshot.customRules.count { it.enabled }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.dp, semantic.cardBorderStrong, shape)
            .padding(start = 12.dp, end = 12.dp, top = 11.dp, bottom = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToneTile(
                tone = AppTone.ACCENT,
                size = 30.dp,
                corner = 10.dp,
                iconRes = R.drawable.ic_sync,
            )
            Text(
                "sing-box 内核",
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
                style = TextStyle(
                    fontSize = 13.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = semantic.ink,
                maxLines = 1,
            )
            Row(
                modifier = Modifier
                    .height(23.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (running) semantic.okSoft else MaterialTheme.colorScheme.surface)
                    .border(1.dp, if (running) Color.Transparent else semantic.cardBorder(LocalIsDarkTheme.current), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (running) semantic.ok else semantic.iconMuted),
                )
                Spacer(Modifier.size(5.dp))
                Text(
                    if (running) "运行中" else "未运行",
                    style = TextStyle(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (running) semantic.ok else semantic.muted,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.size(8.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, semantic.cardBorderStrong, CircleShape)
                    .clickable(enabled = running, onClick = onRestart)
                    .alpha(if (running) 1f else 0.5f),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_restart),
                    contentDescription = "重启内核",
                    tint = semantic.ink,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KernelSpec("内核版本", "v${coreVersion()}", Modifier.weight(1f))
                KernelSpec("混合代理端口", snapshot.settings.proxyPort.toString(), Modifier.weight(1f), mono = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KernelSpec("TUN 模式", tunLabel, Modifier.weight(1f))
                KernelSpec("规则数量", ruleCount.toString(), Modifier.weight(1f))
            }
        }
    }
}

private const val BuiltInRuleCount = 6

@Composable
private fun KernelSpec(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
) {
    val semantic = AppSemanticColors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (LocalIsDarkTheme.current) semantic.lineSoft else semantic.skyLine.copy(alpha = 0.55f),
                RoundedCornerShape(12.dp),
            )
            .padding(start = 9.dp, end = 9.dp, top = 5.dp, bottom = 6.dp),
    ) {
        Text(
            label,
            style = TextStyle(
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = semantic.muted,
            maxLines = 1,
        )
        Text(
            value,
            modifier = Modifier.padding(top = 2.dp),
            style = TextStyle(
                fontSize = if (mono) 12.sp else 14.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = semantic.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun CompactDivider() {
    val semantic = AppSemanticColors
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                if (LocalThemeStyle.current == ThemeStyle.SEA_GLASS) {
                    semantic.lineSoft
                } else {
                    semantic.line.copy(alpha = 0.55f)
                },
            ),
    )
}

@Composable
internal fun RegionBadge(
    name: String,
    size: Dp = 38.dp,
    corner: Dp = 13.dp,
    fontSize: TextUnit = 14.sp,
    code: String? = null,
) {
    val region = code?.let { RegionCatalog.resolve(it) } ?: RegionCatalog.resolve(name)
    val flagRes = regionFlagResource(region?.code)
    val flag = regionFlag(name)
    when {
        flagRes != null -> Image(
            painterResource(flagRes),
            contentDescription = null,
            modifier = Modifier.size(size),
            contentScale = ContentScale.Fit,
        )
        region != null -> Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(corner * 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            RegionFlag(
                code = region.code,
                modifier = Modifier.size(size),
            )
        }
        else -> Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(corner)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                flag ?: regionCode(name),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = if (flag != null) (size.value * 0.46f).sp else fontSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp,
                ),
                color = AppSemanticColors.muted,
            )
        }
    }
}

private fun regionCode(value: String): String {
    return recognizedRegionCode(value)
        ?: value.trim().take(2).uppercase().ifBlank { "—" }
}

private fun regionFlag(value: String): String? {
    val trimmed = value.trimStart()
    if (trimmed.isNotEmpty()) {
        val first = trimmed.codePointAt(0)
        val secondIndex = Character.charCount(first)
        if (first in 0x1F1E6..0x1F1FF && secondIndex < trimmed.length) {
            val second = trimmed.codePointAt(secondIndex)
            if (second in 0x1F1E6..0x1F1FF) {
                return String(Character.toChars(first)) + String(Character.toChars(second))
            }
        }
    }
    val code = recognizedRegionCode(value) ?: return null
    return flagOf(code[0], code[1])
}

private fun regionFlagResource(code: String?): Int? = when (code) {
    "HK" -> R.drawable.flag_hk
    "JP" -> R.drawable.flag_jp
    "SG" -> R.drawable.flag_sg
    "US" -> R.drawable.flag_us
    "KR" -> R.drawable.flag_kr
    "TW" -> R.drawable.flag_tw
    "GB" -> R.drawable.flag_gb
    "DE" -> R.drawable.flag_de
    "AU" -> R.drawable.flag_au
    "CA" -> R.drawable.flag_ca
    "FR" -> R.drawable.flag_fr
    "IN" -> R.drawable.flag_in
    "MY" -> R.drawable.flag_my
    "RU" -> R.drawable.flag_ru
    "TR" -> R.drawable.flag_tr
    "TH" -> R.drawable.flag_th
    else -> null
}

private fun recognizedRegionCode(value: String): String? =
    RegionCatalog.resolve(value)?.code

private fun flagOf(first: Char, second: Char): String {
    fun indicator(letter: Char): String =
        String(Character.toChars(0x1F1E6 + (letter.uppercaseChar() - 'A')))
    return indicator(first) + indicator(second)
}

private fun formatElapsed(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val remaining = seconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, remaining)
}
