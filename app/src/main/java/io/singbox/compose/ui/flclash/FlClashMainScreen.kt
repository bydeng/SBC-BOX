package io.singbox.compose.ui.flclash

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.R
import io.singbox.compose.core.ServiceController
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.data.NodeSortOrder
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.RuntimeMode
import io.singbox.compose.data.SubscriptionDraft
import io.singbox.compose.data.ThemeMode
import io.singbox.compose.data.TunImplementation
import io.singbox.compose.data.UiSnapshot
import kotlinx.coroutines.launch

data class FlClashCallbacks(
    val onToggleConnection: () -> Unit,
    val onSelectProfile: (String) -> Unit,
    val onDeleteProfile: (String) -> Unit,
    val onLatencies: (Map<String, Int>) -> Unit,
    val onFavorite: (String, Boolean) -> Unit,
    val onNodeSort: (NodeSortOrder) -> Unit,
    val onImport: (List<ProxyProfile>, SubscriptionDraft?) -> Unit,
    val onRoutingMode: (RoutingMode) -> Unit,
    val onRequestLatencyTest: () -> Unit,
    val onUpdateAllSubscriptions: () -> Unit,
    val onUpdateSubscription: (String) -> Unit,
    val onAddCustomRule: (CustomRouteRule) -> Unit,
    val onUpdateCustomRules: (List<CustomRouteRule>) -> Unit,
    val onDeleteCustomRule: (String) -> Unit,
    val onToggleCustomRule: (String, Boolean) -> Unit,
    val onAppProxy: (AppProxyMode, Set<String>) -> Unit,
    val onConfirmAppListAccess: () -> Unit,
    val onBlockedWifi: (Set<String>) -> Unit,
    val onDnsSettings: (String, String) -> Unit,
    val onRuntimeMode: (RuntimeMode) -> Unit,
    val onTunMode: (TunImplementation) -> Unit,
    val onIpv6: (Boolean) -> Unit,
    val onAllowLan: (Boolean) -> Unit,
    val onProxyPort: (Int) -> Unit,
    val onClearCache: () -> Unit,
    val onCloseAllConnections: () -> Unit,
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
    CONNECTIONS("连接", R.drawable.ic_nav_connections),
    PROFILES("配置", R.drawable.ic_nav_routing),
    SETTINGS("设置", R.drawable.ic_nav_settings),
}

private enum class FlClashDetail {
    NONE,
    RULE_EDITOR,
    IMPORT,
}

@Composable
fun FlClashMainScreen(
    snapshot: UiSnapshot,
    connection: VpnConnectionState,
    callbacks: FlClashCallbacks,
) {
    var tab by rememberSaveable { mutableStateOf(FlClashTab.DASHBOARD) }
    var detail by rememberSaveable { mutableStateOf(FlClashDetail.NONE) }
    var editingRuleId by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun toggleConnectionFromUi() {
        if (connection.status == VpnStatus.CONNECTED ||
            connection.status == VpnStatus.CONNECTING
        ) {
            ServiceController.stop(context)
        } else if (snapshot.selectedProfile == null) {
            scope.launch {
                snackbar.showSnackbar("请先导入并选择一个节点")
            }
            tab = FlClashTab.PROXIES
        } else {
            callbacks.onToggleConnection()
        }
    }
    BackHandler(
        enabled = detail == FlClashDetail.IMPORT ||
            (detail == FlClashDetail.NONE && tab != FlClashTab.DASHBOARD),
    ) {
        if (detail != FlClashDetail.NONE) {
            detail = FlClashDetail.NONE
            editingRuleId = null
        } else {
            tab = FlClashTab.DASHBOARD
        }
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (detail == FlClashDetail.NONE) {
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
            }
        },
        floatingActionButton = {
            if (detail == FlClashDetail.NONE && tab == FlClashTab.DASHBOARD) {
                FlClashConnectButton(
                    status = connection.status,
                    onClick = ::toggleConnectionFromUi,
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (detail) {
                FlClashDetail.RULE_EDITOR -> {
                    val existing = editingRuleId?.let { id ->
                        snapshot.customRules.firstOrNull { it.id == id }
                    }
                    FlClashRuleEditorPage(
                        snapshot = snapshot,
                        existing = existing,
                        onBack = {
                            detail = FlClashDetail.NONE
                            editingRuleId = null
                        },
                        onSaved = { rule ->
                            if (existing == null) {
                                callbacks.onAddCustomRule(rule)
                            } else {
                                callbacks.onUpdateCustomRules(listOf(rule))
                            }
                            detail = FlClashDetail.NONE
                            editingRuleId = null
                        },
                        onDelete = existing?.let { rule ->
                            {
                                callbacks.onDeleteCustomRule(rule.id)
                                detail = FlClashDetail.NONE
                                editingRuleId = null
                            }
                        },
                    )
                }
                FlClashDetail.IMPORT -> FlClashImportDialog(
                    onDismiss = { detail = FlClashDetail.NONE },
                    onImport = { profiles, subscription ->
                        callbacks.onImport(profiles, subscription)
                        detail = FlClashDetail.NONE
                    },
                )
                FlClashDetail.NONE -> when (tab) {
                    FlClashTab.DASHBOARD -> FlClashDashboard(
                        snapshot = snapshot,
                        connection = connection,
                        callbacks = callbacks,
                        onOpenConnections = { tab = FlClashTab.CONNECTIONS },
                        onOpenProxies = { tab = FlClashTab.PROXIES },
                    )
                    FlClashTab.PROXIES -> FlClashProxiesScreen(
                        snapshot = snapshot,
                        callbacks = callbacks,
                        onImport = { detail = FlClashDetail.IMPORT },
                    )
                    FlClashTab.CONNECTIONS -> FlClashConnectionsScreen(
                        connection = connection,
                        customRules = snapshot.customRules,
                        onDisconnectAll = callbacks.onCloseAllConnections,
                    )
                    FlClashTab.PROFILES -> FlClashProfilesScreen(
                        snapshot = snapshot,
                        callbacks = callbacks,
                        onOpenRuleEditor = { ruleId ->
                            editingRuleId = ruleId
                            detail = FlClashDetail.RULE_EDITOR
                        },
                        onOpenImport = { detail = FlClashDetail.IMPORT },
                        onOpenConnections = { tab = FlClashTab.CONNECTIONS },
                    )
                    FlClashTab.SETTINGS -> FlClashSettingsScreen(snapshot, callbacks)
                }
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
        elevation = FloatingActionButtonDefaults.elevation(2.dp),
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
