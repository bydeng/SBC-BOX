package io.singbox.compose.ui

import androidx.annotation.DrawableRes
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.R
import io.singbox.compose.core.ServiceController
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.core.connectionRouteKey
import io.singbox.compose.data.NetworkInsights
import io.singbox.compose.data.ThemeStyle
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.ui.transit.TransitBottomBar
import io.singbox.compose.ui.transit.TransitTabItem
import kotlinx.coroutines.launch

private enum class AppTab(
    val label: String,
    @DrawableRes val iconRes: Int,
) {
    HOME("首页", R.drawable.ic_nav_home),
    NODES("节点", R.drawable.ic_nav_nodes),
    CONNECTIONS("连接", R.drawable.ic_nav_connections),
    ROUTING("分流", R.drawable.ic_nav_routing),
    SETTINGS("设置", R.drawable.ic_nav_settings),
}

@Composable
fun SingBoxApp(
    snapshot: UiSnapshot,
    connection: VpnConnectionState,
    actions: AppUiActions,
    openNodesRequested: Boolean,
    onOpenNodesHandled: () -> Unit,
) {
    var tab by remember { mutableStateOf(AppTab.HOME) }
    var showUnlock by rememberSaveable { mutableStateOf(false) }
    val tabHistory = remember { mutableStateListOf<AppTab>() }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val semantic = AppSemanticColors
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val washEndPx = with(LocalDensity.current) { 230.dp.toPx() }
    val routeKey = connectionRouteKey(snapshot.selectedLineId, connection)
    val connected = connection.status == VpnStatus.CONNECTED

    LaunchedEffect(connected, routeKey) {
        if (connected) {
            NetworkInsights.refreshExitIp(routeKey)
        } else {
            NetworkInsights.clearExitIp()
        }
    }

    fun navigateTo(target: AppTab) {
        if (target == tab) return
        if (target == AppTab.HOME) {
            tabHistory.clear()
        } else {
            tabHistory.add(tab)
        }
        tab = target
    }

    BackHandler(enabled = showUnlock) {
        showUnlock = false
    }

    BackHandler(enabled = !showUnlock && tab != AppTab.HOME) {
        tab = tabHistory.removeLastOrNull() ?: AppTab.HOME
    }

    LaunchedEffect(openNodesRequested) {
        if (openNodesRequested) {
            navigateTo(AppTab.NODES)
            onOpenNodesHandled()
        }
    }

    val transit = LocalThemeStyle.current == ThemeStyle.TRANSIT
    val pageBackground = if (transit && !showUnlock && tab == AppTab.HOME) {
        semantic.heroStart
    } else {
        colorScheme.background
    }
    val backgroundModifier = if (transit) {
        Modifier.background(pageBackground)
    } else {
        Modifier
            .background(colorScheme.background)
            .background(
                Brush.verticalGradient(
                    colors = listOf(semantic.wash, colorScheme.background),
                    startY = 0f,
                    endY = washEndPx,
                ),
            )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(backgroundModifier),
    ) {
        if (showUnlock) {
            UnlockScreen(
                snapshot = snapshot,
                connection = connection,
                onBack = { showUnlock = false },
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            )
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    Column {
                        RestartConnectionBanner(
                            visible = snapshot.restartRequired &&
                                (connection.status == VpnStatus.CONNECTED ||
                                    connection.status == VpnStatus.CONNECTING),
                            onRestart = actions.onRestartConnection,
                        )
                        BottomBar(
                            selected = tab,
                            onSelect = ::navigateTo,
                        )
                    }
                },
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = padding.calculateBottomPadding())
                        .statusBarsPadding(),
                ) {
                    AnimatedContent(
                        targetState = tab,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            (
                                fadeIn(tween(170)) +
                                    slideInHorizontally(tween(220)) { it / 16 * direction }
                                ) togetherWith (
                                fadeOut(tween(130)) +
                                    slideOutHorizontally(tween(190)) { -it / 16 * direction }
                                )
                        },
                        label = "tab transition",
                    ) { currentTab ->
                        when (currentTab) {
                            AppTab.HOME -> HomeScreen(
                                snapshot = snapshot,
                                connection = connection,
                                onToggleConnection = {
                                    if (connection.status == VpnStatus.CONNECTED ||
                                        connection.status == VpnStatus.CONNECTING
                                    ) {
                                        ServiceController.stop(context)
                                    } else if (snapshot.selectedProfile == null) {
                                        scope.launch {
                                            snackbar.showSnackbar("请先导入并选择一个节点")
                                        }
                                        navigateTo(AppTab.NODES)
                                    } else {
                                        actions.onStartConnection()
                                    }
                                },
                                onOpenNodes = { navigateTo(AppTab.NODES) },
                                onOpenUnlock = { showUnlock = true },
                                onRestartKernel = actions.onRestartConnection,
                                onUpdateAllSubscriptions = actions.onUpdateAllSubscriptions,
                            )
                            AppTab.NODES -> NodesScreen(
                                snapshot = snapshot,
                                onSelect = actions.onSelectProfile,
                                onSelectRegion = actions.onSelectRegion,
                                onDelete = actions.onDeleteProfile,
                                onFavorite = actions.onFavorite,
                                onSort = actions.onNodeSort,
                                onImport = actions.onImport,
                                onUpdateSubscription = actions.onUpdateSubscription,
                                onDeleteSubscription = actions.onDeleteSubscription,
                                onRequestLatencyTest = actions.onRequestLatencyTest,
                            )
                            AppTab.CONNECTIONS -> ConnectionsScreen(
                                connection = connection,
                                customRules = snapshot.customRules,
                                onDisconnectAll = actions.onCloseAllConnections,
                            )
                            AppTab.ROUTING -> RoutingScreen(
                                snapshot = snapshot,
                                onMode = actions.onRoutingMode,
                                onBypassLan = actions.onBypassLan,
                                onBlockQuic = actions.onBlockQuic,
                                onBlockAds = actions.onBlockAds,
                                onGooglePlay = actions.onGooglePlay,
                                onChinaDomains = actions.onChinaDomains,
                                onChinaIp = actions.onChinaIp,
                                onIpv6 = actions.onIpv6,
                                onAddCustomRule = actions.onAddCustomRule,
                                onUpdateCustomRules = actions.onUpdateCustomRules,
                                onDeleteCustomRule = actions.onDeleteCustomRule,
                                onToggleCustomRule = actions.onToggleCustomRule,
                            )
                            AppTab.SETTINGS -> SettingsScreen(
                                snapshot = snapshot,
                                onTheme = actions.onTheme,
                                onThemeStyle = actions.onThemeStyle,
                                onAppProxy = actions.onAppProxy,
                                onConfirmAppListAccess = actions.onConfirmAppListAccess,
                                onBlockedWifi = actions.onBlockedWifi,
                                onDnsSettings = actions.onDnsSettings,
                                onRuntimeMode = actions.onRuntimeMode,
                                onTunMode = actions.onTunMode,
                                onIpv6 = actions.onIpv6,
                                onAllowLan = actions.onAllowLan,
                                onProxyPort = actions.onProxyPort,
                                onClearCache = actions.onClearCache,
                                connectionStatus = connection.status,
                                onRestartConnection = actions.onRestartConnection,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RestartConnectionBanner(
    visible: Boolean,
    onRestart: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, AppSemanticColors.accentLine),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "网络设置已修改",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        "需要重启连接后生效",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                HeaderCapsuleButton(
                    text = "立即重启",
                    onClick = onRestart,
                    primary = true,
                    iconRes = R.drawable.ic_restart,
                )
            }
        }
    }
}

@Composable
private fun BottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
) {
    val semantic = AppSemanticColors
    if (LocalThemeStyle.current == ThemeStyle.TRANSIT) {
        TransitBottomBar(
            items = AppTab.entries.map { TransitTabItem(it.label, it.iconRes) },
            selectedIndex = selected.ordinal,
            onSelect = { onSelect(AppTab.entries[it]) },
        )
        return
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            shadowElevation = if (LocalIsDarkTheme.current) 0.dp else 6.dp,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, semantic.navBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
            ) {
                AppTab.entries.forEach { tab ->
                    val active = tab == selected
                    val labelColor by animateColorAsState(
                        if (active) semantic.navActiveInk else semantic.muted,
                        animationSpec = tween(180),
                        label = "bottom nav label color",
                    )
                    val shape = RoundedCornerShape(19.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(shape)
                            .then(
                                if (active) {
                                    Modifier.background(
                                        Brush.verticalGradient(
                                            listOf(semantic.navActiveStart, semantic.navActiveEnd),
                                        ),
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            painterResource(tab.iconRes),
                            contentDescription = tab.label,
                            tint = labelColor,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.size(3.dp))
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                letterSpacing = 0.sp,
                            ),
                            color = labelColor,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
