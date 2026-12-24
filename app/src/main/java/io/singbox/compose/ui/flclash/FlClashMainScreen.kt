package io.singbox.compose.ui.flclash

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.R
import io.singbox.compose.core.ServiceController
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.ui.AppUiActions
import kotlinx.coroutines.launch

typealias FlClashCallbacks = AppUiActions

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
    actions: AppUiActions,
    uiStyleMode: UiStyleMode = UiStyleMode.FLCLASH,
) {
    val auroraStyle = LocalAuroraStyle.current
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
            actions.onStartConnection()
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .auroraBackground(auroraStyle),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = if (auroraStyle != null) {
                Color.Transparent
            } else {
                MaterialTheme.colorScheme.background
            },
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (detail == FlClashDetail.NONE) {
                    if (auroraStyle != null) {
                        AuroraBottomBar(
                            selected = tab,
                            onSelect = { tab = it },
                            style = auroraStyle,
                        )
                    } else {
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
                }
            },
            floatingActionButton = {
                if (auroraStyle == null &&
                    detail == FlClashDetail.NONE &&
                    tab == FlClashTab.DASHBOARD
                ) {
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
                                actions.onAddCustomRule(rule)
                            } else {
                                actions.onUpdateCustomRules(listOf(rule))
                            }
                            detail = FlClashDetail.NONE
                            editingRuleId = null
                        },
                        onDelete = existing?.let { rule ->
                            {
                                actions.onDeleteCustomRule(rule.id)
                                detail = FlClashDetail.NONE
                                editingRuleId = null
                            }
                        },
                    )
                }
                FlClashDetail.IMPORT -> FlClashImportDialog(
                    onDismiss = { detail = FlClashDetail.NONE },
                    onImport = { profiles, subscription ->
                        actions.onImport(profiles, subscription)
                        detail = FlClashDetail.NONE
                    },
                )
                FlClashDetail.NONE -> when (tab) {
                    FlClashTab.DASHBOARD -> FlClashDashboard(
                        snapshot = snapshot,
                        connection = connection,
                        callbacks = actions,
                        onOpenProxies = { tab = FlClashTab.PROXIES },
                        onToggleConnection = ::toggleConnectionFromUi,
                    )
                    FlClashTab.PROXIES -> FlClashProxiesScreen(
                        snapshot = snapshot,
                        callbacks = actions,
                        onImport = { detail = FlClashDetail.IMPORT },
                    )
                    FlClashTab.CONNECTIONS -> FlClashConnectionsScreen(
                        connection = connection,
                        customRules = snapshot.customRules,
                        onDisconnectAll = actions.onCloseAllConnections,
                    )
                    FlClashTab.PROFILES -> FlClashProfilesScreen(
                        snapshot = snapshot,
                        callbacks = actions,
                        onOpenRuleEditor = { ruleId ->
                            editingRuleId = ruleId
                            detail = FlClashDetail.RULE_EDITOR
                        },
                        onOpenImport = { detail = FlClashDetail.IMPORT },
                    )
                    FlClashTab.SETTINGS -> FlClashSettingsScreen(
                        snapshot = snapshot,
                        callbacks = actions,
                        uiStyleMode = uiStyleMode,
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun AuroraBottomBar(
    selected: FlClashTab,
    onSelect: (FlClashTab) -> Unit,
    style: AuroraStyleColors,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp, top = 4.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(listOf(style.cardBorderStart, style.cardBorderEnd)),
        ),
        shadowElevation = 10.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlClashTab.entries.forEach { item ->
                val active = item == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .then(
                            if (active) {
                                Modifier.background(
                                    Brush.linearGradient(
                                        listOf(style.navActiveStart, style.navActiveEnd),
                                    ),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelect(item) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        painterResource(item.iconRes),
                        contentDescription = item.label,
                        tint = if (active) {
                            style.accentStart
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.label,
                        fontSize = 9.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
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
