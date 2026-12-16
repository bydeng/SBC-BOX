package io.singbox.compose.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.R
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RouteTargetResolver
import io.singbox.compose.data.RuleDownloader
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.UiSnapshot
import kotlinx.coroutines.launch

private data class RuleEditorRequest(
    val existing: CustomRouteRule?,
)

private data class RuleVisualStyle(
    val background: Color,
    val tint: Color,
    val iconRes: Int,
)

private data class TargetNodeGroup(
    val id: String,
    val name: String,
    val iconRes: Int,
    val profiles: List<ProxyProfile>,
)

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
    var editorRequest by remember { mutableStateOf<RuleEditorRequest?>(null) }
    var updatingRules by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf("") }
    var updateSucceeded by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val semantic = AppSemanticColors

    editorRequest?.let { request ->
        CustomRuleEditorPage(
            snapshot = snapshot,
            existing = request.existing,
            onBack = { editorRequest = null },
            onSaved = { rule ->
                if (request.existing == null) {
                    onAddCustomRule(rule)
                } else {
                    onUpdateCustomRules(listOf(rule))
                }
                editorRequest = null
            },
            onDelete = request.existing?.let { rule ->
                {
                    onDeleteCustomRule(rule.id)
                    editorRequest = null
                }
            },
        )
        return
    }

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
            iconRes = R.drawable.ic_page_routing,
            subtitle = "规则与策略",
            actions = {
                HeaderCapsuleButton(
                    text = "更新规则",
                    onClick = ::updateAllRules,
                    enabled = !updatingRules,
                    iconRes = R.drawable.ic_sync,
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
                iconRes = R.drawable.ic_direct,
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
                iconRes = R.drawable.ic_block,
                iconTint = semantic.rose,
                title = "仅拦截 YouTube QUIC",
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
                iconRes = R.drawable.ic_ads,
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
                iconRes = R.drawable.ic_play,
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
                iconRes = R.drawable.ic_globe,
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
                iconRes = R.drawable.ic_ip,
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
                HeaderCapsuleButton(
                    text = "新建",
                    onClick = { editorRequest = RuleEditorRequest(null) },
                    iconRes = R.drawable.ic_add,
                )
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
                    "暂无自定义规则",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 15.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = semantic.subtle,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                snapshot.customRules.forEach { rule ->
                    CustomRuleCard(
                        rule = rule,
                        target = RouteTargetResolver.targetLabel(
                            rule,
                            snapshot.profiles,
                            snapshot.selectedProfile,
                        ),
                        enabled = routing.mode == RoutingMode.RULES,
                        onClick = { editorRequest = RuleEditorRequest(rule) },
                        onToggle = { onToggleCustomRule(rule.id, it) },
                    )
                }
            }
        }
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
    val dark = LocalIsDarkTheme.current
    val lower = "${rule.id} ${rule.name}".lowercase()
    val style = ruleVisualStyle(lower, semantic)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (rule.enabled && enabled) 1f else 0.55f),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            semantic.line.copy(alpha = if (dark) 0.68f else 0.58f),
        ),
        shadowElevation = 2.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniBadge(
                tint = style.tint,
                background = style.background,
                iconRes = style.iconRes,
                size = 32.dp,
                corner = 11.dp,
            )
            Text(
                rule.name,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 9.dp, end = 6.dp),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                ),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            RuleNodeCapsule(
                text = target,
                tint = style.tint,
                background = style.background,
            )
            Spacer(Modifier.size(6.dp))
            MorandiSwitch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun RuleNodeCapsule(
    text: String,
    tint: Color,
    background: Color,
) {
    Surface(
        modifier = Modifier.widthIn(max = 112.dp),
        shape = RoundedCornerShape(50),
        color = background,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.42f)),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .height(25.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(tint),
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.sp,
                ),
                color = tint,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun ruleVisualStyle(
    key: String,
    semantic: SemanticColors,
): RuleVisualStyle {
    val isAiCategory =
        Regex("(^|[^a-z0-9])ai([^a-z0-9]|$)").containsMatchIn(key)
    return when {
        "youtube" in key -> RuleVisualStyle(
            semantic.roseSoft,
            semantic.rose,
            R.drawable.ic_play,
        )
        "telegram" in key -> RuleVisualStyle(
            semantic.blueSoft,
            semantic.blue,
            R.drawable.ic_service_telegram,
        )
        "google" in key -> RuleVisualStyle(
            semantic.sandSoft,
            semantic.sand,
            R.drawable.ic_service_google,
        )
        "github" in key -> RuleVisualStyle(
            semantic.line.copy(alpha = 0.28f),
            semantic.warmGray,
            R.drawable.ic_service_github,
        )
        "onedrive" in key -> RuleVisualStyle(
            semantic.blueSoft,
            semantic.blue,
            R.drawable.ic_service_onedrive,
        )
        "microsoft" in key || "微软" in key -> RuleVisualStyle(
            semantic.sageSoft,
            semantic.sage,
            R.drawable.ic_service_microsoft,
        )
        "apple" in key || "苹果" in key -> RuleVisualStyle(
            semantic.roseSoft,
            semantic.rose,
            R.drawable.ic_service_apple,
        )
        "steam" in key -> RuleVisualStyle(
            semantic.blueSoft,
            semantic.blue,
            R.drawable.ic_service_steam,
        )
        isAiCategory -> RuleVisualStyle(
            semantic.blueSoft,
            semantic.blue,
            R.drawable.ic_rocket,
        )
        else -> RuleVisualStyle(
            semantic.sageSoft,
            semantic.sage,
            R.drawable.ic_rule_default,
        )
    }
}

