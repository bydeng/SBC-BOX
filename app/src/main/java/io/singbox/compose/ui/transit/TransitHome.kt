package io.singbox.compose.ui.transit

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import io.singbox.compose.R
import io.singbox.compose.core.ConnectionStateBus
import io.singbox.compose.core.ConnectionsBus
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.IpLookupState
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RegionGroup
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.data.UnlockService
import io.singbox.compose.data.UnlockSessionState
import io.singbox.compose.data.UnlockState
import io.singbox.compose.ui.design.AppMotionTokens
import io.singbox.compose.ui.AppSemanticColors
import io.singbox.compose.ui.RegionBadge
import io.singbox.compose.ui.compactDisplayName
import io.singbox.compose.ui.currentLineSourceGroup
import io.singbox.compose.ui.formatRateParts
import io.singbox.compose.ui.unlockServiceIcon
import kotlinx.coroutines.delay

private const val TRANSIT_TRAFFIC_POINTS = 60
private const val DASH_ON_PX = 0.5f
private const val DASH_GAP_DP = 13f

/**
 * 「线路」风格的首页：上半区是状态与线路图（流量从手机经节点到出口），
 * 下半区是实时流量和解锁测试入口。
 */
@Composable
internal fun TransitHomeBody(
    snapshot: UiSnapshot,
    connection: VpnConnectionState,
    ipState: IpLookupState,
    unlockState: UnlockSessionState,
    onToggleConnection: () -> Unit,
    onOpenNodes: () -> Unit,
    onOpenUnlock: () -> Unit,
    onUpdateAllSubscriptions: () -> Unit,
    onRetryExitIp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val selected = snapshot.selectedProfile
    val selectedRegion = snapshot.selectedRegionGroup
    val sourceGroup = currentLineSourceGroup(snapshot, selected)
    val status = connection.status
    val homeState = transitHomeState(status, selected != null)
    val routing = snapshot.routing
    val spec = transitRouteSpec(homeState, routing)
    val connected = homeState == TransitHomeState.CONNECTED

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(status, connection.startedAt) {
        if (status != VpnStatus.CONNECTED) return@LaunchedEffect
        while (true) {
            val current = System.currentTimeMillis()
            now = current
            val elapsed = (current - connection.startedAt).coerceAtLeast(0)
            val toNextMinute = 60_000L - (elapsed % 60_000L)
            delay(toNextMinute.coerceAtLeast(1_000L))
        }
    }
    val elapsed = if (connection.startedAt > 0) {
        (now - connection.startedAt).coerceAtLeast(0)
    } else {
        0L
    }

    val title = when (homeState) {
        TransitHomeState.NO_NODES -> "还没有节点"
        TransitHomeState.DISCONNECTED -> "未连接"
        TransitHomeState.CONNECTING -> "正在连接"
        TransitHomeState.CONNECTED -> transitConnectedTitle(elapsed)
        TransitHomeState.FAILED -> "连接失败"
    }
    val routingLabel = when (routing.mode) {
        RoutingMode.RULES -> "规则分流"
        RoutingMode.GLOBAL -> "全局代理"
        RoutingMode.DIRECT -> "全部直连"
    }
    val subtitle = when (homeState) {
        TransitHomeState.NO_NODES -> "添加后就能连接"
        TransitHomeState.DISCONNECTED ->
            connection.message.ifBlank { "点下方按钮，按这条线路上网" }
        TransitHomeState.CONNECTING ->
            snapshot.selectedLineName.ifBlank { "正在建立连接" }
        TransitHomeState.CONNECTED ->
            if (routing.mode == RoutingMode.RULES && routing.blockAds) {
                "$routingLabel，广告已拦截"
            } else {
                routingLabel
            }
        TransitHomeState.FAILED ->
            connection.message.ifBlank { "请检查节点或网络后重试" }
    }
    val actionLabel = when (homeState) {
        TransitHomeState.NO_NODES -> "添加节点"
        TransitHomeState.DISCONNECTED -> "连接"
        TransitHomeState.CONNECTING -> "取消连接"
        TransitHomeState.CONNECTED -> "断开连接"
        TransitHomeState.FAILED -> "重新连接"
    }
    val actionIcon = when (homeState) {
        TransitHomeState.NO_NODES -> R.drawable.ic_add
        TransitHomeState.CONNECTING -> R.drawable.ic_power_connecting
        else -> R.drawable.ic_power
    }
    val primaryAction = homeState != TransitHomeState.CONNECTING &&
        homeState != TransitHomeState.CONNECTED
    val onAction = if (homeState == TransitHomeState.NO_NODES) onOpenNodes else onToggleConnection
    var hideIp by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(semantic.heroStart)
                .padding(bottom = 18.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SBC-BOX",
                        style = TransitType.Brand,
                        color = semantic.ink,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(10.dp))
                    val pillDotColor = when (homeState) {
                        TransitHomeState.CONNECTED -> semantic.ok
                        TransitHomeState.CONNECTING -> semantic.sky
                        TransitHomeState.FAILED -> semantic.rose
                        else -> semantic.iconMuted
                    }
                    val pillTextColor = when (homeState) {
                        TransitHomeState.CONNECTED -> semantic.ok
                        TransitHomeState.CONNECTING -> semantic.sky
                        TransitHomeState.FAILED -> semantic.rose
                        else -> semantic.ink2
                    }
                    val pillLabel = when (homeState) {
                        TransitHomeState.CONNECTED -> routingLabel
                        TransitHomeState.CONNECTING -> "连接中"
                        TransitHomeState.FAILED -> "异常"
                        else -> "待机"
                    }
                    val pillShape = RoundedCornerShape(999.dp)
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, semantic.line, pillShape)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(pillDotColor),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = pillLabel,
                            style = TransitType.Tab.copy(fontWeight = FontWeight.SemiBold),
                            color = pillTextColor,
                            maxLines = 1,
                        )
                    }
                }
                if (snapshot.subscriptions.isNotEmpty()) {
                    TransitHeaderIconButton(
                        iconRes = R.drawable.ic_sync,
                        contentDescription = "更新全部订阅",
                        onClick = onUpdateAllSubscriptions,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Text(
                    text = title,
                    style = TransitType.StatusTitle,
                    color = semantic.ink,
                )
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    style = TransitType.Body,
                    color = semantic.ink2,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            TransitRouteMap(
                homeState = homeState,
                spec = spec,
                connection = connection,
                snapshot = snapshot,
                selected = selected,
                selectedRegion = selectedRegion,
                sourceGroupName = sourceGroup,
                ipState = ipState,
                hideIp = hideIp,
                onToggleHideIp = { hideIp = !hideIp },
                onOpenNodes = onOpenNodes,
                onRetryExitIp = { if (connected) onRetryExitIp() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(14.dp))
            val btnShape = RoundedCornerShape(26.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(50.dp)
                    .clip(btnShape)
                    .background(if (primaryAction) semantic.sky else semantic.heroNodeBg)
                    .then(
                        if (primaryAction) {
                            Modifier
                        } else {
                            Modifier.border(1.dp, semantic.heroNodeBorder, btnShape)
                        },
                    )
                    .clickable(role = Role.Button, onClick = onAction),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(actionIcon),
                    contentDescription = null,
                    tint = when {
                        primaryAction -> semantic.onAccent
                        homeState == TransitHomeState.CONNECTED -> semantic.rose
                        else -> semantic.heroText
                    },
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = actionLabel,
                    style = TransitType.Button,
                    color = if (primaryAction) semantic.onAccent else semantic.heroText,
                    maxLines = 1,
                )
            }
        }
        HorizontalDivider(color = semantic.heroBorder, thickness = 1.dp)
        Spacer(Modifier.height(14.dp))
        TransitTraffic(
            status = status,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(12.dp))
        TransitUnlockEntry(
            state = unlockState,
            connected = connected,
            onClick = onOpenUnlock,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** 把整行的垂直中心记到地图坐标系里，供线路在站点处对准。 */
private fun Modifier.stationCenter(
    key: String,
    stationY: MutableMap<String, Float>,
): Modifier = onPlaced { coordinates ->
    val center = coordinates.positionInParent().y + coordinates.size.height / 2f
    if (stationY[key] != center) stationY[key] = center
}

@Composable
private fun rememberAnimatorsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) != 0f
        }.getOrDefault(true)
    }
}

