package io.singbox.compose.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.core.LatencyTestBus
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.ShareLinkParser
import io.singbox.compose.data.SubscriptionDraft
import io.singbox.compose.data.SubscriptionImporter
import io.singbox.compose.data.UiSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var filter by remember { mutableStateOf("全部") }
    var showImport by remember { mutableStateOf(false) }
    var detailProfile by remember { mutableStateOf<ProxyProfile?>(null) }
    val latencyState by LatencyTestBus.state.collectAsStateWithLifecycle()
    LaunchedEffect(latencyState.results) {
        if (latencyState.results.isNotEmpty()) {
            kotlinx.coroutines.delay(350)
            onLatencies(latencyState.results)
        }
    }

    val filtered = remember(snapshot.profiles, search, filter) {
        snapshot.profiles.filter { profile ->
            val matchesSearch = search.isBlank() || listOf(
                profile.name,
                profile.host,
                profile.type.label,
            ).any { it.contains(search, ignoreCase = true) }
            val matchesFilter = filter == "全部" || profile.type.label == filter
            matchesSearch && matchesFilter
        }
    }
    val filters = remember(snapshot.profiles) {
        listOf("全部") + snapshot.profiles.map { it.type.label }.distinct()
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(10.dp))
            BrandHeader(
                title = "节点",
                eyebrow = "NODE LIBRARY",
                onMore = { showImport = true },
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "订阅分组",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                TextButton(onClick = { showImport = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Text(" 添加订阅")
                }
            }
            if (snapshot.subscriptions.isEmpty()) {
                Text(
                    "暂无订阅分组，可从右上角菜单或这里添加。",
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppSemanticColors.subtle,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    snapshot.subscriptions
                        .sortedByDescending { it.updatedAt }
                        .forEach { subscription ->
                            SubscriptionGroupRow(
                                name = subscription.name,
                                url = subscription.url,
                                nodeCount = snapshot.profiles.count {
                                    it.subscriptionId == subscription.id
                                },
                                onUpdate = { onUpdateSubscription(subscription.id) },
                            )
                        }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索节点、地区或协议") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
            )
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filters.forEach { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { filter = item },
                        label = {
                            Text(if (item == "全部") "全部 ${snapshot.profiles.size}" else item)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppSemanticColors.sageSoft,
                            selectedLabelColor = AppSemanticColors.sage,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = filter == item,
                            borderColor = AppSemanticColors.line,
                            selectedBorderColor = AppSemanticColors.sage.copy(alpha = 0.5f),
                        ),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (latencyState.error.isNotBlank()) {
                        latencyState.error
                    } else if (latencyState.running) {
                        val completed = latencyState.results.size + latencyState.errors.size
                        "真实链路测速 $completed/${latencyState.expectedProfileIds.size}"
                    } else if (latencyState.results.isNotEmpty() || latencyState.errors.isNotEmpty()) {
                        "完成 ${latencyState.results.size} 个，失败 ${latencyState.errors.size} 个"
                    } else {
                        "通过节点访问 generate_204 测试真实延迟"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (latencyState.error.isNotBlank()) {
                        AppSemanticColors.rose
                    } else {
                        AppSemanticColors.subtle
                    },
                )
                AssistChip(
                    onClick = onRequestLatencyTest,
                    enabled = !latencyState.running,
                    label = {
                        Text(if (latencyState.running) "测速中" else "批量测速")
                    },
                    leadingIcon = {
                        if (latencyState.running) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                Icons.Rounded.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    },
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(AppSemanticColors.sageSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        SingBoxPackageMark(Modifier.size(38.dp), AppSemanticColors.sage)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        if (snapshot.profiles.isEmpty()) "还没有节点" else "没有匹配的节点",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        "支持 VLESS、VMess、Trojan、Shadowsocks、Hysteria2、TUIC、Socks 和 JSON 配置",
                        modifier = Modifier.padding(top = 7.dp, bottom = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppSemanticColors.muted,
                    )
                    Button(
                        onClick = { showImport = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" 导入节点")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                item {
                    Text(
                        text = "轻触选择 · 星标收藏 · 右侧菜单可测速或删除",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppSemanticColors.subtle,
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                    )
                }
                items(filtered, key = { it.id }) { profile ->
                    NodeCard(
                        profile = profile,
                        selected = snapshot.selectedProfile?.id == profile.id,
                        onClick = { onSelect(profile.id) },
                        onFavorite = { onFavorite(profile.id, !profile.favorite) },
                        onMore = { detailProfile = profile },
                        latencyError = latencyState.errors[profile.id],
                    )
                }
            }
        }
    }

    if (showImport) {
        ImportNodesDialog(
            onDismiss = { showImport = false },
            onImport = { nodes, subscription ->
                onImport(nodes, subscription)
                filter = "全部"
                showImport = false
            },
        )
    }

    detailProfile?.let { profile ->
        UnifiedDialog(
            title = profile.name,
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AssistChip(
                    onClick = {
                        onDelete(profile.id)
                        detailProfile = null
                    },
                    label = { Text("删除") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        labelColor = AppSemanticColors.rose,
                        leadingIconContentColor = AppSemanticColors.rose,
                    ),
                )
            }
        }
    }
}

@Composable
private fun SubscriptionGroupRow(
    name: String,
    url: String,
    nodeCount: Int,
    onUpdate: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 7.dp, bottom = 7.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "$nodeCount 个节点 · ${url.substringAfter("://").substringBefore('/')}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppSemanticColors.subtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onUpdate) {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" 更新")
            }
        }
    }
}

