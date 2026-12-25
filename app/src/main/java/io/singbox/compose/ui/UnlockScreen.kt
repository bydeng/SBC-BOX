package io.singbox.compose.ui

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.R
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.core.connectionRouteKey
import io.singbox.compose.data.NetworkInsights
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.data.UnlockStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas

private data class ServiceUi(
    val key: String,
    val name: String,
    val meta: String,
    @DrawableRes val iconRes: Int,
)

private val serviceUi: List<ServiceUi> = listOf(
    ServiceUi("netflix", "Netflix", "视频 · 4K HDR", R.drawable.svc_netflix),
    ServiceUi("youtube", "YouTube", "视频 · Premium", R.drawable.svc_youtube),
    ServiceUi("disney_plus", "Disney+", "视频 · 4K", R.drawable.svc_disney_plus),
    ServiceUi("prime_video", "Prime Video", "视频 · 4K", R.drawable.svc_prime_video),
    ServiceUi("hbo_max", "HBO Max", "视频 · 4K", R.drawable.svc_hbo_max),
    ServiceUi("apple_tv_plus", "Apple TV+", "视频 · 4K", R.drawable.svc_apple_tv_plus),
    ServiceUi("spotify", "Spotify", "音乐 · 曲库", R.drawable.svc_spotify),
    ServiceUi("tiktok", "TikTok", "短视频 · 地区", R.drawable.svc_tiktok),
    ServiceUi("hulu", "Hulu", "视频 · 美国", R.drawable.svc_hulu),
    ServiceUi("viu", "Viu", "视频 · 亚洲", R.drawable.svc_viu),
    ServiceUi("dazn", "DAZN", "体育 · 日本", R.drawable.svc_dazn),
    ServiceUi("bilibili", "bilibili", "视频 · 港澳台", R.drawable.svc_bilibili),
    ServiceUi("iqiyi", "iQIYI", "视频 · 国际版", R.drawable.svc_iqiyi),
)

private enum class UnlockFilter(val label: String) {
    ALL("全部"),
    UNLOCKED("已解锁"),
    LOCKED("未解锁"),
}

