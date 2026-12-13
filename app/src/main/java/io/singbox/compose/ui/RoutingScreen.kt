package io.singbox.compose.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.data.RouteTargetResolver
import io.singbox.compose.data.RuleDownloader
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.RoutingSettings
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
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        BrandHeader(
            title = "分流规则",
            eyebrow = "SMART ROUTING",
        )
        Spacer(Modifier.height(18.dp))
        RoutingModeCard(routing.mode, onMode)
        Spacer(Modifier.height(15.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeading("默认规则", AppSemanticColors.blue)
            StatusPill("默认全开", AppSemanticColors.sage)
        }
        Spacer(Modifier.height(9.dp))
        SectionCard {
            RuleRow(
                title = "局域网与本地域名",
                subtitle = "私有 IP、.local/.lan 等本地域名 · 直连",
                icon = Icons.Rounded.Wifi,
                color = AppSemanticColors.sage,
                checked = routing.bypassLan,
                enabled = true,
                onCheckedChange = onBypassLan,
            )
            RuleDivider()
            RuleRow(
                title = "阻止 QUIC",
                subtitle = "UDP 443 · 避免应用绕过代理",
                icon = Icons.Rounded.Block,
                color = AppSemanticColors.rose,
                checked = routing.blockQuic,
                enabled = routing.mode == RoutingMode.RULES,
                onCheckedChange = onBlockQuic,
            )
            RuleDivider()
            RuleRow(
                title = "屏蔽广告与跟踪",
                subtitle = "geosite:category-ads-all · 匹配即阻止",
                icon = Icons.Rounded.Public,
                color = AppSemanticColors.rose,
                checked = routing.blockAds,
                enabled = routing.mode == RoutingMode.RULES,
                onCheckedChange = onBlockAds,
            )
            RuleDivider()
            RuleRow(
                title = "Google Play 商店",
                subtitle = "Google API、Play 下载与 GVT CDN · 当前节点",
                icon = Icons.Rounded.Storefront,
                color = AppSemanticColors.blue,
                checked = routing.googlePlay,
                enabled = routing.mode == RoutingMode.RULES,
                onCheckedChange = onGooglePlay,
            )
            RuleDivider()
            RuleRow(
                title = "中国域名直连",
                subtitle = "geosite:cn · 不经过代理",
                icon = Icons.Rounded.Language,
                color = AppSemanticColors.blue,
                checked = routing.chinaDomains,
                enabled = routing.mode == RoutingMode.RULES,
                onCheckedChange = onChinaDomains,
            )
            RuleDivider()
            RuleRow(
                title = "中国 IP 直连",
                subtitle = "geoip:cn · 降低本地访问延迟",
                icon = Icons.Rounded.AccountTree,
                color = AppSemanticColors.sand,
                checked = routing.chinaIp,
                enabled = routing.mode == RoutingMode.RULES,
                onCheckedChange = onChinaIp,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "局域网与本地域名规则在全局模式下也优先直连。默认规则集引用 MetaCubeX meta-rules-dat，随 APP 离线初始化，并每 7 天尝试更新。",
            modifier = Modifier.padding(horizontal = 5.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.subtle,
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeading("自定义规则", AppSemanticColors.sage)
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        if (updatingRules) return@TextButton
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
                                    firstError.takeIf { it.isNotBlank() }?.let { "：$it" }.orEmpty()
                                }"
                            }
                            updatingRules = false
                        }
                    },
                    enabled = snapshot.customRules.isNotEmpty() && !updatingRules,
                ) {
                    if (updatingRules) {
                        CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                    } else {
                        Text("更新规则")
                    }
                }
                FilledTonalButton(onClick = { showAddRule = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" 添加规则")
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        if (updateMessage.isNotBlank()) {
            Text(
                updateMessage,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = if (updateSucceeded) AppSemanticColors.sage else AppSemanticColors.rose,
            )
            Spacer(Modifier.height(6.dp))
        }
        if (snapshot.customRules.isEmpty()) {
            SectionCard {
                Text(
                    "输入 sing-box .srs 或 source JSON 的 URL，下载后可将匹配流量交给指定节点或自动匹配地区节点。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                snapshot.customRules.forEach { rule ->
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
                        onDelete = { onDeleteCustomRule(rule.id) },
                    )
                }
            }
        }
        if (routing.mode != RoutingMode.RULES) {
            Spacer(Modifier.height(8.dp))
            Text(
                "自定义规则仅在“规则分流”模式下生效。",
                modifier = Modifier.padding(horizontal = 5.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.sand,
            )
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
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.55f)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppSemanticColors.sageSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Public,
                    contentDescription = null,
                    tint = AppSemanticColors.sage,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f).padding(start = 11.dp),
            ) {
                Text(
                    rule.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${if (rule.format == io.singbox.compose.data.RuleSetFormat.BINARY) "SRS" else "JSON"} · $target",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                    maxLines = 1,
                )
                Text(
                    sourceHost(rule.sourceUrl),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppSemanticColors.subtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MorandiSwitch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
                enabled = enabled,
            )
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "删除规则",
                    tint = AppSemanticColors.rose,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun EditCustomRuleTargetDialog(
    snapshot: UiSnapshot,
    rule: CustomRouteRule,
    onDismiss: () -> Unit,
    onSave: (CustomRouteRule) -> Unit,
) {
    var selectedNodeId by remember(rule.id, rule.targetProfileId) {
        mutableStateOf(rule.targetProfileId)
    }
    UnifiedDialog(
        title = "更换目标节点",
        onDismissRequest = onDismiss,
        confirmText = "保存",
        onConfirm = {
            onSave(rule.copy(targetProfileId = selectedNodeId))
        },
    ) {
        Text(
            rule.name,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            sourceHost(rule.sourceUrl),
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            style = MaterialTheme.typography.labelSmall,
            color = AppSemanticColors.subtle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 310.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            LazyColumn {
                item(key = "automatic") {
                    TargetNodeRow(
                        title = "自动匹配",
                        subtitle = "按规则名称和 URL 选择地区节点",
                        selected = selectedNodeId == null,
                        onClick = { selectedNodeId = null },
                    )
                }
                items(snapshot.profiles, key = { it.id }) { profile ->
                    TargetNodeRow(
                        title = profile.name,
                        subtitle = "${profile.type.label} · ${profile.host}",
                        selected = selectedNodeId == profile.id,
                        onClick = { selectedNodeId = profile.id },
                    )
                }
            }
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
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 240.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            LazyColumn {
                item(key = "automatic") {
                    TargetNodeRow(
                        title = "自动匹配",
                        subtitle = "按规则名称和 URL 识别地区",
                        selected = selectedNodeId == null,
                        onClick = { selectedNodeId = null },
                    )
                }
                items(snapshot.profiles, key = { it.id }) { profile ->
                    TargetNodeRow(
                        title = profile.name,
                        subtitle = "${profile.type.label} · ${profile.host}",
                        selected = selectedNodeId == profile.id,
                        onClick = { selectedNodeId = profile.id },
                    )
                }
            }
        }
        Text(
            "自动匹配会从规则名称和 URL 中识别 HK、US、JP、TW、SG 等地区，并选择对应节点；无法识别时使用主节点。",
            modifier = Modifier.padding(top = 7.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.subtle,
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
private fun TargetNodeRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            modes.forEach { (value, title, subtitle) ->
                val selected = mode == value
                val container by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    label = "routing mode color",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(container)
                        .clickable { onMode(value) }
                        .padding(vertical = 11.dp, horizontal = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        } else {
                            AppSemanticColors.subtle
                        },
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.48f)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 11.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.muted,
                maxLines = 1,
            )
        }
        MorandiSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun RuleDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AppSemanticColors.line.copy(alpha = 0.7f)),
    )
}
