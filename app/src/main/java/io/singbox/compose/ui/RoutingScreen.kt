package io.singbox.compose.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RouteTargetResolver
import io.singbox.compose.data.RuleDownloader
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.UiSnapshot
import java.net.URI
import kotlinx.coroutines.launch

@Composable
fun RoutingScreen(
    snapshot: UiSnapshot,
    onMode: (RoutingMode) -> Unit,
    onBypassLan: (Boolean) -> Unit,
    onBlockQuic: (Boolean) -> Unit,
    onBlockAds: (Boolean) -> Unit,
    onGooglePlay: (Boolean) -> Unit,
    onChinaDomains: (Boolean) -> Unit,
    onChinaIp: (Boolean) -> Unit,
    onAddCustomRule: (CustomRouteRule) -> Unit,
    onUpdateCustomRules: (List<CustomRouteRule>) -> Unit,
    onDeleteCustomRule: (String) -> Unit,
    onToggleCustomRule: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val routing = snapshot.routing
    var showAddRule by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<CustomRouteRule?>(null) }
    var updatingRules by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf("") }
    var updateSucceeded by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val semantic = AppSemanticColors

    fun updateAllRules() {
        if (updatingRules) return
        scope.launch {
            updatingRules = true
            updateSucceeded = true
            val rules = snapshot.customRules
            val updated = mutableListOf<CustomRouteRule>()
            var failures = 0
            var firstError = ""
            rules.forEachIndexed { index, rule ->
                updateMessage = "正在更新 ${index + 1}/${rules.size}"
                runCatching {
                    RuleDownloader.update(context, rule)
                }.onSuccess {
                    updated += it
                }.onFailure {
                    failures++
                    if (firstError.isBlank()) firstError = it.message.orEmpty()
                }
            }
            onUpdateCustomRules(updated)
            updateSucceeded = failures == 0
            updateMessage = if (failures == 0) {
                "已更新 ${updated.size} 条规则"
            } else {
                "成功 ${updated.size} 条，失败 $failures 条${
                    firstError.takeIf(String::isNotBlank)?.let { "：$it" }.orEmpty()
                }"
            }
            updatingRules = false
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 26.dp),
    ) {
        Spacer(Modifier.height(9.dp))
        ScreenHeader(
            title = "分流",
            actions = {
                SoftIconButton(
                    onClick = ::updateAllRules,
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "更新规则",
                )
            },
        )
        Spacer(Modifier.height(12.dp))
        RoutingModeCard(routing.mode, onMode)
        Spacer(Modifier.height(13.dp))
        SectionLabel(
            "默认策略",
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(6.dp))
        GroupedCard {
            CompactSettingRow(
                icon = Icons.Rounded.Wifi,
                iconTint = semantic.sage,
                title = "局域网与本地域名直连",
                trailing = {
                    MorandiSwitch(
                        checked = routing.bypassLan,
                        onCheckedChange = onBypassLan,
                    )
                },
            )
            CompactDivider()
            CompactSettingRow(
                icon = Icons.Rounded.Block,
                iconTint = semantic.rose,
                title = "阻止 QUIC",
                trailing = {
                    MorandiSwitch(
                        checked = routing.blockQuic,
                        onCheckedChange = onBlockQuic,
                        enabled = routing.mode == RoutingMode.RULES,
                    )
                },
            )
            CompactDivider()
            CompactSettingRow(
                icon = Icons.Rounded.Public,
                iconTint = semantic.rose,
                title = "广告与跟踪",
                trailing = {
                    MorandiSwitch(
                        checked = routing.blockAds,
                        onCheckedChange = onBlockAds,
                        enabled = routing.mode == RoutingMode.RULES,
                    )
                },
            )
            CompactDivider()
            CompactSettingRow(
                icon = Icons.Rounded.Storefront,
                iconTint = semantic.blue,
                title = "Google Play 代理",
                trailing = {
                    MorandiSwitch(
                        checked = routing.googlePlay,
                        onCheckedChange = onGooglePlay,
                        enabled = routing.mode == RoutingMode.RULES,
                    )
                },
            )
            CompactDivider()
            CompactSettingRow(
                icon = Icons.Rounded.Language,
                iconTint = semantic.sand,
                title = "中国域名直连",
                trailing = {
                    MorandiSwitch(
                        checked = routing.chinaDomains,
                        onCheckedChange = onChinaDomains,
                        enabled = routing.mode == RoutingMode.RULES,
                    )
                },
            )
            CompactDivider()
            CompactSettingRow(
                icon = Icons.Rounded.AccountTree,
                iconTint = semantic.sand,
                title = "中国 IP 直连",
                trailing = {
                    MorandiSwitch(
                        checked = routing.chinaIp,
                        onCheckedChange = onChinaIp,
                        enabled = routing.mode == RoutingMode.RULES,
                    )
                },
            )
        }
        Spacer(Modifier.height(13.dp))
        SectionLabel(
            "自定义规则",
            modifier = Modifier.padding(horizontal = 4.dp),
            trailing = {
                TextButton(
                    onClick = { showAddRule = true },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                ) {
                    Text("＋ 新建")
                }
            },
        )
        if (updateMessage.isNotBlank()) {
            Text(
                updateMessage,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = if (updatingRules || updateSucceeded) semantic.muted else semantic.rose,
            )
        }
        if (routing.mode != RoutingMode.RULES && snapshot.customRules.isNotEmpty()) {
            Text(
                "自定义规则仅在“规则分流”模式下生效",
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = semantic.sand,
            )
        }
        Spacer(Modifier.height(4.dp))
        if (snapshot.customRules.isEmpty()) {
            GroupedCard {
                Text(
                    "输入 sing-box .srs 或 source JSON 地址，添加自己的分流规则。",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 15.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = semantic.muted,
                )
            }
        } else {
            GroupedCard {
                snapshot.customRules.forEachIndexed { index, rule ->
                    if (index > 0) CompactDivider()
                    CustomRuleCard(
                        rule = rule,
                        target = RouteTargetResolver.targetLabel(
                            rule,
                            snapshot.profiles,
                            snapshot.selectedProfile,
                        ),
                        enabled = routing.mode == RoutingMode.RULES,
                        onClick = { editingRule = rule },
                        onToggle = { onToggleCustomRule(rule.id, it) },
                    )
                }
            }
        }
    }

    if (showAddRule) {
        AddCustomRuleDialog(
            snapshot = snapshot,
            onDismiss = { showAddRule = false },
            onAdded = {
                onAddCustomRule(it)
                showAddRule = false
            },
        )
    }

    editingRule?.let { rule ->
        EditCustomRuleTargetDialog(
            snapshot = snapshot,
            rule = rule,
            onDismiss = { editingRule = null },
            onDelete = {
                onDeleteCustomRule(rule.id)
                editingRule = null
            },
            onSave = { updated ->
                onUpdateCustomRules(listOf(updated))
                editingRule = null
            },
        )
    }
}

