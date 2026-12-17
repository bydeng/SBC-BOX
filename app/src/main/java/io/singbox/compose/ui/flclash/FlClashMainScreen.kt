package io.singbox.compose.ui.flclash

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.R
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.ThemeMode
import io.singbox.compose.data.UiSnapshot

data class FlClashCallbacks(
    val onToggleConnection: () -> Unit,
    val onSelectProfile: (String) -> Unit,
    val onLatencies: (Map<String, Int>) -> Unit,
    val onFavorite: (String, Boolean) -> Unit,
    val onRoutingMode: (RoutingMode) -> Unit,
    val onRequestLatencyTest: () -> Unit,
    val onUpdateAllSubscriptions: () -> Unit,
    val onUpdateSubscription: (String) -> Unit,
    val onToggleCustomRule: (String, Boolean) -> Unit,
    val onTheme: (ThemeMode) -> Unit,
    val onStyleMode: (UiStyleMode) -> Unit,
    val onBypassLan: (Boolean) -> Unit,
    val onBlockQuic: (Boolean) -> Unit,
    val onBlockAds: (Boolean) -> Unit,
    val onGooglePlay: (Boolean) -> Unit,
    val onChinaDomains: (Boolean) -> Unit,
    val onChinaIp: (Boolean) -> Unit,
    val onRestartConnection: () -> Unit,
)

private enum class FlClashTab(
    val label: String,
    @DrawableRes val iconRes: Int,
) {
    DASHBOARD("仪表盘", R.drawable.ic_nav_home),
    PROXIES("代理", R.drawable.ic_nav_nodes),
    PROFILES("配置", R.drawable.ic_nav_routing),
    SETTINGS("设置", R.drawable.ic_nav_settings),
}

