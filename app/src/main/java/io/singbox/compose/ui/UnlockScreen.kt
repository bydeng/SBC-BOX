package io.singbox.compose.ui

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.R
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.core.connectionRouteKey
import io.singbox.compose.data.RegionCatalog
import io.singbox.compose.data.ThemeStyle
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.data.UnlockService
import io.singbox.compose.data.UnlockSessionState
import io.singbox.compose.data.UnlockState
import io.singbox.compose.data.UnlockTestResult
import io.singbox.compose.data.UnlockTestService
import io.singbox.compose.data.normalizeRegionCode
import io.singbox.compose.data.unlockRegionAlpha2
import io.singbox.compose.ui.transit.TransitUnlockBody
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val UnlockTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.US).withZone(ZoneId.systemDefault())

private enum class UnlockFilter(val label: String) {
    ALL("全部"),
    SUPPORTED("支持"),
    AMBIGUOUS("存疑"),
    UNSUPPORTED("不支持"),
}

private fun UnlockFilter.matches(state: UnlockState?): Boolean = when (this) {
    UnlockFilter.ALL -> true
    UnlockFilter.SUPPORTED -> state == UnlockState.YES
    UnlockFilter.AMBIGUOUS -> state == UnlockState.RISKY || state == UnlockState.SOON
    UnlockFilter.UNSUPPORTED -> state == UnlockState.NO || state == UnlockState.FAILED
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
    val routeKey = connectionRouteKey(snapshot.selectedLineId, connection)
    val rawState by UnlockTestService.state.collectAsStateWithLifecycle()
    val state = if (rawState.routeKey == routeKey) {
        rawState
    } else {
        UnlockSessionState(routeKey = routeKey)
    }
    val scope = rememberCoroutineScope()
    var filter by rememberSaveable { mutableStateOf(UnlockFilter.ALL) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(connected, routeKey) {
        if (connected) {
            UnlockTestService.runAll(routeKey)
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
    LaunchedEffect(filter, state.results, state.isBusy) {
        val remaining = UnlockService.entries.count { service ->
            filter.matches(state.results[service]?.state)
        }
        if (filter != UnlockFilter.ALL &&
            remaining == 0 &&
            state.results.isNotEmpty() &&
            !state.isBusy
        ) {
            filter = UnlockFilter.ALL
        }
    }

    val resultsReady = state.results.isNotEmpty()
    val supportedCount = if (resultsReady) state.supportedCount else 0
    val ambiguousCount = if (resultsReady) state.ambiguousCount else 0
    val unsupportedCount = if (resultsReady) state.unsupportedCount else 0
    val total = UnlockService.entries.size
    val visibleServices = UnlockService.entries.filter { service ->
        filter == UnlockFilter.ALL || (resultsReady && filter.matches(state.results[service]?.state))
    }

    fun startAll() {
        if (!connected || state.isBusy) return
        scope.launch { UnlockTestService.runAll(routeKey, force = true) }
    }

    fun startOne(service: UnlockService) {
        if (!connected || state.running || state.isTesting(service)) return
        scope.launch { UnlockTestService.checkOne(routeKey, service) }
    }

    if (LocalThemeStyle.current == ThemeStyle.TRANSIT) {
        TransitUnlockBody(
            snapshot = snapshot,
            connected = connected,
            state = state,
            now = now,
            onBack = onBack,
            onTestAll = ::startAll,
            onTestOne = ::startOne,
            modifier = modifier,
        )
        return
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
            subtitle = "当前出口服务支持检测",
            leading = {
                HeaderIconButton(
                    onClick = onBack,
                    iconRes = R.drawable.ic_arrow_back,
                    contentDescription = "返回",
                )
            },
            actions = {
                HeaderCapsuleButton(
                    text = when {
                        state.running -> "测试中..."
                        resultsReady -> "重新测试"
                        else -> "测试全部"
                    },
                    onClick = ::startAll,
                    enabled = connected && !state.isBusy,
                    iconRes = if (state.running) null else R.drawable.ic_sync,
                )
            },
        )
        Spacer(Modifier.height(8.dp))
        UnlockSummaryCard(
            snapshot = snapshot,
            connected = connected,
            running = state.running,
            busy = state.isBusy,
            resultsReady = resultsReady,
            supportedCount = supportedCount,
            ambiguousCount = ambiguousCount,
            unsupportedCount = unsupportedCount,
            total = total,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            UnlockFilter.entries.forEach { entry ->
                val count = when (entry) {
                    UnlockFilter.ALL -> total
                    UnlockFilter.SUPPORTED -> supportedCount
                    UnlockFilter.AMBIGUOUS -> ambiguousCount
                    UnlockFilter.UNSUPPORTED -> unsupportedCount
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
                        .padding(horizontal = 9.dp),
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
                    Spacer(Modifier.size(4.dp))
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
                        state.isBusy -> "检测中"
                        resultsReady -> "$supportedCount 项支持"
                        else -> "未测试"
                    },
                    tone = if (resultsReady && supportedCount > 0) AppTone.OK else AppTone.SKY,
                )
            },
        )
        Spacer(Modifier.height(6.dp))
        if (visibleServices.isEmpty()) {
            GroupedCard {
                Text(
                    text = when {
                        !connected -> "连接 VPN 后即可检测当前出口的服务支持情况。"
                        state.isBusy -> "正在测试 $total 项服务，请稍候…"
                        filter == UnlockFilter.SUPPORTED -> "当前线路没有支持的服务。"
                        filter == UnlockFilter.AMBIGUOUS -> "当前线路没有存疑的服务。"
                        filter == UnlockFilter.UNSUPPORTED -> "当前线路没有不支持的服务。"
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
                        rowItems.forEach { service ->
                            ServiceCard(
                                service = service,
                                result = state.resultOf(service),
                                testing = state.isTesting(service),
                                canTest = connected && !state.running && !state.isTesting(service),
                                onTest = { startOne(service) },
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
                !connected -> "连接 VPN 后可检测当前出口的服务支持情况"
                state.isBusy -> "正在基于当前出口检测 $total 项服务…"
                resultsReady -> {
                    val testedAt = state.testedAt
                    if (testedAt != null) {
                        "结果基于当前出口 · 切换节点后请重新检测 · 上次测试 ${relativeTestTime(testedAt, now)}"
                    } else {
                        "结果基于当前出口 · 切换节点后请重新检测"
                    }
                }
                state.error != null -> state.error.orEmpty()
                else -> "结果基于当前出口"
            },
            modifier = Modifier.fillMaxWidth(),
            style = TextStyle(
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = if (state.error != null && connected && !state.isBusy) semantic.roseInk else semantic.muted,
            textAlign = TextAlign.Center,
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
    busy: Boolean,
    resultsReady: Boolean,
    supportedCount: Int,
    ambiguousCount: Int,
    unsupportedCount: Int,
    total: Int,
) {
    val semantic = AppSemanticColors
    val selected = snapshot.selectedProfile
    val selectedRegion = snapshot.selectedRegionGroup
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(24.dp)
    val background = if (dark) {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, semantic.surface2))
    } else {
        Brush.linearGradient(listOf(semantic.skySoft.copy(alpha = 0.55f), semantic.skySoft))
    }
    val progress = if (resultsReady && total > 0) supportedCount.toFloat() / total else 0f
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
                if (selectedRegion != null || selected != null) {
                    RegionBadge(
                        name = selectedRegion?.displayName ?: selected?.name.orEmpty(),
                        code = selectedRegion?.code,
                        size = 20.dp,
                        fontSize = 9.sp,
                    )
                    Spacer(Modifier.size(5.dp))
                }
                Text(
                    when {
                        selectedRegion != null ->
                            "当前线路 · ${selectedRegion.displayName} · 自动选择"
                        selected != null ->
                            "当前线路 · ${selected.compactDisplayName()}"
                        else -> "当前线路 · 未选择"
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
                    if (resultsReady) supportedCount.toString() else "—",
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
                text = when {
                    !connected -> "未连接 · 连接后可开始检测"
                    running -> "正在测试 $total 项服务…"
                    resultsReady -> "支持 $supportedCount · 存疑 $ambiguousCount · 不支持 $unsupportedCount"
                    busy -> "正在检测…"
                    else -> "尚未测试"
                },
                modifier = Modifier.padding(top = 4.dp),
                style = TextStyle(
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = semantic.muted,
                maxLines = 2,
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
                    "支持率",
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
    service: UnlockService,
    result: UnlockTestResult,
    testing: Boolean,
    canTest: Boolean,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(16.dp)
    val state = if (testing) UnlockState.TESTING else result.state
    val dimmed = state == UnlockState.NO || state == UnlockState.FAILED
    val background = if (!dark && state == UnlockState.YES) {
        Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.surface, semantic.skySoft.copy(alpha = 0.42f)),
        )
    } else {
        Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface),
        )
    }
    val stateBg = when (state) {
        UnlockState.YES -> semantic.okSoft
        UnlockState.NO, UnlockState.FAILED -> semantic.roseSoft
        UnlockState.RISKY, UnlockState.SOON -> semantic.sandSoft
        UnlockState.TESTING -> semantic.skySoft
        UnlockState.PENDING -> semantic.surface2
    }
    val stateFg = when (state) {
        UnlockState.YES -> semantic.ok
        UnlockState.NO, UnlockState.FAILED -> semantic.roseInk
        UnlockState.RISKY, UnlockState.SOON -> semantic.sandInk
        UnlockState.TESTING -> semantic.skyInk
        UnlockState.PENDING -> semantic.muted
    }
    val statusText = unlockStatusText(state)
    val dimmedMatrix = remember { ColorMatrix().apply { setToSaturation(0.68f) } }
    val regionCode = normalizeRegionCode(result.region)
    val regionInfo = unlockRegionAlpha2(result.region)?.let(RegionCatalog::resolve)
    val detail = if (testing) {
        "正在检测…"
    } else {
        result.note?.takeIf { it.isNotBlank() && it != statusText }
            ?: unlockServiceMeta(service)
    }

    Column(
        modifier = modifier
            .heightIn(min = 88.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, semantic.cardBorderStrong, shape)
            .clickable(enabled = canTest, onClick = onTest)
            .padding(horizontal = 9.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Image(
                painterResource(unlockServiceIcon(service)),
                contentDescription = service.displayName,
                modifier = Modifier
                    .size(28.dp)
                    .alpha(if (dimmed) 0.84f else 1f),
                colorFilter = if (dimmed) ColorFilter.colorMatrix(dimmedMatrix) else null,
            )
            Text(
                service.displayName,
                modifier = Modifier.weight(1f),
                style = TextStyle(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = semantic.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (testing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    color = semantic.skyInk,
                    strokeWidth = 2.dp,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(stateBg),
                    contentAlignment = Alignment.Center,
                ) {
                    when (state) {
                        UnlockState.YES -> Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = "支持",
                            tint = stateFg,
                            modifier = Modifier.size(10.dp),
                        )
                        UnlockState.NO, UnlockState.FAILED -> Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = "不支持",
                            tint = stateFg,
                            modifier = Modifier.size(10.dp),
                        )
                        UnlockState.RISKY, UnlockState.SOON, UnlockState.PENDING -> Text(
                            "?",
                            style = TextStyle(
                                fontSize = 10.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = stateFg,
                        )
                        UnlockState.TESTING -> Unit
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                statusText,
                modifier = Modifier
                    .height(19.dp)
                    .clip(RoundedCornerShape(50))
                    .background(stateBg)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                style = TextStyle(
                    fontSize = 9.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = stateFg,
                maxLines = 1,
            )
            if (!testing &&
                regionCode != null &&
                state != UnlockState.PENDING &&
                state != UnlockState.TESTING
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (regionInfo != null) {
                        RegionBadge(
                            name = regionInfo.displayName,
                            code = regionInfo.code,
                            size = 13.dp,
                            corner = 4.dp,
                        )
                    }
                    Text(
                        regionCode,
                        style = TextStyle(
                            fontSize = 8.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = semantic.muted,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (!testing && result.checkedAt > 0L) {
                Text(
                    UnlockTimeFormatter.format(Instant.ofEpochMilli(result.checkedAt)),
                    style = TextStyle(
                        fontSize = 8.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = semantic.muted,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            detail,
            modifier = Modifier.fillMaxWidth(),
            style = TextStyle(
                fontSize = 9.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = semantic.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun unlockStatusText(state: UnlockState): String = when (state) {
    UnlockState.PENDING -> "待检测"
    UnlockState.TESTING -> "检测中"
    UnlockState.YES -> "支持"
    UnlockState.NO -> "不支持"
    UnlockState.RISKY -> "存疑"
    UnlockState.SOON -> "即将上线"
    UnlockState.FAILED -> "测试失败"
}

private fun unlockServiceMeta(service: UnlockService): String = when (service) {
    UnlockService.BILIBILI_MAINLAND -> "视频 · 大陆"
    UnlockService.BILIBILI_HK_MC_TW -> "视频 · 港澳台"
    UnlockService.CHATGPT_WEB -> "AI · OpenAI"
    UnlockService.CLAUDE -> "AI · Anthropic"
    UnlockService.GEMINI -> "AI · Google"
    UnlockService.MUSE_AI -> "AI · 视频工具"
    UnlockService.YOUTUBE_PREMIUM -> "视频 · Premium"
    UnlockService.BAHAMUT_ANIME -> "动画 · 台湾"
    UnlockService.NETFLIX -> "视频 · 原创"
    UnlockService.DISNEY_PLUS -> "视频 · 地区"
    UnlockService.PRIME_VIDEO -> "视频 · 地区"
    UnlockService.SPOTIFY -> "音乐 · 曲库"
    UnlockService.TIKTOK -> "短视频 · 地区"
}

@DrawableRes
internal fun unlockServiceIcon(service: UnlockService): Int = when (service) {
    UnlockService.BILIBILI_MAINLAND -> R.drawable.svc_bilibili_mainland
    UnlockService.BILIBILI_HK_MC_TW -> R.drawable.svc_bilibili
    UnlockService.CHATGPT_WEB -> R.drawable.svc_chatgpt
    UnlockService.CLAUDE -> R.drawable.svc_claude
    UnlockService.GEMINI -> R.drawable.svc_gemini
    UnlockService.MUSE_AI -> R.drawable.svc_muse_ai
    UnlockService.YOUTUBE_PREMIUM -> R.drawable.svc_youtube
    UnlockService.BAHAMUT_ANIME -> R.drawable.svc_bahamut
    UnlockService.NETFLIX -> R.drawable.svc_netflix
    UnlockService.DISNEY_PLUS -> R.drawable.svc_disney_plus
    UnlockService.PRIME_VIDEO -> R.drawable.svc_prime_video
    UnlockService.SPOTIFY -> R.drawable.svc_spotify
    UnlockService.TIKTOK -> R.drawable.svc_tiktok
}

internal fun relativeTestTime(testedAt: Long, now: Long): String {
    val deltaSeconds = ((now - testedAt) / 1000).coerceAtLeast(0)
    return when {
        deltaSeconds < 60 -> "刚刚"
        deltaSeconds < 3600 -> "${deltaSeconds / 60} 分钟前"
        deltaSeconds < 86_400 -> "${deltaSeconds / 3600} 小时前"
        else -> "${deltaSeconds / 86_400} 天前"
    }
}