@Composable
private fun TransitRouteMap(
    homeState: TransitHomeState,
    spec: TransitRouteSpec,
    connection: VpnConnectionState,
    snapshot: UiSnapshot,
    selected: ProxyProfile?,
    selectedRegion: RegionGroup?,
    sourceGroupName: String,
    ipState: IpLookupState,
    hideIp: Boolean,
    onToggleHideIp: () -> Unit,
    onOpenNodes: () -> Unit,
    onRetryExitIp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val stationY = remember { mutableStateMapOf<String, Float>() }
    val animatorsEnabled = rememberAnimatorsEnabled()
    val status = connection.status
    val connected = homeState == TransitHomeState.CONNECTED

    // 状态变为已连接时，彩色主线路从手机一次性画到出口。
    val reveal = remember { Animatable(1f) }
    var previousStatus by remember { mutableStateOf(status) }
    LaunchedEffect(status) {
        val previous = previousStatus
        previousStatus = status
        if (status == VpnStatus.CONNECTED && previous != VpnStatus.CONNECTED && animatorsEnabled) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(AppMotionTokens.StandardMs))
        } else {
            reveal.snapTo(1f)
        }
    }

    // 连接中只允许这一处循环动画：虚线朝出口方向流动；系统关闭动画时保持静止。
    // 只有在连接中才创建这个无限动画，其余状态不占用帧回调。
    val dotPeriodPx = with(LocalDensity.current) { DASH_ON_PX + DASH_GAP_DP.dp.toPx() }
    val flowPhase: () -> Float = if (status == VpnStatus.CONNECTING && animatorsEnabled) {
        val flow = rememberInfiniteTransition(label = "transit-route-flow")
        val progress = flow.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
            label = "transit-route-flow-progress",
        )
        val phase: () -> Float = { -progress.value * dotPeriodPx }
        phase
    } else {
        { 0f }
    }

    val exitCountry = if (connected && ipState is IpLookupState.Ready) {
        ipState.info.countryName.takeIf { it != "未知地区" }.orEmpty()
    } else {
        ""
    }
    val summary = transitRouteSummary(homeState, spec, snapshot.selectedLineName, exitCountry)

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .clearAndSetSemantics { contentDescription = summary },
        ) {
            val phoneY = stationY["phone"] ?: return@Canvas
            val exitY = stationY["exit"] ?: return@Canvas
            val nodeY = stationY["node"]
            val branchY = stationY["branch"]

            val x = 15.dp.toPx()
            val branchX = 64.dp.toPx()
            val lineWidth = 4.5.dp.toPx()
            val ringStroke = 3.dp.toPx()
            val background = semantic.heroStart
            val solidStroke = Stroke(
                width = lineWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val dotGap = DASH_GAP_DP.dp.toPx()
            val dashedStroke = Stroke(
                width = lineWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(DASH_ON_PX, dotGap),
                    flowPhase(),
                ),
            )
            val mainColor = when (spec.mainTone) {
                TransitLineTone.PROXY -> semantic.sky
                TransitLineTone.DIRECT -> semantic.ok
                TransitLineTone.IDLE -> semantic.iconMuted
            }

            fun drawPartial(path: Path, color: Color, fraction: Float) {
                if (fraction <= 0f) return
                if (fraction >= 1f) {
                    drawPath(path, color = color, style = solidStroke)
                    return
                }
                val measure = PathMeasure()
                measure.setPath(path, false)
                val part = Path()
                measure.getSegment(0f, measure.length * fraction, part, true)
                drawPath(part, color = color, style = solidStroke)
            }

            fun ring(centerX: Float, centerY: Float, outerRadius: Float, innerDot: Float, color: Color) {
                val center = Offset(centerX, centerY)
                drawCircle(color = background, radius = outerRadius, center = center)
                drawCircle(
                    color = color,
                    radius = outerRadius - ringStroke / 2f,
                    center = center,
                    style = Stroke(width = ringStroke),
                )
                drawCircle(color = color, radius = innerDot, center = center)
            }

            // 主线：手机 → 出口。
            val mainPath = Path().apply {
                moveTo(x, phoneY)
                lineTo(x, exitY)
            }
            if (connected) {
                drawPartial(mainPath, mainColor, reveal.value)
            } else {
                drawPath(mainPath, color = mainColor, style = dashedStroke)
            }

            // 直连支线：从主线圆角弧线拐出，接到直连站点。
            if (spec.hasBranch && branchY != null) {
                val cornerRadius = minOf(14.dp.toPx(), (branchY - phoneY).coerceAtLeast(0f), (branchX - x).coerceAtLeast(0f))
                val branchPath = Path().apply {
                    moveTo(x, phoneY)
                    lineTo(x, branchY - cornerRadius)
                    quadraticTo(x, branchY, x + cornerRadius, branchY)
                    lineTo(branchX, branchY)
                }
                if (connected) {
                    val fraction = ((reveal.value - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    drawPartial(branchPath, semantic.ok, fraction)
                } else {
                    drawPath(branchPath, color = semantic.iconMuted, style = dashedStroke)
                }
            }

            // 双层精密站点圆环盖在线上面。
            ring(x, phoneY, 7.5.dp.toPx(), 2.2.dp.toPx(), semantic.heroText)
            if (spec.hasBranch && branchY != null) {
                ring(branchX, branchY, 7.dp.toPx(), 2.dp.toPx(), if (connected) semantic.ok else semantic.iconMuted)
            }
            if (spec.viaNode && nodeY != null) {
                val nodeColor = when {
                    homeState == TransitHomeState.FAILED -> semantic.rose
                    connected -> semantic.sky
                    else -> semantic.iconMuted
                }
                ring(x, nodeY, 9.dp.toPx(), 3.dp.toPx(), nodeColor)
            }
            val exitColor = when {
                !connected -> semantic.iconMuted
                spec.mainTone == TransitLineTone.DIRECT -> semantic.ok
                else -> semantic.sky
            }
            ring(x, exitY, 7.5.dp.toPx(), 2.2.dp.toPx(), exitColor)
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .stationCenter("phone", stationY)
                    .clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(52.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("这台手机", style = TransitType.ItemTitle, color = semantic.ink)
                    Text(
                        transitDeviceSummary(snapshot.settings),
                        style = TransitType.Body,
                        color = semantic.ink2,
                    )
                }
            }
            if (spec.hasBranch) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .stationCenter("branch", stationY)
                        .clearAndSetSemantics {},
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.width(88.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(spec.branchLabel, style = TransitType.ItemTitle, color = semantic.ink)
                        TransitBranchSubtitle(connected = connected)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            TransitNodeCard(
                profile = selected,
                region = selectedRegion,
                sourceGroupName = sourceGroupName,
                routingMode = snapshot.routing.mode,
                onClick = onOpenNodes,
                modifier = Modifier
                    .fillMaxWidth()
                    .stationCenter("node", stationY),
            )
            Spacer(Modifier.height(20.dp))
            TransitExitStation(
                connected = connected,
                directMode = snapshot.routing.mode == RoutingMode.DIRECT,
                ipState = ipState,
                hideIp = hideIp,
                onToggleHideIp = onToggleHideIp,
                onRetry = onRetryExitIp,
                modifier = Modifier
                    .fillMaxWidth()
                    .stationCenter("exit", stationY),
            )
        }
    }
}