@Composable
private fun CustomRuleEditorPage(
    snapshot: UiSnapshot,
    existing: CustomRouteRule?,
    onBack: () -> Unit,
    onSaved: (CustomRouteRule) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember(existing?.id) {
        mutableStateOf(existing?.name.orEmpty())
    }
    var sourceUrl by remember(existing?.id) {
        mutableStateOf(existing?.sourceUrl.orEmpty())
    }
    var selectedNodeId by remember(existing?.id) {
        mutableStateOf(
            existing?.targetProfileId?.takeIf { targetId ->
                snapshot.profiles.any { it.id == targetId }
            },
        )
    }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showHelp by remember { mutableStateOf(false) }
    val normalizedName = name.trim()
    val normalizedUrl = sourceUrl.trim()
    val sourceChanged = existing != null && normalizedUrl != existing.sourceUrl.trim()
    val valid = normalizedName.isNotBlank() &&
        normalizedUrl.startsWith("https://", ignoreCase = true) &&
        !loading

    fun save() {
        if (!valid) return
        scope.launch {
            loading = true
            error = null
            runCatching {
                if (existing == null) {
                    RuleDownloader.download(
                        context = context,
                        name = normalizedName,
                        sourceUrl = normalizedUrl,
                        targetProfileId = selectedNodeId,
                    )
                } else {
                    val updated = existing.copy(
                        name = normalizedName,
                        sourceUrl = normalizedUrl,
                        targetProfileId = selectedNodeId,
                    )
                    if (sourceChanged) {
                        RuleDownloader.update(context, updated)
                    } else {
                        updated
                    }
                }
            }.onSuccess(onSaved).onFailure {
                error = it.message ?: "规则保存失败"
            }
            loading = false
        }
    }

    BackHandler {
        if (!loading) onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp),
    ) {
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(42.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SoftIconButton(
                onClick = { if (!loading) onBack() },
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = "返回分流",
            )
            Text(
                if (existing == null) "新建规则" else "编辑规则",
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            HeaderCapsuleButton(
                text = "说明",
                onClick = { showHelp = true },
            )
            if (existing != null && onDelete != null) {
                Spacer(Modifier.size(5.dp))
                HeaderIconButton(
                    onClick = onDelete,
                    iconRes = R.drawable.ic_delete,
                    contentDescription = "删除规则",
                    enabled = !loading,
                    destructive = true,
                )
            }
            Spacer(Modifier.size(5.dp))
            HeaderCapsuleButton(
                text = when {
                    loading -> "正在保存"
                    existing == null -> "下载并添加"
                    sourceChanged -> "保存并更新"
                    else -> "保存修改"
                },
                onClick = ::save,
                enabled = valid,
                primary = true,
            )
        }
        Spacer(Modifier.height(14.dp))
        SectionLabel("规则信息", modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                error = null
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("规则名称") },
            placeholder = { Text("例如 Netflix-US") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(9.dp))
        OutlinedTextField(
            value = sourceUrl,
            onValueChange = {
                sourceUrl = it
                error = null
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("规则地址") },
            placeholder = { Text("https://…/rule.srs") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(13.dp))
        SectionLabel("目标节点", modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(6.dp))
        TargetNodePicker(
            snapshot = snapshot,
            selectedNodeId = selectedNodeId,
            onSelect = { selectedNodeId = it },
        )
        error?.let {
            Text(
                it,
                modifier = Modifier.padding(start = 4.dp, top = 9.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.rose,
            )
        }
    }
    if (showHelp) {
        UnifiedDialog(
            title = "规则编辑说明",
            onDismissRequest = { showHelp = false },
            confirmText = "知道了",
            onConfirm = { showHelp = false },
        ) {
            Text(
                "保存时会下载并校验规则文件；修改规则地址后会重新下载并替换旧规则。" +
                    "目标节点可选择跟随主节点，也可以固定到具体节点。",
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.muted,
            )
        }
    }
}

@Composable
private fun TargetNodePicker(
    snapshot: UiSnapshot,
    selectedNodeId: String?,
    onSelect: (String?) -> Unit,
) {
    val sortedProfiles = remember(snapshot.profiles, snapshot.settings.nodeSortOrder) {
        sortNodeProfiles(snapshot.profiles, snapshot.settings.nodeSortOrder)
    }
    val groups = remember(snapshot.subscriptions, sortedProfiles) {
        buildList {
            val subscriptionIds = snapshot.subscriptions.mapTo(mutableSetOf()) { it.id }
            if (sortedProfiles.isNotEmpty()) {
                add(
                    TargetNodeGroup(
                        id = "__target_all__",
                        name = "全部节点",
                        iconRes = R.drawable.ic_nav_nodes,
                        profiles = sortedProfiles,
                    ),
                )
            }
            snapshot.subscriptions
                .sortedByDescending { it.updatedAt }
                .forEach { subscription ->
                    val profiles = sortedProfiles.filter {
                        it.subscriptionId == subscription.id
                    }
                    if (profiles.isNotEmpty()) {
                        add(
                            TargetNodeGroup(
                                id = subscription.id,
                                name = subscription.name,
                                iconRes = R.drawable.ic_airport,
                                profiles = profiles,
                            ),
                        )
                    }
                }
            val localProfiles = sortedProfiles.filter { profile ->
                profile.subscriptionId == null || profile.subscriptionId !in subscriptionIds
            }
            if (localProfiles.isNotEmpty()) {
                add(
                    TargetNodeGroup(
                        id = "__target_local__",
                        name = "本地节点",
                        iconRes = R.drawable.ic_nav_nodes,
                        profiles = localProfiles,
                    ),
                )
            }
        }
    }
    var selectedGroupId by remember { mutableStateOf("__target_all__") }
    val activeGroup = groups.firstOrNull { it.id == selectedGroupId } ?: groups.firstOrNull()
    val activeProfiles = activeGroup?.profiles.orEmpty()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.forEach { group ->
                SubscriptionChip(
                    iconRes = group.iconRes,
                    text = "${group.name} ${group.profiles.size}",
                    selected = group.id == activeGroup?.id,
                    onClick = { selectedGroupId = group.id },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            item(key = "automatic") {
                TargetAutoRow(
                    selected = selectedNodeId == null,
                    onClick = { onSelect(null) },
                )
            }
            items(
                items = activeProfiles,
                key = { profile -> "target-${profile.id}" },
            ) { profile ->
                TargetProfileRow(
                    profile = profile,
                    selected = selectedNodeId == profile.id,
                    onClick = { onSelect(profile.id) },
                )
            }
            if (activeProfiles.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            AppSemanticColors.line.copy(
                                alpha = if (LocalIsDarkTheme.current) 0.68f else 0.58f,
                            ),
                        ),
                        shadowElevation = 2.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            "还没有可选择的目标节点",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppSemanticColors.muted,
                        )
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
    val dark = LocalIsDarkTheme.current
    val selectedBorder = if (dark) MaterialTheme.colorScheme.primary else semantic.sage
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            semantic.sageSoft.copy(alpha = if (dark) 0.82f else 0.72f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            1.dp,
            if (selected) selectedBorder else semantic.line.copy(alpha = if (dark) 0.68f else 0.58f),
        ),
        shadowElevation = 2.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniBadge(
                tint = semantic.sage,
                background = semantic.sageSoft,
                iconRes = R.drawable.ic_nav_nodes,
                size = 31.dp,
                corner = 10.dp,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
            ) {
                Text(
                    "跟随主节点",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "随软件当前默认节点自动切换",
                    modifier = Modifier.padding(top = 1.dp),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                    ),
                    color = semantic.muted,
                    letterSpacing = 0.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TargetCheck(selected)
        }
    }
}

@Composable
private fun TargetProfileRow(
    profile: ProxyProfile,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val selectedBorder = if (dark) MaterialTheme.colorScheme.primary else semantic.sage
    val latency = profile.latencyMs
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            semantic.sageSoft.copy(alpha = if (dark) 0.82f else 0.72f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            1.dp,
            if (selected) selectedBorder else semantic.line.copy(alpha = if (dark) 0.68f else 0.58f),
        ),
        shadowElevation = 2.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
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
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    profile.type.label,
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
                TargetCheck(true)
                if (latency != null) Spacer(Modifier.size(4.dp))
            }
            if (latency != null) {
                Text(
                    "$latency ms",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                    ),
                    color = latencyColor(latency),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TargetCheck(selected: Boolean) {
    if (!selected) return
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
            .size(17.dp)
            .clip(RoundedCornerShape(50))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_check),
            contentDescription = "已选择",
            tint = foreground,
            modifier = Modifier.size(10.dp),
        )
    }
}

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
