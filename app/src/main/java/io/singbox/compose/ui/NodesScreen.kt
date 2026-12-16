package io.singbox.compose.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.core.LatencyTestBus
import io.singbox.compose.core.LatencyTestState
import io.singbox.compose.R
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.ShareLinkParser
import io.singbox.compose.data.SubscriptionDraft
import io.singbox.compose.data.SubscriptionImporter
import io.singbox.compose.data.UiSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val UNGROUPED_ID = "__ungrouped__"

private data class SubscriptionSection(
    val id: String,
    val name: String,
    val updatedAt: Long?,
    val profiles: List<ProxyProfile>,
)

@Composable
fun NodesScreen(
    snapshot: UiSnapshot,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onLatencies: (Map<String, Int>) -> Unit,
    onFavorite: (String, Boolean) -> Unit,
    onImport: (List<ProxyProfile>, SubscriptionDraft?) -> Unit,
    onUpdateSubscription: (String) -> Unit,
    onRequestLatencyTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var search by remember { mutableStateOf("") }
    var showImport by remember { mutableStateOf(false) }
    var detailProfile by remember { mutableStateOf<ProxyProfile?>(null) }
    val focusRequester = remember { FocusRequester() }
    val latencyState by LatencyTestBus.state.collectAsStateWithLifecycle()
    LaunchedEffect(latencyState.results) {
        if (latencyState.results.isNotEmpty()) {
            kotlinx.coroutines.delay(350)
            onLatencies(latencyState.results)
        }
    }

    val sections = remember(snapshot.subscriptions, snapshot.profiles) {
        buildList {
            snapshot.subscriptions
                .sortedByDescending { it.updatedAt }
                .forEach { subscription ->
                    add(
                        SubscriptionSection(
                            id = subscription.id,
                            name = subscription.name,
                            updatedAt = subscription.updatedAt,
                            profiles = snapshot.profiles.filter {
                                it.subscriptionId == subscription.id
                            },
                        ),
                    )
                }
            val ungrouped = snapshot.profiles.filter { it.subscriptionId == null }
            if (ungrouped.isNotEmpty()) {
                add(
                    SubscriptionSection(
                        id = UNGROUPED_ID,
                        name = "本地节点",
                        updatedAt = null,
                        profiles = ungrouped,
                    ),
                )
            }
        }
    }
    val initialGroup = snapshot.selectedProfile?.subscriptionId
        ?.takeIf { id -> sections.any { it.id == id } }
        ?: sections.firstOrNull()?.id
        ?: UNGROUPED_ID
    var selectedGroupId by remember { mutableStateOf(initialGroup) }
    LaunchedEffect(sections.map { it.id }) {
        if (sections.isNotEmpty() && sections.none { it.id == selectedGroupId }) {
            selectedGroupId = sections.first().id
        }
    }
    val activeSection = sections.firstOrNull { it.id == selectedGroupId }
        ?: sections.firstOrNull()
    val activeProfiles = activeSection?.profiles.orEmpty()
    val filtered = remember(activeProfiles, search) {
        val query = search.trim()
        if (query.isBlank()) {
            activeProfiles
        } else {
            activeProfiles.filter { profile ->
                profile.name.contains(query, ignoreCase = true) ||
                    profile.host.contains(query, ignoreCase = true) ||
                    profile.type.label.contains(query, ignoreCase = true)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "header") {
            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(9.dp))
                ScreenHeader(
                    title = "节点",
                    subtitle = "${snapshot.profiles.size} 个节点",
                    actions = {
                        SoftIconButton(
                            onClick = { focusRequester.requestFocus() },
                            iconRes = R.drawable.ic_search,
                            contentDescription = "搜索节点",
                        )
                        SoftIconButton(
                            onClick = onRequestLatencyTest,
                            iconRes = R.drawable.ic_speed,
                            contentDescription = if (latencyState.running) {
                                "正在测速 ${latencyState.completedCount}/${latencyState.totalCount}"
                            } else {
                                "全部节点测速"
                            },
                            enabled = !latencyState.running,
                        )
                        SoftIconButton(
                            onClick = { showImport = true },
                            iconRes = R.drawable.ic_add,
                            contentDescription = "导入订阅或节点",
                            primary = true,
                        )
                    },
                )
                Spacer(Modifier.height(10.dp))
                NodeSearchField(
                    value = search,
                    onValueChange = { search = it },
                    focusRequester = focusRequester,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sections.forEach { section ->
                        SubscriptionChip(
                            iconRes = if (section.id == UNGROUPED_ID) {
                                R.drawable.ic_nav_nodes
                            } else {
                                R.drawable.ic_airport
                            },
                            text = "${section.name} ${section.profiles.size}",
                            selected = section.id == (activeSection?.id),
                            onClick = {
                                selectedGroupId = section.id
                                search = ""
                            },
                        )
                    }
                }
                Spacer(Modifier.height(13.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (search.isBlank()) {
                            "${activeProfiles.size} 个节点"
                        } else {
                            "找到 ${filtered.size} 个节点"
                        },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        color = AppSemanticColors.muted,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (activeSection != null && activeSection.id != UNGROUPED_ID) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onUpdateSubscription(activeSection.id) }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                relativeUpdateTime(activeSection.updatedAt),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = AppSemanticColors.subtle,
                            )
                            Icon(
                                painterResource(R.drawable.ic_sync),
                                contentDescription = "更新当前订阅",
                                tint = AppSemanticColors.subtle,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
                if (
                    latencyState.running ||
                    latencyState.error.isNotBlank() ||
                    latencyState.expectedProfileIds.isNotEmpty()
                ) {
                    Spacer(Modifier.height(8.dp))
                    LatencyTestProgressCard(latencyState)
                }
                Spacer(Modifier.height(4.dp))
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty") {
                Text(
                    when {
                        sections.isEmpty() -> "还没有订阅或节点，点击右上角开始导入。"
                        search.isNotBlank() -> "当前订阅中没有匹配的节点。"
                        else -> "当前订阅还没有节点。"
                    },
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                )
            }
        } else {
            itemsIndexed(
                items = filtered,
                key = { _, profile -> profile.id },
            ) { index, profile ->
                val first = index == 0
                val last = index == filtered.lastIndex
                val shape = RoundedCornerShape(
                    topStart = if (first) 22.dp else 0.dp,
                    topEnd = if (first) 22.dp else 0.dp,
                    bottomStart = if (last) 22.dp else 0.dp,
                    bottomEnd = if (last) 22.dp else 0.dp,
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    shape = shape,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = if (first || last) 2.dp else 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Column {
                        if (!first) CompactDivider()
                        NodeCard(
                            profile = profile,
                            selected = profile.id == snapshot.selectedProfileId,
                            onClick = { onSelect(profile.id) },
                            onFavorite = { onFavorite(profile.id, !profile.favorite) },
                            onMore = { detailProfile = profile },
                            latencyError = latencyState.errors[profile.id],
                        )
                    }
                }
            }
        }
    }

    if (showImport) {
        ImportNodesDialog(
            onDismiss = { showImport = false },
            onImport = { nodes, subscription ->
                onImport(nodes, subscription)
                showImport = false
            },
        )
    }

    detailProfile?.let { profile ->
        UnifiedDialog(
            title = profile.name.ifBlank { "节点详情" },
            onDismissRequest = { detailProfile = null },
            confirmText = "选择",
            onConfirm = {
                onSelect(profile.id)
                detailProfile = null
            },
        ) {
            Text(
                "${profile.type.label} · ${profile.host}:${profile.port}",
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.muted,
            )
            Spacer(Modifier.height(14.dp))
            TextButton(
                onClick = {
                    onDelete(profile.id)
                    detailProfile = null
                },
                contentPadding = PaddingValues(0.dp),
            ) {
                Text("删除这个节点", color = AppSemanticColors.rose)
            }
        }
    }
}

