package io.singbox.compose.ui.transit

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.R
import io.singbox.compose.core.LatencyTestState
import io.singbox.compose.data.NodeSortOrder
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RegionGroup
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.ui.AppSemanticColors
import io.singbox.compose.ui.RegionBadge
import io.singbox.compose.ui.compactDisplayName

private const val TRANSIT_HIGH_LATENCY_MS = 260

internal data class TransitNodeTab(
    val id: String,
    val label: String,
)

/**
 * 「线路」风格的节点页：搜索、下划线分组标签、地区自动选择卡片、
 * 紧凑通栏节点列表（国旗、名称、协议、延迟、收藏）。
 */
@Composable
internal fun TransitNodesBody(
    snapshot: UiSnapshot,
    latencyState: LatencyTestState,
    tabs: List<TransitNodeTab>,
    selectedTabId: String,
    onSelectTab: (String) -> Unit,
    activeProfiles: List<ProxyProfile>,
    showRegions: Boolean,
    regionGroups: List<RegionGroup>,
    sortOrder: NodeSortOrder,
    onSort: (NodeSortOrder) -> Unit,
    activeUpdatedLabel: String?,
    onUpdateSubscription: () -> Unit,
    onDeleteSubscription: () -> Unit,
    emptyText: String,
    onSelect: (String) -> Unit,
    onSelectRegion: (String) -> Unit,
    onFavorite: (String, Boolean) -> Unit,
    onMore: (ProxyProfile) -> Unit,
    onRequestLatencyTest: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val selectedRegionCode = snapshot.selectedRegionGroup?.code

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "header") {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "节点",
                        modifier = Modifier.weight(1f),
                        style = TransitType.PageTitle,
                        color = semantic.ink,
                        maxLines = 1,
                    )
                    TransitHeaderIconButton(
                        iconRes = R.drawable.ic_speed,
                        contentDescription = if (latencyState.running) {
                            "正在测速 ${latencyState.completedCount}/${latencyState.totalCount}"
                        } else {
                            "全部节点测速"
                        },
                        onClick = onRequestLatencyTest,
                        enabled = !latencyState.running,
                    )
                    TransitHeaderIconButton(
                        iconRes = R.drawable.ic_add,
                        contentDescription = "导入订阅或节点",
                        onClick = onOpenImport,
                    )
                }
                val searchShape = RoundedCornerShape(24.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(searchShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, semantic.line, searchShape)
                        .clickable(role = Role.Button, onClick = onOpenSearch)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        tint = semantic.iconMuted,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "搜索名称、地区或协议",
                        style = TransitType.Tabs,
                        color = semantic.ink2,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.size(8.dp))
            }
        }
        item(key = "tabs") {
            TransitUnderlineTabs(
                tabs = tabs.map { TransitTabLabel(it.id, it.label) },
                selectedId = selectedTabId,
                onSelect = onSelectTab,
            )
        }
        if (latencyState.running || latencyState.error.isNotBlank()) {
            item(key = "latency-progress") {
                TransitLatencyProgress(
                    state = latencyState,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
                )
            }
        }
        if (showRegions && regionGroups.isNotEmpty()) {
            item(key = "regions-title") {
                Text(
                    text = "自动选择最快节点",
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
                    style = TransitType.SectionTitle,
                    color = semantic.ink2,
                )
            }
            item(key = "regions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .selectableGroup(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                ) {
                    regionGroups.forEach { group ->
                        TransitRegionCard(
                            group = group,
                            selected = selectedRegionCode == group.code,
                            latency = regionMinLatency(group, latencyState),
                            onClick = { onSelectRegion(group.code) },
                        )
                    }
                }
            }
        }
        if (activeUpdatedLabel != null) {
            item(key = "subscription-actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activeUpdatedLabel,
                        modifier = Modifier.weight(1f),
                        style = TransitType.Body,
                        color = semantic.ink2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TransitTextButton(
                        text = "更新",
                        onClick = onUpdateSubscription,
                        iconRes = R.drawable.ic_sync,
                    )
                    TransitTextButton(
                        text = "删除订阅",
                        onClick = onDeleteSubscription,
                        color = semantic.rose,
                    )
                }
            }
        }
        item(key = "list-heading") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "节点",
                    modifier = Modifier.weight(1f),
                    style = TransitType.SectionTitle,
                    color = semantic.ink2,
                    maxLines = 1,
                )
                TransitSortMenu(current = sortOrder, onSelect = onSort)
            }
        }
        if (activeProfiles.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = emptyText,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                    style = TransitType.Tabs,
                    color = semantic.ink2,
                )
            }
        } else {
            itemsIndexed(
                items = activeProfiles,
                key = { _, profile -> profile.id },
            ) { index, profile ->
                Column {
                    TransitNodeRow(
                        profile = profile,
                        selected = selectedRegionCode == null &&
                            profile.id == snapshot.selectedProfileId,
                        latency = latencyState.results[profile.id] ?: profile.latencyMs,
                        latencyError = latencyState.errors[profile.id],
                        onClick = { onSelect(profile.id) },
                        onFavorite = { onFavorite(profile.id, !profile.favorite) },
                        onMore = { onMore(profile) },
                    )
                    if (index < activeProfiles.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 20.dp),
                            color = semantic.lineSoft,
                            thickness = 1.dp,
                        )
                    }
                }
            }
        }
    }
}