@Composable
private fun TransitBranchSubtitle(connected: Boolean) {
    val semantic = AppSemanticColors
    if (!connected) {
        Text("不经过节点", style = TransitType.Body, color = semantic.ink2)
        return
    }
    val snapshot by ConnectionsBus.state.collectAsStateWithLifecycle()
    val count by remember {
        derivedStateOf { snapshot.activeConnections.count { it.direct } }
    }
    Text("$count 个连接", style = TransitType.Body, color = semantic.ink2)
}

@Composable
private fun TransitNodeCard(
    profile: ProxyProfile?,
    region: RegionGroup?,
    sourceGroupName: String,
    routingMode: RoutingMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val shape = RoundedCornerShape(16.dp)
    val hasNode = region != null || profile != null
    val badgeName = region?.displayName ?: profile?.name.orEmpty()
    val badgeCode = region?.code
    val name: String
    val subtitle: String
    val latency: Int?
    if (region != null) {
        name = "${region.displayName}，自动选择"
        subtitle = "${region.profiles.size} 个节点"
        latency = region.profiles.mapNotNull { it.latencyMs }.minOrNull()
    } else if (profile != null) {
        name = profile.compactDisplayName()
        subtitle = buildList {
            if (sourceGroupName.isNotBlank()) add(sourceGroupName)
            add(profile.type.label)
        }.joinToString("，")
        latency = profile.latencyMs
    } else {
        name = ""
        subtitle = ""
        latency = null
    }
    val subtitleText = if (routingMode == RoutingMode.DIRECT) "当前模式不经过节点" else subtitle

    Row(
        modifier = modifier
            .padding(start = 40.dp)
            .heightIn(min = 66.dp)
            .clip(shape)
            .background(semantic.heroNodeBg)
            .border(1.dp, semantic.heroNodeBorder, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!hasNode) {
            Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    tint = semantic.sky,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "选择节点",
                    style = TransitType.NodeName,
                    color = semantic.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "支持分享链接和订阅地址",
                    style = TransitType.Body,
                    color = semantic.ink2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            RegionBadge(
                name = badgeName,
                code = badgeCode,
                size = 34.dp,
                fontSize = 11.sp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    name,
                    style = TransitType.NodeName,
                    color = semantic.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitleText,
                    style = TransitType.Body,
                    color = semantic.ink2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            latency?.let { value ->
                Spacer(Modifier.width(8.dp))
                val latencyBg = if (value >= 260) semantic.sandSoft else semantic.okSoft
                val latencyFg = if (value >= 260) semantic.sand else semantic.ok
                Text(
                    text = "$value ms",
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(latencyBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    style = TransitType.Latency,
                    color = latencyFg,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            painterResource(R.drawable.ic_arrow_forward),
            contentDescription = null,
            tint = semantic.iconMuted,
            modifier = Modifier
                .padding(end = 2.dp)
                .size(20.dp),
        )
    }
}

@Composable
private fun TransitExitStation(
    connected: Boolean,
    directMode: Boolean,
    ipState: IpLookupState,
    hideIp: Boolean,
    onToggleHideIp: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val retryable = connected && ipState is IpLookupState.Failed
    val title: String
    var subtitle: String = if (connected) "等待查询" else "连接后显示出口地区和 IP"
    if (connected) {
        title = when (ipState) {
            is IpLookupState.Ready -> {
                val info = ipState.info
                val known = info.countryName.isNotBlank() && info.countryName != "未知地区"
                val shownIp = if (hideIp) info.maskedIp else info.ip
                val isp = listOf(info.asn, info.isp)
                    .filter(String::isNotBlank)
                    .joinToString(" ")
                subtitle = if (isp.isBlank()) shownIp else "$shownIp，$isp"
                when {
                    directMode -> "直接访问网络"
                    known -> "从${info.countryName}访问外网"
                    else -> "出口"
                }
            }
            is IpLookupState.Loading -> {
                subtitle = "正在查询出口信息…"
                if (directMode) "直接访问网络" else "出口"
            }
            is IpLookupState.Failed -> {
                subtitle = "出口查询失败，点击重试"
                if (directMode) "直接访问网络" else "出口"
            }
            IpLookupState.Idle -> if (directMode) "直接访问网络" else "出口"
        }
    } else {
        title = "出口"
    }

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .padding(start = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (retryable) {
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button, onClick = onRetry)
                    } else {
                        Modifier.clearAndSetSemantics {}
                    },
                ),
        ) {
            Text(
                title,
                style = TransitType.ItemTitle,
                color = semantic.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                modifier = Modifier.padding(top = 2.dp),
                style = TransitType.Body,
                color = semantic.ink2,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (connected) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onToggleHideIp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(if (hideIp) R.drawable.ic_eye else R.drawable.ic_eye_off),
                    contentDescription = if (hideIp) "显示出口 IP" else "隐藏出口 IP",
                    tint = semantic.ink2,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun TransitTraffic(
    status: VpnStatus,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val traffic by ConnectionStateBus.traffic.collectAsStateWithLifecycle()
    val downHistory = remember { mutableStateListOf<Long>() }
    val upHistory = remember { mutableStateListOf<Long>() }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val active = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    LaunchedEffect(status, active) {
        if (status != VpnStatus.CONNECTED) {
            downHistory.clear()
            upHistory.clear()
            return@LaunchedEffect
        }
        if (!active) return@LaunchedEffect
        while (true) {
            val snapshot = ConnectionStateBus.traffic.value
            downHistory.add(snapshot.downlink)
            upHistory.add(snapshot.uplink)
            while (downHistory.size > TRANSIT_TRAFFIC_POINTS) downHistory.removeAt(0)
            while (upHistory.size > TRANSIT_TRAFFIC_POINTS) upHistory.removeAt(0)
            delay(1_000L)
        }
    }
    // 失败或断开时内核状态通道可能保留最后一次读数，未连接一律显示 0。
    val live = status == VpnStatus.CONNECTED
    val down = formatRateParts(if (live) traffic.downlink else 0L)
    val up = formatRateParts(if (live) traffic.uplink else 0L)

    TransitCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 12.dp, height = 3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(semantic.sky),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("下载", style = TransitType.Body, color = semantic.ink2, maxLines = 1)
                }
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(down.first, style = TransitType.Rate, color = semantic.ink, maxLines = 1)
                    Text(
                        down.second,
                        modifier = Modifier.padding(start = 3.dp, bottom = 2.dp),
                        style = TransitType.RateUnit,
                        color = semantic.ink2,
                        maxLines = 1,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 12.dp, height = 3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(semantic.iconMuted),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("上传", style = TransitType.Body, color = semantic.ink2, maxLines = 1)
                }
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(up.first, style = TransitType.Rate, color = semantic.ink, maxLines = 1)
                    Text(
                        up.second,
                        modifier = Modifier.padding(start = 3.dp, bottom = 2.dp),
                        style = TransitType.RateUnit,
                        color = semantic.ink2,
                        maxLines = 1,
                    )
                }
            }
        }
        TransitTrafficChart(
            down = downHistory,
            up = upHistory,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 14.dp)
                .height(60.dp),
        )
    }
}

