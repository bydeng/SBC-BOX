package io.singbox.compose.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.TextStyle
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
import io.singbox.compose.data.RoutingSettings
import io.singbox.compose.data.ThemeStyle
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.ui.transit.TransitRoutingBody
import kotlinx.coroutines.launch

private data class RuleEditorRequest(
    val existing: CustomRouteRule?,
)

private data class RuleVisualStyle(
    val background: Color,
    val tint: Color,
    val iconRes: Int? = null,
    val label: String? = null,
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
    onIpv6: (Boolean) -> Unit = {},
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
    val handmade = LocalThemeStyle.current == ThemeStyle.HANDMADE
    val modeLabel = when (routing.mode) {
        RoutingMode.RULES -> "规则模式"
        RoutingMode.GLOBAL -> "全局模式"
        RoutingMode.DIRECT -> "直连模式"
    }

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
            val outcome = RuleDownloader.updateEach(context, rules) { index, _ ->
                updateMessage = "正在更新 ${index + 1}/${rules.size}"
            }
            if (outcome.updatedRules.isNotEmpty()) onUpdateCustomRules(outcome.updatedRules)
            updateSucceeded = outcome.failedCount == 0
            updateMessage = if (outcome.failedCount == 0) {
                "已更新 ${outcome.updatedRules.size} 条规则"
            } else {
                "成功 ${outcome.updatedRules.size} 条，失败 ${outcome.failedCount} 条${
                    outcome.firstError.takeIf(String::isNotBlank)?.let { "：$it" }.orEmpty()
                }"
            }
            updatingRules = false
        }
    }

    if (LocalThemeStyle.current == ThemeStyle.TRANSIT) {
        TransitRoutingBody(
            snapshot = snapshot,
            updatingRules = updatingRules,
            updateMessage = updateMessage,
            updateSucceeded = updateSucceeded,
            onMode = onMode,
            onBypassLan = onBypassLan,
            onBlockQuic = onBlockQuic,
            onBlockAds = onBlockAds,
            onGooglePlay = onGooglePlay,
            onChinaDomains = onChinaDomains,
            onChinaIp = onChinaIp,
            onUpdateRules = ::updateAllRules,
            onAddCustomRule = { editorRequest = RuleEditorRequest(null) },
            onEditCustomRule = { editorRequest = RuleEditorRequest(it) },
            onToggleCustomRule = onToggleCustomRule,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppDimens.ScreenHorizontal)
            .padding(bottom = 26.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        ScreenHeader(
            title = "分流",
            subtitle = if (handmade) {
                "$modeLabel · ${4 + snapshot.customRules.size} 组规则集"
            } else {
                "规则分流与策略开关"
            },
            actions = {
                if (handmade) {
                    HeaderIconButton(
                        onClick = ::updateAllRules,
                        iconRes = R.drawable.ic_sync,
                        contentDescription = "更新规则",
                        enabled = !updatingRules,
                    )
                } else {
                    HeaderCapsuleButton(
                        text = "更新规则",
                        onClick = ::updateAllRules,
                        enabled = !updatingRules,
                        iconRes = R.drawable.ic_sync,
                    )
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        RoutingModeCard(routing.mode, onMode)
        if (handmade) {
            HandmadeRoutingBody(
                snapshot = snapshot,
                routing = routing,
                updateMessage = updateMessage,
                updatingRules = updatingRules,
                updateSucceeded = updateSucceeded,
                onMode = onMode,
                onBypassLan = onBypassLan,
                onBlockQuic = onBlockQuic,
                onBlockAds = onBlockAds,
                onGooglePlay = onGooglePlay,
                onChinaDomains = onChinaDomains,
                onChinaIp = onChinaIp,
                onIpv6 = onIpv6,
                onAddCustomRule = { editorRequest = RuleEditorRequest(null) },
                onEditCustomRule = { editorRequest = RuleEditorRequest(it) },
                onToggleCustomRule = onToggleCustomRule,
            )
            return@Column
        }
        val enabledCount = listOf(
            routing.bypassLan,
            routing.blockQuic,
            routing.blockAds,
            routing.googlePlay,
            routing.chinaDomains,
            routing.chinaIp,
        ).count { it }
        Spacer(Modifier.height(11.dp))
        SectionLabel(
            "默认策略",
            modifier = Modifier.padding(horizontal = 4.dp),
            trailing = {
                SectionChip("$enabledCount 项开启")
            },
        )
        Spacer(Modifier.height(6.dp))
        GroupedCard {
            CompactSettingRow(
                iconRes = R.drawable.ic_wifi,
                iconTint = AppTone.OK.foreground(),
                iconBackground = AppTone.OK.background(),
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
                iconTint = AppTone.ROSE.foreground(),
                iconBackground = AppTone.ROSE.background(),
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
                iconTint = AppTone.ROSE.foreground(),
                iconBackground = AppTone.ROSE.background(),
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
                iconTint = AppTone.SKY.foreground(),
                iconBackground = AppTone.SKY.background(),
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
                iconTint = AppTone.SAND.foreground(),
                iconBackground = AppTone.SAND.background(),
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
                iconRes = R.drawable.ic_globe,
                iconTint = AppTone.SAND.foreground(),
                iconBackground = AppTone.SAND.background(),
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
        Spacer(Modifier.height(11.dp))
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
        Spacer(Modifier.height(6.dp))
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
            GroupedCard {
                snapshot.customRules.forEachIndexed { index, rule ->
                    if (index > 0) CompactDivider()
                    CustomRuleCard(
                        rule = rule,
                        target = RouteTargetResolver.targetLabel(
                            rule,
                            snapshot.profiles,
                            snapshot.selectedProfile,
                        ).withoutNodeFlagEmoji(),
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
    val lower = "${rule.id} ${rule.name}".lowercase()
    val style = ruleVisualStyle(lower, semantic)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(47.dp)
            .alpha(if (rule.enabled && enabled) 1f else 0.55f)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniBadge(
            tint = style.tint,
            background = style.background,
            iconRes = style.iconRes,
            label = style.label,
            size = 30.dp,
            corner = 10.dp,
        )
        Text(
            rule.name,
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp, end = 6.dp),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                letterSpacing = (-0.1).sp,
            ),
            color = semantic.ink,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        RuleNodeCapsule(text = target)
        Spacer(Modifier.size(8.dp))
        MorandiSwitch(
            checked = rule.enabled,
            onCheckedChange = onToggle,
            enabled = enabled,
        )
    }
}

@Composable
private fun RuleNodeCapsule(text: String) {
    Text(
        text = text,
        modifier = Modifier.widthIn(max = 104.dp),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.sp,
        ),
        color = AppSemanticColors.muted,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun ruleVisualStyle(
    key: String,
    semantic: SemanticColors,
): RuleVisualStyle {
    val isAiCategory =
        Regex("(^|[^a-z0-9])ai([^a-z0-9]|$)").containsMatchIn(key)
    return when {
        "bilibili" in key || "哔哩哔哩" in key -> RuleVisualStyle(
            semantic.skySoft,
            semantic.skyInk,
            R.drawable.ic_play,
        )
        "youtube" in key -> RuleVisualStyle(
            semantic.roseSoft,
            semantic.roseInk,
            R.drawable.ic_play,
        )
        "telegram" in key -> RuleVisualStyle(
            semantic.skySoft,
            semantic.skyInk,
            R.drawable.ic_service_telegram,
        )
        "google" in key -> RuleVisualStyle(
            semantic.sandSoft,
            semantic.sandInk,
            R.drawable.ic_service_google,
        )
        "github" in key -> RuleVisualStyle(
            semantic.surface2,
            semantic.muted,
            R.drawable.ic_service_github,
        )
        "onedrive" in key -> RuleVisualStyle(
            semantic.skySoft,
            semantic.skyInk,
            R.drawable.ic_service_onedrive,
        )
        "microsoft" in key || "微软" in key -> RuleVisualStyle(
            semantic.okSoft,
            semantic.ok,
            R.drawable.ic_service_microsoft,
        )
        "apple" in key || "苹果" in key -> RuleVisualStyle(
            semantic.roseSoft,
            semantic.roseInk,
            R.drawable.ic_service_apple,
        )
        "steam" in key -> RuleVisualStyle(
            semantic.skySoft,
            semantic.skyInk,
            R.drawable.ic_service_steam,
        )
        isAiCategory -> RuleVisualStyle(
            semantic.skySoft,
            semantic.onAccentSoft,
            label = "AI",
        )
        else -> RuleVisualStyle(
            semantic.skySoft,
            semantic.skyInk,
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
                RouteTargetResolver.isDirectTarget(targetId) ||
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
            .padding(horizontal = AppDimens.ScreenHorizontal)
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
            shape = RoundedCornerShape(AppDimens.CardCorner),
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
            shape = RoundedCornerShape(AppDimens.CardCorner),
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
                    "目标节点可选择直连、跟随主节点，也可以固定到具体节点。",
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
            verticalArrangement = Arrangement.spacedBy(AppDimens.ListSpacing),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            item(key = "direct") {
                TargetOptionRow(
                    title = "直连",
                    subtitle = "不经过代理，直接访问目标",
                    iconRes = R.drawable.ic_globe,
                    tint = AppSemanticColors.sand,
                    background = AppSemanticColors.sandSoft,
                    selected = RouteTargetResolver.isDirectTarget(selectedNodeId),
                    onClick = { onSelect(RouteTargetResolver.DIRECT_TARGET) },
                )
            }
            item(key = "automatic") {
                TargetOptionRow(
                    title = "跟随主节点",
                    subtitle = "随软件当前默认节点自动切换",
                    iconRes = R.drawable.ic_nav_nodes,
                    tint = AppSemanticColors.sage,
                    background = AppSemanticColors.sageSoft,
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
                        shape = RoundedCornerShape(AppDimens.CardCorner),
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
private fun TargetOptionRow(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    tint: Color,
    background: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val selectedBorder = semantic.sage
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            AppDimens.BorderWidth,
            if (selected) selectedBorder else semantic.cardBorder(dark),
        ),
        shadowElevation = AppDimens.CardElevation,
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
                tint = tint,
                background = background,
                iconRes = iconRes,
                size = 31.dp,
                corner = 10.dp,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = AppTextSizes.ItemTitle,
                        lineHeight = AppTextSizes.ItemTitleLine,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    modifier = Modifier.padding(top = 1.dp),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = AppTextSizes.ItemMeta,
                        lineHeight = AppTextSizes.ItemMetaLine,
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
    val selectedBorder = semantic.sage
    val latency = profile.latencyMs
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            AppDimens.BorderWidth,
            if (selected) selectedBorder else semantic.cardBorder(dark),
        ),
        shadowElevation = AppDimens.CardElevation,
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
                        fontSize = AppTextSizes.ItemTitle,
                        lineHeight = AppTextSizes.ItemTitleLine,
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
                        fontSize = AppTextSizes.ItemMeta,
                        lineHeight = AppTextSizes.ItemMetaLine,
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
    val background = AppSemanticColors.accentStrong
    val foreground = AppSemanticColors.onAccentStrong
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
    val handmade = LocalThemeStyle.current == ThemeStyle.HANDMADE
    SegmentedTabs(
        options = listOf(
            SegmentOption(RoutingMode.RULES, if (handmade) "规则" else "规则分流"),
            SegmentOption(RoutingMode.GLOBAL, if (handmade) "全局" else "全局代理"),
            SegmentOption(RoutingMode.DIRECT, if (handmade) "直连" else "直接连接"),
        ),
        selected = mode,
        onSelect = onMode,
        height = if (handmade) 42.dp else 38.dp,
        corner = if (handmade) 14.dp else 13.dp,
    )
}

@Composable
private fun HandmadeRoutingBody(
    snapshot: UiSnapshot,
    routing: RoutingSettings,
    updateMessage: String,
    updatingRules: Boolean,
    updateSucceeded: Boolean,
    onMode: (RoutingMode) -> Unit,
    onBypassLan: (Boolean) -> Unit,
    onBlockQuic: (Boolean) -> Unit,
    onBlockAds: (Boolean) -> Unit,
    onGooglePlay: (Boolean) -> Unit,
    onChinaDomains: (Boolean) -> Unit,
    onChinaIp: (Boolean) -> Unit,
    onIpv6: (Boolean) -> Unit,
    onAddCustomRule: () -> Unit,
    onEditCustomRule: (CustomRouteRule) -> Unit,
    onToggleCustomRule: (String, Boolean) -> Unit,
) {
    val semantic = AppSemanticColors
    val rulesActive = routing.mode == RoutingMode.RULES
    val ipv6Blocked = !snapshot.settings.ipv6Enabled
    val switchCount = listOf(routing.blockAds, routing.bypassLan, ipv6Blocked, routing.blockQuic)
        .count { it }
    Spacer(Modifier.height(12.dp))
    SectionLabel(
        "规则开关",
        modifier = Modifier.padding(horizontal = 4.dp),
        trailing = {
            SectionChip("已开 $switchCount")
        },
    )
    Spacer(Modifier.height(6.dp))
    GroupedCard {
        CompactSettingRow(
            iconRes = R.drawable.ic_ads,
            iconTint = AppTone.ROSE.foreground(),
            iconBackground = AppTone.ROSE.background(),
            title = "广告拦截",
            trailing = {
                MorandiSwitch(
                    checked = routing.blockAds,
                    onCheckedChange = onBlockAds,
                    enabled = rulesActive,
                )
            },
        )
        CompactDivider()
        CompactSettingRow(
            iconRes = R.drawable.ic_wifi,
            iconTint = AppTone.OK.foreground(),
            iconBackground = AppTone.OK.background(),
            title = "局域网直连",
            trailing = {
                MorandiSwitch(
                    checked = routing.bypassLan,
                    onCheckedChange = onBypassLan,
                )
            },
        )
        CompactDivider()
        CompactSettingRow(
            iconRes = R.drawable.ic_ip,
            iconTint = AppTone.SKY.foreground(),
            iconBackground = AppTone.SKY.background(),
            title = "IPv6 拦截",
            trailing = {
                MorandiSwitch(
                    checked = ipv6Blocked,
                    onCheckedChange = { onIpv6(!it) },
                )
            },
        )
        CompactDivider()
        CompactSettingRow(
            iconRes = R.drawable.ic_play,
            iconTint = AppTone.SKY.foreground(),
            iconBackground = AppTone.SKY.background(),
            title = "YouTube QUIC 拦截",
            trailing = {
                MorandiSwitch(
                    checked = routing.blockQuic,
                    onCheckedChange = onBlockQuic,
                    enabled = rulesActive,
                )
            },
        )
    }
    Spacer(Modifier.height(12.dp))
    SectionLabel(
        "规则集",
        modifier = Modifier.padding(horizontal = 4.dp),
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "管理",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                    ),
                    color = semantic.link,
                )
                Spacer(Modifier.size(2.dp))
                Icon(
                    painterResource(R.drawable.ic_arrow_right),
                    contentDescription = null,
                    tint = semantic.link,
                    modifier = Modifier.size(11.dp),
                )
            }
        },
    )
    Spacer(Modifier.height(6.dp))
    GroupedCard {
        HandmadeRuleSetRow(
            code = "CN",
            title = "国内域名 · cn-domain",
            action = "直连",
            enabled = routing.chinaDomains,
            clickable = rulesActive,
            tone = AppTone.SKY,
            onClick = { onChinaDomains(!routing.chinaDomains) },
        )
        CompactDivider()
        HandmadeRuleSetRow(
            code = "IP",
            title = "国内 IP · cn-ip",
            action = "直连",
            enabled = routing.chinaIp,
            clickable = rulesActive,
            tone = AppTone.SKY,
            onClick = { onChinaIp(!routing.chinaIp) },
        )
        CompactDivider()
        HandmadeRuleSetRow(
            code = "AD",
            title = "广告拦截 · ads",
            action = "拒绝",
            enabled = routing.blockAds,
            clickable = rulesActive,
            tone = AppTone.ROSE,
            onClick = { onBlockAds(!routing.blockAds) },
        )
        CompactDivider()
        HandmadeRuleSetRow(
            code = "GP",
            title = "Google Play · google-play",
            action = "代理",
            enabled = routing.googlePlay,
            clickable = rulesActive,
            tone = AppTone.OK,
            onClick = { onGooglePlay(!routing.googlePlay) },
        )
    }
    Spacer(Modifier.height(8.dp))
    val addShape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(addShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, semantic.line, addShape)
            .clickable(onClick = onAddCustomRule)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_add),
            contentDescription = null,
            tint = semantic.accentStrong,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.size(6.dp))
        Text(
            "自定义规则集",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = semantic.ink,
        )
    }
    if (updateMessage.isNotBlank()) {
        Text(
            updateMessage,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            color = if (updatingRules || updateSucceeded) semantic.muted else semantic.rose,
        )
    }
    if (!rulesActive && snapshot.customRules.isNotEmpty()) {
        Text(
            "自定义规则仅在“规则分流”模式下生效",
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            color = semantic.sand,
        )
    }
    if (snapshot.customRules.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        GroupedCard {
            snapshot.customRules.forEachIndexed { index, rule ->
                if (index > 0) CompactDivider()
                CustomRuleCard(
                    rule = rule,
                    target = RouteTargetResolver.targetLabel(
                        rule,
                        snapshot.profiles,
                        snapshot.selectedProfile,
                    ).withoutNodeFlagEmoji(),
                    enabled = rulesActive,
                    onClick = { onEditCustomRule(rule) },
                    onToggle = { onToggleCustomRule(rule.id, it) },
                )
            }
        }
    }
}

@Composable
private fun HandmadeRuleSetRow(
    code: String,
    title: String,
    action: String,
    enabled: Boolean,
    clickable: Boolean,
    tone: AppTone,
    onClick: () -> Unit,
) {
    val semantic = AppSemanticColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(enabled = clickable, onClick = onClick)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tone.background()),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                code,
                style = TextStyle(
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                ),
                color = tone.foreground(),
            )
        }
        Spacer(Modifier.size(10.dp))
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                fontSize = 13.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = semantic.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "$action · ${if (enabled) "已开启" else "已关闭"}",
            style = TextStyle(
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = semantic.muted,
            maxLines = 1,
        )
    }
}