@Composable
private fun CustomRuleCard(
    rule: CustomRouteRule,
    target: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val semantic = AppSemanticColors
    val lower = "${rule.id} ${rule.name}".lowercase()
    val background = when {
        "youtube" in lower -> semantic.roseSoft
        "telegram" in lower || "youtube" in lower -> semantic.blueSoft
        "ai" in lower -> semantic.blueSoft
        else -> semantic.sageSoft
    }
    val tint = when {
        "youtube" in lower -> semantic.rose
        "telegram" in lower || "ai" in lower -> semantic.blue
        else -> semantic.sage
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            "youtube" in lower -> MiniBadge(
                tint = tint,
                background = background,
                icon = Icons.Rounded.PlayArrow,
                size = 31.dp,
                corner = 11.dp,
            )
            "telegram" in lower -> MiniBadge(
                tint = semantic.blue,
                background = semantic.blueSoft,
                icon = Icons.Rounded.Send,
                size = 31.dp,
                corner = 11.dp,
            )
            "ai" in lower -> MiniBadge(
                tint = semantic.blue,
                background = semantic.blueSoft,
                label = "AI",
                size = 31.dp,
                corner = 11.dp,
            )
            else -> MiniBadge(
                tint = tint,
                background = background,
                icon = Icons.Rounded.Public,
                size = 31.dp,
                corner = 11.dp,
            )
        }
        Text(
            rule.name,
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            target,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = semantic.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MorandiSwitch(
            checked = rule.enabled,
            onCheckedChange = onToggle,
            enabled = enabled,
        )
    }
}

