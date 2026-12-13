package io.singbox.compose.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.singbox.compose.core.ServiceController
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.data.CustomRouteRule
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.RuntimeMode
import io.singbox.compose.data.SubscriptionDraft
import io.singbox.compose.data.ThemeMode
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.data.TunImplementation
import kotlinx.coroutines.launch

private enum class AppTab(
    val label: String,
    val icon: ImageVector,
) {
    HOME("首页", Icons.Rounded.Home),
    NODES("节点", Icons.Rounded.Hub),
    ROUTING("分流", Icons.Rounded.AccountTree),
    SETTINGS("设置", Icons.Rounded.Tune),
}

@Composable
fun SingBoxApp(
    snapshot: UiSnapshot,
    connection: VpnConnectionState,
    onToggleConnection: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onLatencies: (Map<String, Int>) -> Unit,
    onFavorite: (String, Boolean) -> Unit,
    onImport: (List<ProxyProfile>, SubscriptionDraft?) -> Unit,
    onUpdateSubscription: (String) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onRoutingMode: (RoutingMode) -> Unit,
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
    onAppProxy: (AppProxyMode, Set<String>) -> Unit,
    onConfirmAppListAccess: () -> Unit,
    onBlockedWifi: (Set<String>) -> Unit,
    onDnsSettings: (String, String) -> Unit,
    onRuntimeMode: (RuntimeMode) -> Unit,
    onTunMode: (TunImplementation) -> Unit,
    onIpv6: (Boolean) -> Unit,
    onAllowLan: (Boolean) -> Unit,
    onProxyPort: (Int) -> Unit,
    onClearCache: () -> Unit,
    onRestartConnection: () -> Unit,
    openNodesRequested: Boolean,
    onOpenNodesHandled: () -> Unit,
) {
    var tab by remember { mutableStateOf(AppTab.HOME) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val semantic = AppSemanticColors
    val context = LocalContext.current
    LaunchedEffect(openNodesRequested) {
        if (openNodesRequested) {
            tab = AppTab.NODES
            onOpenNodesHandled()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        semantic.sage.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    radius = 1100f,
                ),
            )
            .background(MaterialTheme.colorScheme.background),
    ) {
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
                        onRestart = onRestartConnection,
                    )
                    BottomBar(
                        selected = tab,
                        onSelect = { tab = it },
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
                            fadeIn(tween(180)) +
                                slideInHorizontally(tween(260)) { it / 14 * direction }
                            ) togetherWith (
                            fadeOut(tween(140)) +
                                slideOutHorizontally(tween(220)) { -it / 14 * direction }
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
                                    tab = AppTab.NODES
                                } else {
                                    onToggleConnection()
                                }
                            },
                            onOpenNodes = { tab = AppTab.NODES },
                            onOpenRouting = { tab = AppTab.ROUTING },
                            onSelectProfile = onSelectProfile,
                            onFavorite = onFavorite,
                            onUpdateSubscription = onUpdateSubscription,
                        )
                        AppTab.NODES -> NodesScreen(
                            snapshot = snapshot,
                            onSelect = onSelectProfile,
                            onDelete = onDeleteProfile,
                            onLatencies = onLatencies,
                            onFavorite = onFavorite,
                            onImport = onImport,
                            onUpdateSubscription = onUpdateSubscription,
                            onRequestLatencyTest = {
                                if (connection.status == VpnStatus.CONNECTED) {
                                    io.singbox.compose.core.LatencyTestBus.start(
                                        snapshot.profiles.map { it.id },
                                    )
                                    ServiceController.testLatency(context)
                                } else {
                                    scope.launch {
                                        snackbar.showSnackbar("请先连接一个节点，再测试真实延迟")
                                    }
                                }
                            },
                        )
                        AppTab.ROUTING -> RoutingScreen(
                            snapshot = snapshot,
                            onMode = onRoutingMode,
                            onBypassLan = onBypassLan,
                            onBlockQuic = onBlockQuic,
                            onBlockAds = onBlockAds,
                            onGooglePlay = onGooglePlay,
                            onChinaDomains = onChinaDomains,
                            onChinaIp = onChinaIp,
                            onAddCustomRule = onAddCustomRule,
                            onUpdateCustomRules = onUpdateCustomRules,
                            onDeleteCustomRule = onDeleteCustomRule,
                            onToggleCustomRule = onToggleCustomRule,
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            snapshot = snapshot,
                            onTheme = onTheme,
                            onAppProxy = onAppProxy,
                            onConfirmAppListAccess = onConfirmAppListAccess,
                            onBlockedWifi = onBlockedWifi,
                            onDnsSettings = onDnsSettings,
                            onRuntimeMode = onRuntimeMode,
                            onTunMode = onTunMode,
                            onIpv6 = onIpv6,
                            onAllowLan = onAllowLan,
                            onProxyPort = onProxyPort,
                            onClearCache = onClearCache,
                        )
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
                .padding(horizontal = 18.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
            ),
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
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    )
                }
                Button(
                    onClick = onRestart,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(
                        Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("立即重启")
                }
            }
        }
    }
}

@Composable
private fun BottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 14.dp,
            tonalElevation = 0.dp,
            border = BorderStroke(
                1.dp,
                AppSemanticColors.line.copy(
                    alpha = if (LocalIsDarkTheme.current) 0.75f else 0.45f,
                ),
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                AppTab.entries.forEach { tab ->
                    val active = tab == selected
                    val container by animateColorAsState(
                        if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(220),
                        label = "bottom nav selection",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (active) 1f else 0.88f,
                        animationSpec = tween(220),
                        label = "bottom nav icon scale",
                    )
                    val labelColor by animateColorAsState(
                        if (active) MaterialTheme.colorScheme.primary else AppSemanticColors.subtle,
                        animationSpec = tween(220),
                        label = "bottom nav label color",
                    )
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelect(tab) }
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(container)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                tab.icon,
                                contentDescription = tab.label,
                                tint = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    AppSemanticColors.subtle
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.size(2.dp))
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = labelColor,
                        )
                    }
                }
            }
        }
    }
}