@Composable
private fun TransitTrafficChart(
    down: List<Long>,
    up: List<Long>,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val bottom = height - 1.5.dp.toPx()
        val guideEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
        listOf(height * 0.25f, height * 0.62f).forEach { y ->
            drawLine(
                color = semantic.lineSoft,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = guideEffect,
            )
        }
        if (down.size < 2) {
            drawLine(
                color = semantic.trackOff,
                start = Offset(0f, bottom),
                end = Offset(width, bottom),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            return@Canvas
        }
        val max = maxOf(down.maxOrNull() ?: 0L, up.maxOrNull() ?: 0L, 1L).toFloat()
        val step = width / (down.size - 1).toFloat()
        val topPadding = 4.dp.toPx()
        fun linePath(values: List<Long>): Pair<Path, Path> {
            val line = Path()
            values.forEachIndexed { index, value ->
                val x = index * step
                val ratio = (value / max).coerceIn(0f, 1f)
                val y = bottom - ratio * (height - topPadding - 1.5.dp.toPx())
                if (index == 0) line.moveTo(x, y) else line.lineTo(x, y)
            }
            val fill = Path().apply {
                addPath(line)
                lineTo(width, height)
                lineTo(0f, height)
                close()
            }
            return line to fill
        }
        val (downLine, downFill) = linePath(down)
        drawPath(downFill, color = semantic.sky.copy(alpha = 0.12f))
        drawPath(
            downLine,
            color = semantic.sky,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        if (up.size >= 2) {
            val (upLine, _) = linePath(up)
            drawPath(
                upLine,
                color = semantic.muted,
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
private fun TransitUnlockEntry(
    state: UnlockSessionState,
    connected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val total = UnlockService.entries.size
    val resultsReady = state.results.isNotEmpty()
    val supported = state.supportedCount
    val supportedServices = remember(state.results) {
        UnlockService.entries
            .filter { state.results[it]?.state == UnlockState.YES }
            .take(4)
    }
    val subtitle = when {
        resultsReady -> "$total 项中 $supported 项可用"
        connected -> "可以测试 $total 项服务"
        else -> "连接后可测试 $total 项服务"
    }
    TransitCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("解锁测试", style = TransitType.ItemTitle, color = semantic.ink)
                Text(
                    subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    style = TransitType.Body,
                    color = semantic.ink2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            supportedServices.forEach { service ->
                Image(
                    painterResource(unlockServiceIcon(service)),
                    contentDescription = null,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(24.dp),
                )
            }
            Icon(
                painterResource(R.drawable.ic_arrow_forward),
                contentDescription = null,
                tint = semantic.iconMuted,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(20.dp),
            )
        }
    }
}
