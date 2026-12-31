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
import androidx.compose.foundation.layout.widthIn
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
import io.singbox.compose.data.OTHER_REGION_CODE
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RegionCatalog
import io.singbox.compose.data.RegionGroup
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.ThemeStyle
import io.singbox.compose.data.TunImplementation
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.data.UnlockService
import io.singbox.compose.data.UnlockSessionState
import io.singbox.compose.data.UnlockState
import io.singbox.compose.data.UnlockTestService
import io.singbox.compose.ui.transit.TransitHomeBody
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
    val selectedRegion = snapshot.selectedRegionGroup
    val selectedSourceGroup = currentLineSourceGroup(snapshot, selected)
    val connected = connection.status == VpnStatus.CONNECTED
    val routeKey = connectionRouteKey(snapshot.selectedLineId, connection)

    val rawIpState by NetworkInsights.ipState.collectAsStateWithLifecycle()
    val ipState = rawIpState.forRoute(routeKey)
    val rawUnlockState by UnlockTestService.state.collectAsStateWithLifecycle()
    val unlockState = if (rawUnlockState.routeKey == routeKey) {
        rawUnlockState
    } else {
        UnlockSessionState(routeKey = routeKey)
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    LaunchedEffect(connected, routeKey) {
        if (connected) {
            NetworkInsights.refreshExitIp(routeKey)
        }
    }

    if (LocalThemeStyle.current == ThemeStyle.TRANSIT) {
        TransitHomeBody(
            snapshot = snapshot,
            connection = connection,
            ipState = ipState,
            unlockState = unlockState,
            onToggleConnection = onToggleConnection,
            onOpenNodes = onOpenNodes,
            onOpenUnlock = onOpenUnlock,
            onUpdateAllSubscriptions = onUpdateAllSubscriptions,
            onRetryExitIp = {
                scope.launch { NetworkInsights.refreshExitIp(routeKey, force = true) }
            },
            modifier = Modifier.fillMaxSize(),
        )
        return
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
        if (LocalThemeStyle.current == ThemeStyle.HANDMADE) {
            HandmadeConnectionHero(
                connection = connection,
                selected = selected,
                selectedRegion = selectedRegion,
                onToggle = onToggleConnection,
                onOpenNodes = onOpenNodes,
            )
        } else {
            ConnectionHero(
                connection = connection,
                selected = selected,
                selectedRegion = selectedRegion,
                tunMode = snapshot.settings.tunImplementation,
                onToggle = onToggleConnection,
                onOpenNodes = onOpenNodes,
            )
        }
        Spacer(Modifier.height(9.dp))
        TrafficRow(connectionStatus = connection.status)
        Spacer(Modifier.height(9.dp))
        CurrentLineCard(
            profile = selected,
            selectedRegion = selectedRegion,
            sourceGroupName = selectedSourceGroup,
            routingMode = snapshot.routing.mode,
            onOpenNodes = onOpenNodes,
        )
        Spacer(Modifier.height(9.dp))
        if (LocalThemeStyle.current == ThemeStyle.HANDMADE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 3.dp, bottom = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "快捷入口",
                    style = handmadeTitle(
                        TextStyle(
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    ),
                    color = AppSemanticColors.ink,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenUnlock)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "全部",
                        style = TextStyle(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = AppSemanticColors.link,
                    )
                    Icon(
                        painterResource(R.drawable.ic_arrow_right),
                        contentDescription = null,
                        tint = AppSemanticColors.link,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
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
                state = unlockState,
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
    selectedRegion: RegionGroup?,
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
    val shape = RoundedCornerShape(
        if (LocalThemeStyle.current == ThemeStyle.HANDMADE) 20.dp else 28.dp,
    )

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
                    style = handmadeTitle(
                        TextStyle(
                            fontSize = 44.sp,
                            lineHeight = 48.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1).sp,
                            fontFeatureSettings = "tnum",
                        ),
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
                    if (selectedRegion != null || selected != null) {
                        val badgeName = selectedRegion?.displayName ?: selected?.name.orEmpty()
                        val badgeCode = selectedRegion?.code
                        val lineLabel = selectedRegion?.let { "自动测速 · ${it.displayName}" }
                            ?: selected?.compactDisplayName().orEmpty()
                        val latency = if (selectedRegion != null) {
                            selectedRegion.profiles
                                .mapNotNull { it.latencyMs }
                                .minOrNull()
                        } else {
                            selected?.latencyMs
                        }
                        RegionBadge(
                            name = badgeName,
                            code = badgeCode,
                            size = 24.dp,
                            fontSize = 10.sp,
                        )
                        Text(
                            lineLabel,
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
                        latency?.let { value ->
                            Spacer(Modifier.width(7.dp))
                            Text(
                                "$value ms",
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

/** 手作主题首页主卡：与视觉提案一致——计时左对齐、右上纸鸢/月亮插画、协议码、底部断开主键。 */
@Composable
private fun HandmadeConnectionHero(
    connection: VpnConnectionState,
    selected: ProxyProfile?,
    selectedRegion: RegionGroup?,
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
        VpnStatus.CONNECTED -> "本次连接时长"
        VpnStatus.CONNECTING -> "正在建立连接"
        VpnStatus.ERROR -> "连接失败"
        VpnStatus.DISCONNECTED -> "本次连接时长"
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
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd)))
            .border(1.dp, semantic.heroBorder, shape),
    ) {
        HandmadeHeroArt(
            dark = dark,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 48.dp, end = 4.dp)
                .size(width = 124.dp, height = 118.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 13.dp, bottom = 14.dp),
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
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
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
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        protocolChipLabel(selected ?: selectedRegion?.profiles?.firstOrNull()),
                        style = TextStyle(
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.3.sp,
                        ),
                        color = semantic.heroMuted,
                        maxLines = 1,
                    )
                }
            }
            Text(
                label,
                modifier = Modifier.padding(top = 12.dp),
                style = TextStyle(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = semantic.heroMuted,
            )
            Text(
                timeText,
                modifier = Modifier.padding(top = 2.dp),
                style = handmadeTitle(
                    TextStyle(
                        fontSize = 42.sp,
                        lineHeight = 46.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        fontFeatureSettings = "tnum",
                    ),
                ),
                color = semantic.heroText,
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenNodes),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedRegion != null || selected != null) {
                    val badgeName = selectedRegion?.displayName ?: selected?.name.orEmpty()
                    val badgeCode = selectedRegion?.code
                    val lineLabel = selectedRegion?.let { "自动测速 · ${it.displayName}" }
                        ?: selected?.compactDisplayName().orEmpty()
                    val latency = if (selectedRegion != null) {
                        selectedRegion.profiles.mapNotNull { it.latencyMs }.minOrNull()
                    } else {
                        selected?.latencyMs
                    }
                    RegionBadge(
                        name = badgeName,
                        code = badgeCode,
                        size = 22.dp,
                        fontSize = 9.sp,
                    )
                    Text(
                        lineLabel,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .widthIn(max = 150.dp),
                        style = TextStyle(
                            fontSize = 13.5.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = semantic.heroText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    latency?.let { value ->
                        Text(
                            "$value ms",
                            modifier = Modifier.padding(start = 8.dp),
                            style = TextStyle(
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = semantic.heroPrimaryInk,
                            maxLines = 1,
                        )
                    }
                } else {
                    Text(
                        "尚未选择节点 · 点击选择",
                        style = TextStyle(
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = semantic.heroText,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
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
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp,
                    ),
                    color = semantic.heroActionInk,
                )
            }
        }
    }
}

private fun protocolChipLabel(profile: ProxyProfile?): String {
    if (profile == null) return "未选择节点"
    val uri = profile.sourceUri.orEmpty().lowercase()
    val tls = uri.contains("security=tls") || uri.contains("security=reality") ||
        uri.contains("tls=true") || uri.contains("\"tls\":true")
    return if (tls) "${profile.type.label} · TLS" else profile.type.label
}

/** 手作主题首页插画：浅色纸鸢山形，深色弯月星座；只用当前主题语义色。 */
@Composable
private fun HandmadeHeroArt(dark: Boolean, modifier: Modifier = Modifier) {
    val semantic = AppSemanticColors
    val accent = semantic.accentStart
    val soft = semantic.okSoft
    val sky = semantic.sky
    val line = semantic.heroMuted
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (!dark) {
            // 山形：填浅绿 + 细描边
            val hill = Path().apply {
                moveTo(0f, h * 0.88f)
                quadraticBezierTo(w * 0.30f, h * 0.50f, w * 0.56f, h * 0.84f)
                quadraticBezierTo(w * 0.78f, h * 0.66f, w, h * 0.86f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(hill, color = soft)
            drawPath(hill, color = semantic.ok.copy(alpha = 0.55f), style = Stroke(width = 1.4f))
            // 纸鸢
            val cx = w * 0.60f
            val cy = h * 0.22f
            val kite = Path().apply {
                moveTo(cx, cy - h * 0.19f)
                lineTo(cx + w * 0.16f, cy)
                lineTo(cx, cy + h * 0.22f)
                lineTo(cx - w * 0.14f, cy)
                close()
            }
            drawPath(kite, color = accent)
            val cross = semantic.heroActionInk.copy(alpha = 0.55f)
            drawLine(cross, Offset(cx, cy - h * 0.19f), Offset(cx, cy + h * 0.22f), 1.2f)
            drawLine(cross, Offset(cx - w * 0.14f, cy), Offset(cx + w * 0.16f, cy), 1.2f)
            // 鸢尾与小星
            val tail = Path().apply {
                moveTo(cx, cy + h * 0.22f)
                quadraticBezierTo(w * 0.46f, h * 0.62f, w * 0.54f, h * 0.74f)
            }
            drawPath(tail, color = accent.copy(alpha = 0.7f), style = Stroke(width = 1.4f))
            drawCircle(accent.copy(alpha = 0.75f), radius = 2.2f, center = Offset(w * 0.50f, h * 0.62f))
            drawCircle(accent.copy(alpha = 0.75f), radius = 2.0f, center = Offset(w * 0.52f, h * 0.70f))
            val sx = w * 0.93f
            val sy = h * 0.60f
            drawLine(accent, Offset(sx - 4.5f, sy), Offset(sx + 4.5f, sy), 1.4f)
            drawLine(accent, Offset(sx, sy - 4.5f), Offset(sx, sy + 4.5f), 1.4f)
        } else {
            // 虚线轨道
            val cx = w * 0.60f
            val cy = h * 0.28f
            val orbit = w * 0.27f
            for (i in 0 until 14) {
                val angle = Math.toRadians((i * 26 - 30).toDouble())
                if (i == 5 || i == 6) continue
                drawCircle(
                    sky.copy(alpha = 0.45f),
                    radius = 1.4f,
                    center = Offset(cx + orbit * kotlin.math.cos(angle).toFloat(), cy + orbit * kotlin.math.sin(angle).toFloat()),
                )
            }
            // 弯月：亮圆减去偏移的底色圆
            drawCircle(accent, radius = w * 0.155f, center = Offset(cx, cy))
            drawCircle(semantic.heroStart, radius = w * 0.135f, center = Offset(cx + w * 0.075f, cy - h * 0.035f))
            // 山脊
            val ridge = Path().apply {
                moveTo(0f, h)
                lineTo(w * 0.18f, h * 0.68f)
                lineTo(w * 0.36f, h * 0.90f)
                lineTo(w * 0.56f, h * 0.72f)
                lineTo(w * 0.78f, h * 0.92f)
                lineTo(w, h * 0.76f)
                lineTo(w, h)
                close()
            }
            drawPath(ridge, color = sky.copy(alpha = 0.14f))
            drawPath(ridge, color = sky.copy(alpha = 0.45f), style = Stroke(width = 1.4f))
            // 星点
            drawCircle(sky.copy(alpha = 0.85f), radius = 2.2f, center = Offset(w * 0.22f, h * 0.16f))
            drawCircle(sky.copy(alpha = 0.55f), radius = 1.5f, center = Offset(w * 0.34f, h * 0.32f))
            drawCircle(accent.copy(alpha = 0.8f), radius = 1.6f, center = Offset(w * 0.88f, h * 0.56f))
            drawCircle(sky.copy(alpha = 0.65f), radius = 1.4f, center = Offset(w * 0.10f, h * 0.50f))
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

internal fun currentLineSourceGroup(snapshot: UiSnapshot, profile: ProxyProfile?): String {
    if (profile == null) return ""
    val subscriptionId = profile.subscriptionId ?: return "本地节点"
    return snapshot.subscriptions
        .firstOrNull { it.id == subscriptionId }
        ?.name
        ?.takeIf(String::isNotBlank)
        ?: "本地节点"
}

@Composable
private fun CurrentLineCard(
    profile: ProxyProfile?,
    selectedRegion: RegionGroup?,
    sourceGroupName: String,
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
            name = selectedRegion?.displayName ?: profile?.name.orEmpty(),
            code = selectedRegion?.code,
            size = 34.dp,
            fontSize = 11.sp,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
        ) {
            Text(
                when {
                    selectedRegion != null ->
                        "当前线路 · 自动测速 · ${selectedRegion.displayName}"
                    profile != null ->
                        "当前线路 · $sourceGroupName · ${profile.compactDisplayName()}"
                    else -> "尚未选择线路"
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
                    if (selectedRegion != null) {
                        append("${selectedRegion.profiles.size} 个节点")
                        selectedRegion.profiles
                            .mapNotNull { it.latencyMs }
                            .minOrNull()
                            ?.let { append(" · $it ms") }
                        append(" · ")
                    } else if (profile != null) {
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
                    style = handmadeTitle(
                        TextStyle(
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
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
    state: UnlockSessionState,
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
    val services = UnlockService.entries
    val total = services.size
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
                if (hasResult) state.supportedCount.toString() else "—",
                style = handmadeTitle(
                    TextStyle(
                        fontSize = 30.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        fontFeatureSettings = "tnum",
                    ),
                ),
                color = semantic.ink,
                maxLines = 1,
            )
            Text(
                if (state.isBusy) " / 测试中…" else " / $total 项支持",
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
                        val service = services.getOrNull(index)
                        val status = service?.let { state.results[it]?.state }
                        val color = when {
                            service == null -> Color.Transparent
                            status == UnlockState.YES -> semantic.ok
                            status == UnlockState.NO || status == UnlockState.FAILED -> semantic.rose
                            status == UnlockState.RISKY || status == UnlockState.SOON -> semantic.sand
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
    val isOtherRegion = RegionCatalog.normalizeCode(code) == OTHER_REGION_CODE
    val flagRes = regionFlagResource(region?.code)
    val flag = regionFlag(name)
    when {
        isOtherRegion -> Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(corner * 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_globe),
                contentDescription = null,
                tint = AppSemanticColors.muted,
                modifier = Modifier.size(size * 0.58f),
            )
        }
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

internal fun regionFlagResource(code: String?): Int? = when (code) {
    "HK" -> R.drawable.flag_hk
    "MO" -> R.drawable.flag_mo
    "TW" -> R.drawable.flag_tw
    "CN" -> R.drawable.flag_cn
    "JP" -> R.drawable.flag_jp
    "SG" -> R.drawable.flag_sg
    "KR" -> R.drawable.flag_kr
    "US" -> R.drawable.flag_us
    "CA" -> R.drawable.flag_ca
    "GB" -> R.drawable.flag_gb
    "DE" -> R.drawable.flag_de
    "FR" -> R.drawable.flag_fr
    "NL" -> R.drawable.flag_nl
    "AU" -> R.drawable.flag_au
    "NZ" -> R.drawable.flag_nz
    "IN" -> R.drawable.flag_in
    "MY" -> R.drawable.flag_my
    "TH" -> R.drawable.flag_th
    "VN" -> R.drawable.flag_vn
    "PH" -> R.drawable.flag_ph
    "ID" -> R.drawable.flag_id
    "ES" -> R.drawable.flag_es
    "PL" -> R.drawable.flag_pl
    "RU" -> R.drawable.flag_ru
    "TR" -> R.drawable.flag_tr
    "BR" -> R.drawable.flag_br
    "AR" -> R.drawable.flag_ar
    "CL" -> R.drawable.flag_cl
    "CO" -> R.drawable.flag_co
    "PE" -> R.drawable.flag_pe
    "UY" -> R.drawable.flag_uy
    "MX" -> R.drawable.flag_mx
    "IT" -> R.drawable.flag_it
    "CH" -> R.drawable.flag_ch
    "SE" -> R.drawable.flag_se
    "FI" -> R.drawable.flag_fi
    "NO" -> R.drawable.flag_no
    "DK" -> R.drawable.flag_dk
    "IE" -> R.drawable.flag_ie
    "IS" -> R.drawable.flag_is
    "AT" -> R.drawable.flag_at
    "BE" -> R.drawable.flag_be
    "PT" -> R.drawable.flag_pt
    "GR" -> R.drawable.flag_gr
    "CZ" -> R.drawable.flag_cz
    "HU" -> R.drawable.flag_hu
    "RO" -> R.drawable.flag_ro
    "BG" -> R.drawable.flag_bg
    "RS" -> R.drawable.flag_rs
    "HR" -> R.drawable.flag_hr
    "LU" -> R.drawable.flag_lu
    "CY" -> R.drawable.flag_cy
    "UA" -> R.drawable.flag_ua
    "KZ" -> R.drawable.flag_kz
    "PK" -> R.drawable.flag_pk
    "BD" -> R.drawable.flag_bd
    "LK" -> R.drawable.flag_lk
    "NP" -> R.drawable.flag_np
    "KH" -> R.drawable.flag_kh
    "LA" -> R.drawable.flag_la
    "MM" -> R.drawable.flag_mm
    "MN" -> R.drawable.flag_mn
    "AE" -> R.drawable.flag_ae
    "SA" -> R.drawable.flag_sa
    "IL" -> R.drawable.flag_il
    "EG" -> R.drawable.flag_eg
    "ZA" -> R.drawable.flag_za
    "MA" -> R.drawable.flag_ma
    "KE" -> R.drawable.flag_ke
    "NG" -> R.drawable.flag_ng
    "QA" -> R.drawable.flag_qa
    "KW" -> R.drawable.flag_kw
    "JO" -> R.drawable.flag_jo
    "LB" -> R.drawable.flag_lb
    "IR" -> R.drawable.flag_ir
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
