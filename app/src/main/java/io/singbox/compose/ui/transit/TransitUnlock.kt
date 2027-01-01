package io.singbox.compose.ui.transit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.R
import io.singbox.compose.data.RegionCatalog
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.data.UnlockService
import io.singbox.compose.data.UnlockSessionState
import io.singbox.compose.data.UnlockState
import io.singbox.compose.data.UnlockTestResult
import io.singbox.compose.data.normalizeRegionCode
import io.singbox.compose.data.unlockRegionAlpha2
import io.singbox.compose.ui.AppSemanticColors
import io.singbox.compose.ui.RegionBadge
import io.singbox.compose.ui.compactDisplayName
import io.singbox.compose.ui.relativeTestTime
import io.singbox.compose.ui.unlockServiceIcon
import io.singbox.compose.ui.unlockStatusText

/**
 * 解锁结果分组：可用（YES）、存疑（RISKY/SOON）、不可用（NO/FAILED）、待检测。
 * 测试进行中返回一个没有标题的整组，保持服务原始顺序，避免列表跳动。
 */
internal fun transitUnlockGroups(
    state: UnlockSessionState,
): List<Pair<String, List<UnlockService>>> {
    val all = UnlockService.entries
    if (state.isBusy) return listOf("" to all)
    val yes = all.filter { state.results[it]?.state == UnlockState.YES }
    val risky = all.filter {
        val s = state.results[it]?.state
        s == UnlockState.RISKY || s == UnlockState.SOON
    }
    val no = all.filter {
        val s = state.results[it]?.state
        s == UnlockState.NO || s == UnlockState.FAILED
    }
    val pending = all.filter {
        val s = state.results[it]?.state
        s == null || s == UnlockState.PENDING
    }
    return listOf(
        "可用" to yes,
        "存疑" to risky,
        "不可用" to no,
        "待检测" to pending,
    ).filter { it.second.isNotEmpty() }
}

/** 结果行右侧文字：不可用显示说明，其余优先显示地区，没有地区时显示状态。 */
internal fun transitUnlockRightText(
    result: UnlockTestResult,
    state: UnlockState,
): String {
    val statusText = unlockStatusText(state)
    val regionCode = normalizeRegionCode(result.region)
    val regionInfo = unlockRegionAlpha2(result.region)?.let(RegionCatalog::resolve)
    val regionLabel = regionInfo?.displayName ?: regionCode
    return when (state) {
        UnlockState.NO, UnlockState.FAILED ->
            result.note?.takeIf { it.isNotBlank() && it != statusText }
                ?: regionLabel
                ?: statusText
        UnlockState.PENDING, UnlockState.TESTING -> statusText
        else -> regionLabel ?: statusText
    }
}

/**
 * 「线路」风格的解锁测试页：顶部线路摘要卡片，结果按状态分组展示为双列服务卡片，
 * 保留原有服务图标，点击单卡即可重测该项。
 */