@Composable
internal fun NodeCard(
    profile: ProxyProfile,
    selected: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onMore: () -> Unit,
    latencyError: String? = null,
) {
    val semantic = AppSemanticColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(
                if (selected) {
                    Modifier.border(
                        1.dp,
                        semantic.sage.copy(alpha = 0.55f),
                        MaterialTheme.shapes.medium,
                    )
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) semantic.sageSoft.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
            ) {
                Text(
                    profile.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) {
                        lerp(
                            AppSemanticColors.sage,
                            MaterialTheme.colorScheme.onSurface,
                            0.48f,
                        )
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.padding(top = 1.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        profile.type.label,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.blue,
                    )
                    Text(
                        profile.host,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(
                modifier = Modifier.widthIn(max = 94.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = when {
                        latencyError != null -> "失败"
                        profile.latencyMs != null -> "${profile.latencyMs} ms"
                        else -> "—"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (latencyError != null) {
                        AppSemanticColors.rose
                    } else {
                        latencyColor(profile.latencyMs)
                    },
                    textAlign = TextAlign.End,
                )
                if (latencyError != null) {
                    Text(
                        text = latencyError,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppSemanticColors.rose,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onFavorite,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = if (profile.favorite) {
                        Icons.Rounded.Star
                    } else {
                        Icons.Rounded.StarBorder
                    },
                    contentDescription = if (profile.favorite) "取消收藏" else "收藏节点",
                    tint = if (profile.favorite) {
                        AppSemanticColors.sand
                    } else {
                        AppSemanticColors.subtle
                    },
                )
            }
            IconButton(
                onClick = onMore,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = "节点菜单")
            }
        }
    }
}

@Composable
private fun ImportNodesDialog(
    onDismiss: () -> Unit,
    onImport: (List<ProxyProfile>, SubscriptionDraft?) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var content by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    UnifiedDialog(
        title = "导入节点",
        onDismissRequest = onDismiss,
        confirmText = if (loading) "导入中" else "开始导入",
        confirmEnabled = content.isNotBlank() && !loading,
        onConfirm = {
            scope.launch {
                loading = true
                error = null
                runCatching {
                    val source = content.trim()
                    val isSubscriptionUrl = source.startsWith("https://")
                    val subscription = if (isSubscriptionUrl) {
                        SubscriptionDraft(SubscriptionImporter.nameFromUrl(source), source)
                    } else {
                        null
                    }
                    val nodes = if (subscription != null) {
                        SubscriptionImporter.fetch(subscription.url)
                    } else {
                        withContext(Dispatchers.Default) {
                            ShareLinkParser.parseMany(content)
                        }
                    }
                    onImport(nodes, subscription)
                }.onFailure {
                    error = it.message ?: "导入失败"
                }
                loading = false
            }
        },
    ) {
        Text(
            "粘贴单个节点、Base64 订阅，或直接输入订阅地址。",
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.muted,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = content,
            onValueChange = {
                content = it
                error = null
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 154.dp),
            placeholder = { Text("vless://… 或 https://…/subscription") },
            minLines = 5,
            maxLines = 8,
            shape = RoundedCornerShape(18.dp),
            keyboardActions = KeyboardActions.Default,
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
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = {
                    clipboard.getText()?.text?.let { content = it }
                    error = null
                },
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(17.dp))
                Text(" 粘贴")
            }
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(21.dp), strokeWidth = 2.dp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        " 订阅会自动转换",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppSemanticColors.subtle,
                    )
                }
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