@Composable
fun UnlockScreen(
    snapshot: UiSnapshot,
    connection: VpnConnectionState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val selected = snapshot.selectedProfile
    val connected = connection.status == VpnStatus.CONNECTED
    val routeKey = connectionRouteKey(selected?.id, connection)
    val state by NetworkInsights.unlockState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var filter by rememberSaveable { mutableStateOf(UnlockFilter.ALL) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(connected, routeKey, state.running, state.routeKey, state.results.size) {
        if (connected && !state.running &&
            (state.routeKey != routeKey || state.results.isEmpty())
        ) {
            NetworkInsights.runUnlockTests(routeKey)
        }
    }
    LaunchedEffect(state.testedAt) {
        if (state.testedAt != null) {
            while (true) {
                now = System.currentTimeMillis()
                delay(30_000)
            }
        }
    }
    LaunchedEffect(filter, state.results) {
        val remaining = serviceUi.count { spec ->
            when (filter) {
                UnlockFilter.ALL -> true
                UnlockFilter.UNLOCKED -> state.statusOf(spec.key) == UnlockStatus.UNLOCKED
                UnlockFilter.LOCKED -> state.statusOf(spec.key) == UnlockStatus.LOCKED
            }
        }
        if (filter != UnlockFilter.ALL && remaining == 0 && state.results.isNotEmpty()) {
            filter = UnlockFilter.ALL
        }
    }

    val resultsReady = state.routeKey == routeKey && state.results.isNotEmpty()
    val unlockedCount = if (resultsReady) state.unlockedCount else 0
    val lockedCount = if (resultsReady) state.lockedCount else 0
    val total = serviceUi.size
    val visibleServices = serviceUi.filter { spec ->
        when (filter) {
            UnlockFilter.ALL -> true
            UnlockFilter.UNLOCKED -> resultsReady && state.statusOf(spec.key) == UnlockStatus.UNLOCKED
            UnlockFilter.LOCKED -> resultsReady && state.statusOf(spec.key) == UnlockStatus.LOCKED
        }
    }

    fun startTest() {
        if (!connected || state.running) return
        scope.launch { NetworkInsights.runUnlockTests(routeKey) }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppDimens.ScreenHorizontal)
            .padding(bottom = 24.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        ScreenHeader(
            title = "解锁测试",
            subtitle = "流媒体解锁检测",
            leading = {
                HeaderIconButton(
                    onClick = onBack,
                    iconRes = R.drawable.ic_arrow_back,
                    contentDescription = "返回",
                )
            },
            actions = {
                HeaderCapsuleButton(
                    text = "重新测试",
                    onClick = ::startTest,
                    enabled = connected && !state.running,
                    iconRes = R.drawable.ic_sync,
                )
            },
        )
        Spacer(Modifier.height(8.dp))
        UnlockSummaryCard(
            snapshot = snapshot,
            connected = connected,
            running = state.running,
            resultsReady = resultsReady,
            unlockedCount = unlockedCount,
            lockedCount = lockedCount,
            failedCount = if (resultsReady) state.failedCount else 0,
            total = total,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UnlockFilter.entries.forEach { entry ->
                val count = when (entry) {
                    UnlockFilter.ALL -> total
                    UnlockFilter.UNLOCKED -> unlockedCount
                    UnlockFilter.LOCKED -> lockedCount
                }
                val active = filter == entry
                val shape = RoundedCornerShape(10.dp)
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(shape)
                        .then(
                            if (active) {
                                Modifier.background(appGradientBrush())
                            } else {
                                Modifier
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, semantic.cardBorderStrong, shape)
                            },
                        )
                        .clickable(enabled = entry == UnlockFilter.ALL || resultsReady) {
                            filter = entry
                        }
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        entry.label,
                        style = TextStyle(
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (active) semantic.onAccent else semantic.muted,
                        maxLines = 1,
                    )
                    Spacer(Modifier.size(5.dp))
                    Text(
                        count.toString(),
                        style = TextStyle(
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (active) semantic.onAccent else semantic.muted,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(11.dp))
        SectionLabel(
            text = "服务明细",
            modifier = Modifier.padding(horizontal = 4.dp),
            trailing = {
                SectionChip(
                    text = when {
                        !connected -> "未连接"
                        state.running -> "测试中"
                        resultsReady -> "$unlockedCount 项已解锁"
                        else -> "未测试"
                    },
                    tone = if (resultsReady && unlockedCount > 0) AppTone.OK else AppTone.SKY,
                )
            },
        )
        Spacer(Modifier.height(6.dp))
        if (visibleServices.isEmpty()) {
            GroupedCard {
                Text(
                    when {
                        !connected -> "连接 VPN 后即可检测当前线路的流媒体解锁情况。"
                        state.running -> "正在测试 13 项服务，请稍候…"
                        filter == UnlockFilter.UNLOCKED -> "当前线路没有已解锁的服务。"
                        filter == UnlockFilter.LOCKED -> "当前线路没有未解锁的服务。"
                        else -> "暂无检测结果。"
                    },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
                    style = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp),
                    color = semantic.muted,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleServices.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { spec ->
                            ServiceCard(
                                spec = spec,
                                status = if (resultsReady) state.statusOf(spec.key) else null,
                                running = connected && state.running,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = when {
                !connected -> "连接 VPN 后可检测当前出口 IP 的流媒体解锁情况"
                state.running -> "正在基于当前出口 IP 检测 13 项服务…"
                resultsReady -> {
                    val testedAt = state.testedAt
                    if (testedAt != null) {
                        "结果基于当前出口 IP · 上次测试 ${relativeTestTime(testedAt, now)}"
                    } else {
                        "结果基于当前出口 IP"
                    }
                }
                state.error != null -> state.error.orEmpty()
                else -> "结果基于当前出口 IP"
            },
            modifier = Modifier.fillMaxWidth(),
            style = TextStyle(
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = if (state.error != null && connected && !state.running) semantic.rose else semantic.muted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun UnlockSummaryCard(
    snapshot: UiSnapshot,
    connected: Boolean,
    running: Boolean,
    resultsReady: Boolean,
    unlockedCount: Int,
    lockedCount: Int,
    failedCount: Int,
    total: Int,
) {
    val semantic = AppSemanticColors
    val selected = snapshot.selectedProfile
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(24.dp)
    val background = if (dark) {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, semantic.surface2))
    } else {
        Brush.linearGradient(listOf(semantic.skySoft.copy(alpha = 0.55f), semantic.skySoft))
    }
    val progress = if (resultsReady && total > 0) unlockedCount.toFloat() / total else 0f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.dp, semantic.cardBorderStrong, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected != null) {
                    RegionBadge(
                        name = selected.name,
                        size = 20.dp,
                        fontSize = 9.sp,
                    )
                    Spacer(Modifier.size(5.dp))
                }
                Text(
                    if (selected != null) {
                        "当前线路 · ${selected.compactDisplayName()}"
                    } else {
                        "当前线路 · 未选择"
                    },
                    style = TextStyle(
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = semantic.ink2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.padding(top = 5.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    if (resultsReady) unlockedCount.toString() else "—",
                    style = TextStyle(
                        fontSize = 38.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = semantic.ink,
                    maxLines = 1,
                )
                Text(
                    "/ $total 项支持",
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                    style = TextStyle(
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = semantic.ink2,
                    maxLines = 1,
                )
            }
            Text(
                when {
                    !connected -> "未连接 · 连接后可开始检测"
                    running -> "正在测试 $total 项服务…"
                    resultsReady -> buildString {
                        append("$unlockedCount 项已解锁 · $lockedCount 项不可用")
                        if (failedCount > 0) append(" · $failedCount 项检测失败")
                    }
                    else -> "尚未测试"
                },
                modifier = Modifier.padding(top = 4.dp),
                style = TextStyle(
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = semantic.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier.size(84.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(84.dp)) {
                val stroke = 8.dp.toPx()
                val inset = stroke / 2f
                val arcSize = androidx.compose.ui.geometry.Size(
                    size.width - stroke,
                    size.height - stroke,
                )
                drawArc(
                    color = if (dark) semantic.surface3 else semantic.skyLine,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke),
                )
                if (progress > 0f) {
                    drawArc(
                        color = semantic.accentStrong,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (resultsReady) "${(progress * 100).toInt()}%" else "—",
                    style = TextStyle(
                        fontSize = 19.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = semantic.ink,
                )
                Text(
                    "解锁率",
                    modifier = Modifier.padding(top = 2.dp),
                    style = TextStyle(
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = semantic.muted,
                )
            }
        }
    }
}

@Composable
private fun ServiceCard(
    spec: ServiceUi,
    status: UnlockStatus?,
    running: Boolean,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(16.dp)
    val locked = status == UnlockStatus.LOCKED
    val failed = status == UnlockStatus.ERROR
    val background = if (dark || locked || failed) {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface))
    } else {
        Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.surface, semantic.skySoft.copy(alpha = 0.42f)),
        )
    }
    Row(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, semantic.cardBorderStrong, shape)
            .padding(start = 9.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val grayscale = remember { ColorMatrix().apply { setToSaturation(0f) } }
        Image(
            painterResource(spec.iconRes),
            contentDescription = spec.name,
            modifier = Modifier
                .size(32.dp)
                .alpha(if (locked || failed) 0.36f else 1f),
            colorFilter = if (locked || failed) ColorFilter.colorMatrix(grayscale) else null,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 7.dp),
        ) {
            Text(
                spec.name,
                style = TextStyle(
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = semantic.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                spec.meta,
                modifier = Modifier.padding(top = 2.dp),
                style = TextStyle(
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = semantic.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val stateText = when (status) {
            UnlockStatus.UNLOCKED -> "已解锁"
            UnlockStatus.LOCKED -> "未解锁"
            UnlockStatus.ERROR -> "检测失败"
            null -> if (running) "测试中" else "未测试"
        }
        val stateBg = when (status) {
            UnlockStatus.UNLOCKED -> semantic.okSoft
            UnlockStatus.LOCKED -> semantic.roseSoft
            UnlockStatus.ERROR -> semantic.sandSoft
            null -> semantic.surface2
        }
        val stateFg = when (status) {
            UnlockStatus.UNLOCKED -> semantic.ok
            UnlockStatus.LOCKED -> semantic.roseInk
            UnlockStatus.ERROR -> semantic.sandInk
            null -> semantic.muted
        }
        Text(
            stateText,
            modifier = Modifier
                .height(19.dp)
                .clip(RoundedCornerShape(50))
                .background(stateBg)
                .padding(horizontal = 5.dp, vertical = 3.dp),
            style = TextStyle(
                fontSize = 8.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
            ),
            color = stateFg,
            maxLines = 1,
        )
    }
}

private fun relativeTestTime(testedAt: Long, now: Long): String {
    val deltaSeconds = ((now - testedAt) / 1000).coerceAtLeast(0)
    return when {
        deltaSeconds < 60 -> "刚刚"
        deltaSeconds < 3600 -> "${deltaSeconds / 60} 分钟前"
        deltaSeconds < 86_400 -> "${deltaSeconds / 3600} 小时前"
        else -> "${deltaSeconds / 86_400} 天前"
    }
}