@Composable
internal fun TransitUnlockBody(
    snapshot: UiSnapshot,
    connected: Boolean,
    state: UnlockSessionState,
    now: Long,
    onBack: () -> Unit,
    onTestAll: () -> Unit,
    onTestOne: (UnlockService) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val selected = snapshot.selectedProfile
    val selectedRegion = snapshot.selectedRegionGroup
    val total = UnlockService.entries.size
    val resultsReady = state.results.isNotEmpty()
    val groups = transitUnlockGroups(state)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 16.dp, top = 4.dp)
                    .heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TransitHeaderIconButton(
                    iconRes = R.drawable.ic_arrow_back,
                    contentDescription = "返回",
                    onClick = onBack,
                )
                Text(
                    text = "解锁测试",
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp),
                    style = TransitType.PageTitle.copy(fontSize = 21.sp),
                    color = semantic.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TransitTextButton(
                    text = when {
                        state.running -> "测试中…"
                        resultsReady -> "重新测试"
                        else -> "测试全部"
                    },
                    onClick = onTestAll,
                    enabled = connected && !state.isBusy,
                    backgroundColor = if (connected && !state.isBusy) semantic.skySoft else null,
                    borderColor = if (connected && !state.isBusy) semantic.skyLine else null,
                )
            }
        }
        item(key = "summary") {
            TransitCard(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectedRegion != null || selected != null) {
                        RegionBadge(
                            name = selectedRegion?.displayName ?: selected?.name.orEmpty(),
                            code = selectedRegion?.code,
                            size = 34.dp,
                            fontSize = 11.sp,
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                selectedRegion != null -> "${selectedRegion.displayName} · 自动选择"
                                selected != null -> selected.compactDisplayName()
                                else -> "未选择线路"
                            },
                            style = TransitType.ItemTitle,
                            color = semantic.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                !connected -> "未连接"
                                state.isBusy -> "正在测试…"
                                state.testedAt != null -> "${relativeTestTime(state.testedAt, now)}测试 · 点击单卡可重测"
                                else -> "尚未测试"
                            },
                            modifier = Modifier.padding(top = 2.dp),
                            style = TransitType.Body,
                            color = semantic.ink2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    val badgeBg = when {
                        resultsReady -> semantic.okSoft
                        state.isBusy -> semantic.skySoft
                        else -> semantic.surface2
                    }
                    val badgeFg = when {
                        resultsReady -> semantic.ok
                        state.isBusy -> semantic.sky
                        else -> semantic.ink2
                    }
                    Text(
                        text = when {
                            resultsReady -> "${state.supportedCount} / $total 可用"
                            state.isBusy -> "测试中…"
                            else -> "待测试"
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(badgeBg)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        style = TransitType.Latency,
                        color = badgeFg,
                        maxLines = 1,
                    )
                }
            }
        }
        groups.forEach { (title, services) ->
            if (title.isNotBlank()) {
                item(key = "group-$title") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title,
                            modifier = Modifier.weight(1f),
                            style = TransitType.SectionTitle,
                            color = semantic.ink2,
                            maxLines = 1,
                        )
                        Text(
                            text = "${services.size} 项",
                            style = TransitType.Tab,
                            color = semantic.muted,
                            maxLines = 1,
                        )
                    }
                }
            }
            val rows = services.chunked(2)
            itemsIndexed(
                items = rows,
                key = { _, pair -> "row-${pair.joinToString("-") { it.id }}" },
            ) { rowIndex, pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = if (rowIndex == 0 && title.isBlank()) 8.dp else 0.dp,
                            bottom = 10.dp,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { service ->
                        val testing = state.isTesting(service)
                        val result = state.resultOf(service)
                        TransitUnlockCard(
                            service = service,
                            result = result,
                            testing = testing,
                            canTest = connected && !state.running && !testing,
                            onTest = { onTestOne(service) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item(key = "footer") {
            val footer = when {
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
            }
            val footerColor = if (state.error != null && connected && !state.isBusy) {
                semantic.rose
            } else {
                semantic.ink2
            }
            Text(
                text = footer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp),
                style = TransitType.Body,
                color = footerColor,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TransitUnlockCard(
    service: UnlockService,
    result: UnlockTestResult,
    testing: Boolean,
    canTest: Boolean,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val state = if (testing) UnlockState.TESTING else result.state
    val statusLabel = transitUnlockRightText(result, state)
    val badgeFg = when (state) {
        UnlockState.YES -> semantic.ok
        UnlockState.RISKY, UnlockState.SOON -> semantic.sand
        UnlockState.NO, UnlockState.FAILED -> semantic.rose
        UnlockState.TESTING -> semantic.sky
        UnlockState.PENDING -> semantic.ink2
    }
    val badgeBg = when (state) {
        UnlockState.YES -> semantic.okSoft
        UnlockState.RISKY, UnlockState.SOON -> semantic.sandSoft
        UnlockState.NO, UnlockState.FAILED -> semantic.roseSoft
        UnlockState.TESTING -> semantic.skySoft
        UnlockState.PENDING -> semantic.surface2
    }
    Surface(
        modifier = modifier
            .heightIn(min = 86.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = canTest, role = Role.Button, onClick = onTest),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.line),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painterResource(unlockServiceIcon(service)),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBg)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = statusLabel,
                        style = TransitType.Tab.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = service.displayName,
                style = TransitType.ItemTitle.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
                color = if (state == UnlockState.NO || state == UnlockState.FAILED) {
                    semantic.ink2
                } else {
                    semantic.ink
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