private fun regionMinLatency(group: RegionGroup, state: LatencyTestState): Int? =
    group.profiles.mapNotNull { state.results[it.id] ?: it.latencyMs }.minOrNull()

@Composable
private fun TransitRegionCard(
    group: RegionGroup,
    selected: Boolean,
    latency: Int?,
    onClick: () -> Unit,
) {
    val semantic = AppSemanticColors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .width(116.dp)
            .heightIn(min = 96.dp)
            .clip(shape)
            .background(if (selected) semantic.sageSoft else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (selected) semantic.sky else semantic.line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        RegionBadge(
            name = group.displayName,
            code = group.code,
            size = 26.dp,
            fontSize = 11.sp,
        )
        Text(
            text = group.displayName,
            modifier = Modifier.padding(top = 6.dp),
            style = TransitType.ItemTitle,
            color = semantic.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = buildString {
                append("${group.profiles.size} 个")
                latency?.let { append("，$it ms") }
            },
            modifier = Modifier.padding(top = 2.dp),
            style = TransitType.Body.copy(fontFeatureSettings = "tnum"),
            color = semantic.ink2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransitNodeRow(
    profile: ProxyProfile,
    selected: Boolean,
    latency: Int?,
    latencyError: String?,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onMore: () -> Unit,
) {
    val semantic = AppSemanticColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .background(if (selected) semantic.sageSoft else Color.Transparent)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onMore)
            .padding(start = 20.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RegionBadge(name = profile.name, size = 30.dp, fontSize = 10.sp)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
        ) {
            Text(
                text = profile.compactDisplayName(),
                style = TransitType.ItemTitle,
                color = semantic.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = profile.type.label,
                modifier = Modifier.padding(top = 2.dp),
                style = TransitType.Body,
                color = semantic.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(4.dp, semantic.sky, CircleShape),
            )
        }
        when {
            latencyError != null -> Column(
                modifier = Modifier
                    .widthIn(max = 100.dp)
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = "失败",
                    style = TransitType.Body.copy(fontWeight = FontWeight.Bold),
                    color = semantic.rose,
                    maxLines = 1,
                )
                Text(
                    text = latencyError,
                    style = TransitType.Body,
                    color = semantic.rose,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            latency != null -> Text(
                text = "$latency ms",
                modifier = Modifier.padding(horizontal = 4.dp),
                style = TransitType.Latency,
                color = if (latency >= TRANSIT_HIGH_LATENCY_MS) semantic.sand else semantic.ink,
                maxLines = 1,
            )
            else -> Text(
                text = "未测速",
                modifier = Modifier.padding(horizontal = 4.dp),
                style = TransitType.Body,
                color = semantic.ink2,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onFavorite),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(
                    if (profile.favorite) R.drawable.ic_star else R.drawable.ic_star_outline,
                ),
                contentDescription = if (profile.favorite) "取消收藏" else "收藏",
                tint = if (profile.favorite) semantic.star else semantic.iconMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun TransitSortMenu(
    current: NodeSortOrder,
    onSelect: (NodeSortOrder) -> Unit,
) {
    val semantic = AppSemanticColors
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button) { expanded = true }
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "按${current.label}排序",
                style = TransitType.Action.copy(fontWeight = FontWeight.Bold),
                color = semantic.sky,
                maxLines = 1,
            )
            Icon(
                painterResource(R.drawable.ic_arrow_down),
                contentDescription = null,
                tint = semantic.sky,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(18.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            NodeSortOrder.entries.forEach { option ->
                val selected = option == current
                DropdownMenuItem(
                    text = {
                        Text(
                            option.label,
                            style = TransitType.Tabs,
                            color = if (selected) semantic.sky else semantic.ink,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = "当前排序",
                                tint = semantic.sky,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun TransitLatencyProgress(
    state: LatencyTestState,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val running = state.running
    val title = if (running) "正在测速" else "测速未完成"
    val detail = if (running) {
        buildString {
            append("成功 ${state.successCount}")
            append(" · 失败 ${state.failedCount}")
            append(" · 剩余 ${(state.totalCount - state.completedCount).coerceAtLeast(0)}")
        }
    } else {
        state.error.ifBlank { "测速未完成" }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = TransitType.ItemTitle,
                color = semantic.ink,
                maxLines = 1,
            )
            Text(
                text = "${state.completedCount} / ${state.totalCount}",
                style = TransitType.Action.copy(fontWeight = FontWeight.Bold),
                color = if (running) semantic.sky else semantic.rose,
                maxLines = 1,
            )
        }
        if (running) {
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = semantic.sky,
                trackColor = semantic.trackOff,
            )
        }
        Text(
            text = detail,
            modifier = Modifier.padding(top = 6.dp),
            style = TransitType.Body.copy(fontFeatureSettings = "tnum"),
            color = if (running) semantic.ink2 else semantic.rose,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