@Composable
private fun LatencyTestProgressCard(state: LatencyTestState) {
    val semantic = AppSemanticColors
    val statusColor = when {
        state.error.isNotBlank() && !state.running -> semantic.rose
        state.running -> semantic.blue
        state.failedCount > 0 -> semantic.sand
        else -> semantic.sage
    }
    val title = when {
        state.running -> "正在测速"
        state.error.isNotBlank() -> "测速未完成"
        state.failedCount > 0 -> "测速完成"
        else -> "全部完成"
    }
    val detail = when {
        state.error.isNotBlank() && !state.running -> state.error
        state.running -> buildString {
            append("成功 ${state.successCount}")
            append(" · 失败 ${state.failedCount}")
            append(" · 剩余 ${(state.totalCount - state.completedCount).coerceAtLeast(0)}")
        }
        state.failedCount > 0 -> "成功 ${state.successCount} · 失败 ${state.failedCount}"
        else -> "成功 ${state.successCount} 个节点"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            semantic.line.copy(alpha = 0.72f),
        ),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniBadge(
                tint = statusColor,
                background = statusColor.copy(alpha = 0.14f),
                iconRes = R.drawable.ic_speed,
                size = 32.dp,
                corner = 11.dp,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "${state.completedCount} / ${state.totalCount}",
                        style = MaterialTheme.typography.labelLarge,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = statusColor,
                    trackColor = semantic.line.copy(alpha = 0.42f),
                )
                Text(
                    detail,
                    modifier = Modifier.padding(top = 5.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = if (state.error.isNotBlank() && !state.running) {
                        semantic.rose
                    } else {
                        semantic.muted
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NodeSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            AppSemanticColors.line.copy(alpha = 0.8f),
        ),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = AppSemanticColors.subtle,
                modifier = Modifier.size(17.dp),
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 9.dp)
                    .focusRequester(focusRequester),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { innerTextField ->
                    Box {
                        if (value.isBlank()) {
                            Text(
                                "搜索名称、地区或协议",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppSemanticColors.subtle,
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }
    }
}

@Composable
private fun SubscriptionChip(
    @androidx.annotation.DrawableRes iconRes: Int,
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val deep = if (LocalIsDarkTheme.current) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color(0xFF416B58)
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(13.dp),
        color = if (selected) deep else MaterialTheme.colorScheme.surface.copy(alpha = 0.76f),
        border = if (selected) null else androidx.compose.foundation.BorderStroke(
            1.dp,
            AppSemanticColors.line.copy(alpha = 0.9f),
        ),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val tint = if (selected) {
                if (LocalIsDarkTheme.current) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    androidx.compose.ui.graphics.Color.White
                }
            } else {
                AppSemanticColors.muted
            }
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = tint,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NodeCard(
    profile: ProxyProfile,
    selected: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    latencyError: String? = null,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(15.dp)
    val selectedBackground = semantic.sageSoft.copy(alpha = if (dark) 0.82f else 0.72f)
    val selectedBorder = if (dark) MaterialTheme.colorScheme.primary else semantic.sage
    val checkBackground = if (dark) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color(0xFF416B58)
    val checkForeground = if (dark) MaterialTheme.colorScheme.onPrimary else androidx.compose.ui.graphics.Color.White
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 1.dp)
            .clip(shape)
            .background(
                if (selected) {
                    selectedBackground
                } else {
                    MaterialTheme.colorScheme.surface
                },
            )
            .then(
                if (selected) {
                    Modifier.border(1.dp, selectedBorder, shape)
                } else {
                    Modifier
                },
            )
            .combinedClickable(onClick = onClick, onLongClick = onMore)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RegionBadge(
            name = profile.name,
            size = 31.dp,
            corner = 10.dp,
            fontSize = 12.sp,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
        ) {
            Text(
                profile.compactDisplayName(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                ),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    append(profile.type.label)
                    regionLabel(profile.name)?.let { append(" · $it") }
                },
                modifier = Modifier.padding(top = 1.dp),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                ),
                color = semantic.muted,
                letterSpacing = 0.sp,
                maxLines = 1,
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(17.dp)
                    .clip(CircleShape)
                    .background(checkBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = "当前节点",
                    tint = checkForeground,
                    modifier = Modifier.size(10.dp),
                )
            }
            Spacer(Modifier.size(4.dp))
        }
        when {
            latencyError != null -> Column(horizontalAlignment = Alignment.End) {
                Text(
                    "失败",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = semantic.rose,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    latencyError,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = semantic.rose,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            profile.latencyMs != null -> Text(
                "${profile.latencyMs} ms",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                ),
                color = latencyColor(profile.latencyMs),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onFavorite),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(
                    if (profile.favorite) R.drawable.ic_star else R.drawable.ic_star_outline,
                ),
                contentDescription = if (profile.favorite) "取消收藏" else "收藏",
                tint = if (profile.favorite) semantic.sand else semantic.subtle,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private enum class ImportMode {
    SUBSCRIPTION,
    LOCAL_NODES,
}

@Composable
private fun ImportNodesDialog(
    onDismiss: () -> Unit,
    onImport: (List<ProxyProfile>, SubscriptionDraft?) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var mode by remember { mutableStateOf(ImportMode.SUBSCRIPTION) }
    var content by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val source = content.trim()
    val isSubscription = mode == ImportMode.SUBSCRIPTION
    val sourceValid = if (isSubscription) {
        source.startsWith("https://", ignoreCase = true) &&
            !ShareLinkParser.isHttpsProxyLink(source)
    } else {
        content.isNotBlank()
    }

    UnifiedDialog(
        title = "导入订阅或节点",
        onDismissRequest = onDismiss,
        confirmText = when {
            loading -> "正在导入"
            isSubscription -> "导入订阅"
            else -> "导入到本地节点"
        },
        confirmEnabled = sourceValid && !loading,
        onConfirm = {
            scope.launch {
                loading = true
                error = null
                runCatching {
                    if (isSubscription) {
                        val subscription = SubscriptionDraft(
                            SubscriptionImporter.nameFromUrl(source),
                            source,
                        )
                        val nodes = SubscriptionImporter.fetch(subscription.url)
                        onImport(nodes, subscription)
                    } else {
                        val nodes = withContext(Dispatchers.Default) {
                            ShareLinkParser.parseMany(content)
                        }
                        onImport(nodes, null)
                    }
                }.onFailure {
                    error = it.message ?: "导入失败"
                }
                loading = false
            }
        },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(17.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    ImportMode.SUBSCRIPTION to "导入订阅",
                    ImportMode.LOCAL_NODES to "导入节点",
                ).forEach { (value, label) ->
                    val active = mode == value
                    val dark = LocalIsDarkTheme.current
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                if (active) {
                                    if (dark) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color(0xFF416B58)
                                } else {
                                    androidx.compose.ui.graphics.Color.Transparent
                                },
                            )
                            .clickable {
                                mode = value
                                content = ""
                                error = null
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) {
                                if (dark) MaterialTheme.colorScheme.onPrimary else androidx.compose.ui.graphics.Color.White
                            } else {
                                AppSemanticColors.muted
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(11.dp))
        Text(
            if (isSubscription) {
                "输入 HTTPS 订阅地址，导入后会创建独立的订阅分组。"
            } else {
                "粘贴节点分享链接或 Base64 节点列表，导入后统一归入“本地节点”分组。"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.muted,
        )
        Spacer(Modifier.height(11.dp))
        OutlinedTextField(
            value = content,
            onValueChange = {
                content = it
                error = null
            },
            modifier = if (isSubscription) {
                Modifier.fillMaxWidth()
            } else {
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 150.dp)
            },
            placeholder = {
                Text(
                    if (isSubscription) {
                        "https://…/subscription"
                    } else {
                        "vless://…、trojan://… 或粘贴多行节点"
                    },
                )
            },
            singleLine = isSubscription,
            minLines = if (isSubscription) 1 else 5,
            maxLines = if (isSubscription) 1 else 8,
            shape = RoundedCornerShape(17.dp),
        )
        error?.let {
            Text(
                it,
                modifier = Modifier.padding(top = 9.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.rose,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = {
                    clipboard.getText()?.text?.let { content = it }
                    error = null
                },
            ) {
                Icon(
                    painterResource(R.drawable.ic_paste),
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Text(" 从剪贴板粘贴")
            }
            Spacer(Modifier.weight(1f))
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(21.dp), strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
internal fun latencyColor(latency: Int?): androidx.compose.ui.graphics.Color = when {
    latency == null -> AppSemanticColors.subtle
    latency < 120 -> AppSemanticColors.sage
    latency < 260 -> AppSemanticColors.sand
    else -> AppSemanticColors.rose
}

internal fun ProxyProfile.compactDisplayName(): String {
    var value = name.trim()
    while (value.isNotEmpty()) {
        val first = value.codePointAt(0)
        if (first !in 0x1F1E6..0x1F1FF) break
        value = value.substring(Character.charCount(first)).trimStart()
    }
    return value.ifBlank { name }
}

private fun regionLabel(name: String): String? {
    val lower = name.lowercase()
    return when {
        "香港" in name || "hong kong" in lower || "hk" in lower -> "香港"
        "东京" in name || "大阪" in name || "日本" in name || "japan" in lower || "jp" in lower -> "日本"
        "新加坡" in name || "singapore" in lower || "sg" in lower -> "新加坡"
        "美国" in name || "洛杉矶" in name || "西雅图" in name || "united states" in lower || "us" in lower -> "美国"
        "台湾" in name || "台北" in name || "taiwan" in lower || "tw" in lower -> "台湾"
        "韩国" in name || "首尔" in name || "korea" in lower || "kr" in lower -> "韩国"
        "英国" in name || "伦敦" in name || "united kingdom" in lower || "uk" in lower -> "英国"
        else -> null
    }
}

private fun relativeUpdateTime(updatedAt: Long?): String {
    if (updatedAt == null || updatedAt <= 0) return ""
    val elapsed = (System.currentTimeMillis() - updatedAt).coerceAtLeast(0) / 1000
    return when {
        elapsed < 60 -> "刚刚更新"
        elapsed < 3600 -> "${elapsed / 60} 分钟前更新"
        elapsed < 86_400 -> "${elapsed / 3600} 小时前更新"
        else -> "${elapsed / 86_400} 天前更新"
    }
}