@Composable
private fun EditCustomRuleTargetDialog(
    snapshot: UiSnapshot,
    rule: CustomRouteRule,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (CustomRouteRule) -> Unit,
) {
    var selectedNodeId by remember(rule.id, rule.targetProfileId) {
        mutableStateOf(rule.targetProfileId)
    }
    UnifiedDialog(
        title = "编辑自定义规则",
        onDismissRequest = onDismiss,
        confirmText = "保存",
        onConfirm = {
            onSave(rule.copy(targetProfileId = selectedNodeId))
        },
    ) {
        Text(rule.name, style = MaterialTheme.typography.titleMedium)
        Text(
            sourceHost(rule.sourceUrl),
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            style = MaterialTheme.typography.labelSmall,
            color = AppSemanticColors.subtle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        TargetNodePicker(
            snapshot = snapshot,
            selectedNodeId = selectedNodeId,
            onSelect = { selectedNodeId = it },
        )
        TextButton(
            onClick = onDelete,
            modifier = Modifier.padding(top = 6.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        ) {
            Text("删除规则", color = AppSemanticColors.rose)
        }
    }
}

@Composable
private fun AddCustomRuleDialog(
    snapshot: UiSnapshot,
    onDismiss: () -> Unit,
    onAdded: (CustomRouteRule) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    UnifiedDialog(
        title = "添加自定义规则",
        onDismissRequest = onDismiss,
        confirmText = if (loading) "下载中" else "下载并添加",
        confirmEnabled = url.trim().startsWith("https://") && !loading,
        onConfirm = {
            scope.launch {
                loading = true
                error = null
                runCatching {
                    RuleDownloader.download(
                        context = context,
                        name = name,
                        sourceUrl = url,
                        targetProfileId = selectedNodeId,
                    )
                }.onSuccess(onAdded)
                    .onFailure { error = it.message ?: "规则下载失败" }
                loading = false
            }
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("规则名称，例如 Netflix-US") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(9.dp))
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("https://…/rule.srs") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(11.dp))
        Text(
            "目标节点",
            style = MaterialTheme.typography.labelLarge,
            color = AppSemanticColors.muted,
        )
        Spacer(Modifier.height(6.dp))
        TargetNodePicker(
            snapshot = snapshot,
            selectedNodeId = selectedNodeId,
            onSelect = { selectedNodeId = it },
        )
        error?.let {
            Text(
                it,
                modifier = Modifier.padding(top = 9.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.rose,
            )
        }
        if (loading) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(
                    " 正在下载并校验规则",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                )
            }
        }
    }
}