@Composable
fun FlClashMainScreen(
    snapshot: UiSnapshot,
    connection: VpnConnectionState,
    callbacks: FlClashCallbacks,
) {
    var tab by rememberSaveable { mutableStateOf(FlClashTab.DASHBOARD) }
    val snackbar = remember { SnackbarHostState() }
    BackHandler(enabled = tab != FlClashTab.DASHBOARD) {
        tab = FlClashTab.DASHBOARD
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 0.dp,
            ) {
                FlClashTab.entries.forEach { item ->
                    val selected = item == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { tab = item },
                        icon = {
                            Icon(
                                painterResource(item.iconRes),
                                contentDescription = item.label,
                            )
                        },
                        label = { Text(item.label, fontSize = 11.sp) },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab == FlClashTab.DASHBOARD) {
                FlClashConnectButton(
                    status = connection.status,
                    onClick = callbacks.onToggleConnection,
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (tab) {
                FlClashTab.DASHBOARD -> FlClashDashboard(snapshot, connection, callbacks)
                FlClashTab.PROXIES -> FlClashProxiesScreen(snapshot, callbacks)
                FlClashTab.PROFILES -> FlClashProfilesScreen(snapshot, callbacks)
                FlClashTab.SETTINGS -> FlClashSettingsScreen(snapshot, callbacks)
            }
        }
    }
}

@Composable
private fun FlClashConnectButton(
    status: VpnStatus,
    onClick: () -> Unit,
) {
    val connected = status == VpnStatus.CONNECTED
    val connecting = status == VpnStatus.CONNECTING
    val container = when {
        connected -> MaterialTheme.colorScheme.primary
        connecting -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val content = when {
        connected -> MaterialTheme.colorScheme.onPrimary
        connecting -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = Modifier.navigationBarsPadding(),
        shape = RoundedCornerShape(FlClashDimens.LargeCorner),
        containerColor = container,
        contentColor = content,
        elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(2.dp),
        icon = {
            Icon(
                painterResource(R.drawable.ic_power),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
        text = {
            Text(
                when (status) {
                    VpnStatus.CONNECTED -> "断开"
                    VpnStatus.CONNECTING -> "连接中"
                    else -> "连接"
                },
                fontWeight = FontWeight.Bold,
            )
        },
    )
}

@Composable
private fun FlClashProfilesScreen(
    snapshot: UiSnapshot,
    callbacks: FlClashCallbacks,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(FlClashDimens.GridSpacing),
    ) {
        item {
            Column {
                Text(
                    "配置与规则",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    "${snapshot.subscriptions.size} 个订阅 · ${snapshot.customRules.count { it.enabled }} 条启用规则",
                    modifier = Modifier.padding(top = 3.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            FlClashSectionCard(
                title = "订阅",
                subtitle = "节点订阅与更新",
                actionText = "全部更新",
                onAction = callbacks.onUpdateAllSubscriptions,
            ) {
                if (snapshot.subscriptions.isEmpty()) {
                    FlClashEmptyText("暂无订阅")
                } else {
                    snapshot.subscriptions.forEach { subscription ->
                        FlClashSettingRow(
                            title = subscription.name,
                            subtitle = "${snapshot.profiles.count { it.subscriptionId == subscription.id }} 个节点",
                            trailing = {
                                FlClashTextPill(
                                    text = "更新",
                                    onClick = { callbacks.onUpdateSubscription(subscription.id) },
                                )
                            },
                        )
                    }
                }
            }
        }
        item {
            FlClashSectionCard(
                title = "自定义规则",
                subtitle = "规则集分流",
            ) {
                if (snapshot.customRules.isEmpty()) {
                    FlClashEmptyText("暂无自定义规则")
                } else {
                    snapshot.customRules.forEach { rule ->
                        FlClashSettingRow(
                            title = rule.name,
                            subtitle = if (rule.enabled) "已启用" else "已停用",
                            modifier = Modifier.alpha(if (rule.enabled) 1f else 0.58f),
                            trailing = {
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = {
                                        callbacks.onToggleCustomRule(rule.id, it)
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlClashSettingsScreen(
    snapshot: UiSnapshot,
    callbacks: FlClashCallbacks,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(FlClashDimens.GridSpacing),
    ) {
        item {
            Column {
                Text(
                    "设置",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    "FlClash 界面 · v1",
                    modifier = Modifier.padding(top = 3.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            FlClashSectionCard(title = "明暗模式", subtitle = "跟随系统或手动指定") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        ThemeMode.SYSTEM to "跟随系统",
                        ThemeMode.LIGHT to "浅色",
                        ThemeMode.DARK to "深色",
                    ).forEach { (mode, label) ->
                        val active = snapshot.settings.themeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(FlClashDimens.PillCorner))
                                .background(
                                    if (active) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                )
                                .clickable { callbacks.onTheme(mode) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
        item {
            FlClashSectionCard(title = "界面风格", subtitle = "两套界面共享同一状态与连接") {
                FlClashSettingRow(
                    title = "FlClash 界面",
                    subtitle = "当前正在使用",
                    trailing = {
                        FlClashTextPill(
                            text = "切换经典界面",
                            filled = true,
                            onClick = { callbacks.onStyleMode(UiStyleMode.CLASSIC) },
                        )
                    },
                )
            }
        }
        item {
            FlClashSectionCard(title = "分流与连接", subtitle = "共用现有 sing-box 配置") {
                FlClashSwitchRow("局域网直连", snapshot.routing.bypassLan, callbacks.onBypassLan)
                FlClashSwitchRow("拦截 YouTube QUIC", snapshot.routing.blockQuic, callbacks.onBlockQuic)
                FlClashSwitchRow("广告拦截", snapshot.routing.blockAds, callbacks.onBlockAds)
                FlClashSwitchRow("Google Play", snapshot.routing.googlePlay, callbacks.onGooglePlay)
                FlClashSwitchRow("国内域名直连", snapshot.routing.chinaDomains, callbacks.onChinaDomains)
                FlClashSwitchRow("国内 IP 直连", snapshot.routing.chinaIp, callbacks.onChinaIp)
            }
        }
        item {
            FlClashTextPill(
                text = "重启当前连接",
                filled = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = callbacks.onRestartConnection,
            )
        }
    }
}

@Composable
private fun FlClashSectionCard(
    title: String,
    subtitle: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FlClashDimens.LargeCorner),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(FlClashDimens.CardPadding)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        subtitle,
                        modifier = Modifier.padding(top = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (actionText != null && onAction != null) {
                    FlClashTextPill(text = actionText, onClick = onAction)
                }
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun FlClashSettingRow(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                modifier = Modifier.padding(top = 1.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

@Composable
private fun FlClashSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    FlClashSettingRow(
        title = title,
        subtitle = if (checked) "已开启" else "已关闭",
        trailing = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        },
    )
}

@Composable
private fun FlClashTextPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(FlClashDimens.PillCorner),
        color = if (filled) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        contentColor = if (filled) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun FlClashEmptyText(text: String) {
    Text(
        text,
        modifier = Modifier.padding(vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun FlClashQuickSwitchPill(
    onSwitch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onSwitch,
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 8.dp),
        shape = RoundedCornerShape(FlClashDimens.PillCorner),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 2.dp,
    ) {
        Text(
            "FlClash",
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}