@Composable
private fun TargetNodePicker(
    snapshot: UiSnapshot,
    selectedNodeId: String?,
    onSelect: (String?) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(snapshot.profiles, query) {
        val keyword = query.trim()
        if (keyword.isBlank()) {
            snapshot.profiles
        } else {
            snapshot.profiles.filter { profile ->
                profile.name.contains(keyword, ignoreCase = true) ||
                    profile.host.contains(keyword, ignoreCase = true) ||
                    profile.type.label.contains(keyword, ignoreCase = true)
            }
        }
    }
    Column {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            placeholder = { Text("搜索名称、地区或协议") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 278.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
        ) {
            LazyColumn {
                item(key = "automatic") {
                    TargetAutoRow(
                        selected = selectedNodeId == null,
                        onClick = { onSelect(null) },
                    )
                }
                items(filtered, key = { it.id }) { profile ->
                    Column {
                        CompactDivider()
                        TargetProfileRow(
                            profile = profile,
                            selected = selectedNodeId == profile.id,
                            onClick = { onSelect(profile.id) },
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Column {
                            CompactDivider()
                            Text(
                                "没有匹配的节点",
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppSemanticColors.muted,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetAutoRow(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val semantic = AppSemanticColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) {
                    semantic.sageSoft.copy(alpha = if (LocalIsDarkTheme.current) 0.72f else 0.72f)
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniBadge(
            tint = semantic.sage,
            background = semantic.sageSoft,
            icon = Icons.Rounded.AutoAwesome,
            size = 36.dp,
            corner = 12.dp,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
        ) {
            Text(
                "自动匹配",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "按规则名称和 URL 识别地区节点",
                modifier = Modifier.padding(top = 1.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = semantic.muted,
                letterSpacing = 0.sp,
            )
        }
        TargetCheck(selected)
    }
}

@Composable
private fun TargetProfileRow(
    profile: ProxyProfile,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val semantic = AppSemanticColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) semantic.sageSoft.copy(alpha = 0.58f) else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RegionBadge(
            name = profile.name,
            size = 36.dp,
            corner = 12.dp,
            fontSize = 13.sp,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
        ) {
            Text(
                profile.compactDisplayName(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    append(profile.type.label)
                    profile.latencyMs?.let { append(" · $it ms") }
                },
                modifier = Modifier.padding(top = 1.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = semantic.muted,
                letterSpacing = 0.sp,
                maxLines = 1,
            )
        }
        TargetCheck(selected)
    }
}

@Composable
private fun TargetCheck(selected: Boolean) {
    if (!selected) {
        Spacer(Modifier.size(24.dp))
        return
    }
    val background = if (LocalIsDarkTheme.current) {
        MaterialTheme.colorScheme.primary
    } else {
        Color(0xFF416B58)
    }
    val foreground = if (LocalIsDarkTheme.current) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        Color.White
    }
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(50))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Check,
            contentDescription = "已选择",
            tint = foreground,
            modifier = Modifier.size(15.dp),
        )
    }
}

private fun sourceHost(sourceUrl: String): String = runCatching {
    URI(sourceUrl).host ?: sourceUrl
}.getOrDefault(sourceUrl)

@Composable
private fun RoutingModeCard(mode: RoutingMode, onMode: (RoutingMode) -> Unit) {
    val modes = listOf(
        Triple(RoutingMode.RULES, "规则分流", "智能"),
        Triple(RoutingMode.GLOBAL, "全局代理", "全部代理"),
        Triple(RoutingMode.DIRECT, "直接连接", "不使用代理"),
    )
    val deep = if (LocalIsDarkTheme.current) {
        MaterialTheme.colorScheme.primary
    } else {
        Color(0xFF416B58)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(19.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, AppSemanticColors.line.copy(alpha = 0.85f)),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            modes.forEach { (value, title, _) ->
                val selected = mode == value
                val container by animateColorAsState(
                    if (selected) deep else Color.Transparent,
                    animationSpec = tween(180),
                    label = "routing mode container",
                )
                val textColor by animateColorAsState(
                    if (selected) {
                        if (LocalIsDarkTheme.current) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            Color.White
                        }
                    } else {
                        AppSemanticColors.muted
                    },
                    animationSpec = tween(180),
                    label = "routing mode text",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(container)
                        .clickable { onMode(value) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelLarge,
                        color = textColor,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
