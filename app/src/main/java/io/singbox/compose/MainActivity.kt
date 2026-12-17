package io.singbox.compose

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ResultReceiver
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.singbox.compose.core.ConnectionStateBus
import io.singbox.compose.core.QuickToggleTileService
import io.singbox.compose.core.ServiceController
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.data.AppRepository
import io.singbox.compose.data.RuntimeMode
import io.singbox.compose.data.SubscriptionDraft
import io.singbox.compose.data.SubscriptionGroup
import io.singbox.compose.data.SubscriptionImporter
import io.singbox.compose.ui.AppViewModel
import io.singbox.compose.ui.MorandiTheme
import io.singbox.compose.ui.SingBoxApp
import io.singbox.compose.ui.flclash.FlClashCallbacks
import io.singbox.compose.ui.flclash.FlClashMainScreen
import io.singbox.compose.ui.flclash.FlClashQuickSwitchPill
import io.singbox.compose.ui.flclash.FlClashTheme
import io.singbox.compose.ui.flclash.UiStyleMode
import io.singbox.compose.ui.flclash.UiStyleModeStore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<AppViewModel>()
    private var pendingStart: Pair<String, String>? = null
    private var openNodesRequested by mutableStateOf(false)
    private var subscriptionUpdateInFlight by mutableStateOf(false)

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val request = pendingStart
        pendingStart = null
        if (result.resultCode == Activity.RESULT_OK && request != null) {
            ServiceController.start(this, request.first, request.second)
            viewModel.clearConnectionRestart()
        } else {
            ConnectionStateBus.setError("需要允许 VPN 权限才能开始连接")
        }
    }

    private val runtimePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermission()
        openNodesRequested =
            intent?.getBooleanExtra(ServiceController.EXTRA_OPEN_NODES, false) == true

        setContent {
            val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
            val connection by ConnectionStateBus.state.collectAsStateWithLifecycle()
            val styleStore = remember { UiStyleModeStore(applicationContext) }
            var uiStyleMode by remember { mutableStateOf(styleStore.load()) }

            if (uiStyleMode == UiStyleMode.FLCLASH) {
                FlClashTheme(snapshot.settings.themeMode) {
                    FlClashMainScreen(
                        snapshot = snapshot,
                        connection = connection,
                        callbacks = FlClashCallbacks(
                            onToggleConnection = {
                                if (snapshot.settings.appProxyMode == AppProxyMode.INCLUDE &&
                                    snapshot.settings.appPackages.isEmpty()
                                ) {
                                    ConnectionStateBus.setError("白名单模式下请先勾选至少一个应用")
                                } else {
                                    ensureVpnForAppProxy()
                                    buildConfigOrReportError()?.let { (config, nodeName) ->
                                        requestTunnelStart(config, nodeName)
                                    }
                                }
                            },
                            onSelectProfile = { id ->
                                val changed = viewModel.snapshot.value.selectedProfileId != id
                                viewModel.selectProfile(id)
                                if (changed) restartVpnNow()
                            },
                            onDeleteProfile = {
                                viewModel.deleteProfile(it)
                                markRestartRequiredIfActive()
                            },
                            onLatencies = viewModel::updateLatencies,
                            onFavorite = viewModel::setFavorite,
                            onNodeSort = viewModel::setNodeSortOrder,
                            onImport = viewModel::importProfiles,
                            onRoutingMode = {
                                viewModel.setRoutingMode(it)
                                markRestartRequiredIfActive()
                            },
                            onRequestLatencyTest = {
                                if (connection.status == io.singbox.compose.core.VpnStatus.CONNECTED) {
                                    io.singbox.compose.core.LatencyTestBus.start(
                                        snapshot.profiles.map { it.id },
                                    )
                                    ServiceController.testLatency(this@MainActivity)
                                } else {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "请先连接一个节点，再测试真实延迟",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            onUpdateAllSubscriptions = ::updateAllSubscriptions,
                            onUpdateSubscription = ::updateSubscription,
                            onAddCustomRule = {
                                viewModel.addCustomRule(it)
                                markRestartRequiredIfActive()
                            },
                            onUpdateCustomRules = {
                                viewModel.replaceCustomRules(it)
                                markRestartRequiredIfActive()
                            },
                            onDeleteCustomRule = {
                                viewModel.deleteCustomRule(it)
                                markRestartRequiredIfActive()
                            },
                            onToggleCustomRule = { id, enabled ->
                                viewModel.setCustomRuleEnabled(id, enabled)
                                markRestartRequiredIfActive()
                            },
                            onAppProxy = { mode, packages ->
                                viewModel.setAppProxy(mode, packages)
                                ensureVpnForAppProxy()
                                markRestartRequiredIfActive()
                            },
                            onConfirmAppListAccess = viewModel::confirmAppListAccess,
                            onBlockedWifi = {
                                viewModel.setBlockedWifi(it)
                                markRestartRequiredIfActive()
                            },
                            onDnsSettings = { direct, remote ->
                                viewModel.setDnsSettings(direct, remote)
                                markRestartRequiredIfActive()
                            },
                            onRuntimeMode = {
                                viewModel.setRuntimeMode(it)
                                markRestartRequiredIfActive()
                            },
                            onTunMode = {
                                viewModel.setTunImplementation(it)
                                markRestartRequiredIfActive()
                            },
                            onIpv6 = {
                                viewModel.setIpv6Enabled(it)
                                markRestartRequiredIfActive()
                            },
                            onAllowLan = {
                                viewModel.setAllowLan(it)
                                markRestartRequiredIfActive()
                            },
                            onProxyPort = {
                                viewModel.setProxyPort(it)
                                markRestartRequiredIfActive()
                            },
                            onClearCache = ::clearCache,
                            onCloseAllConnections = {
                                ServiceController.closeConnections(this@MainActivity)
                            },
                            onTheme = viewModel::updateTheme,
                            onStyleMode = { mode ->
                                styleStore.save(mode)
                                uiStyleMode = mode
                            },
                            onBypassLan = {
                                viewModel.setBypassLan(it)
                                markRestartRequiredIfActive()
                            },
                            onBlockQuic = {
                                viewModel.setBlockQuic(it)
                                markRestartRequiredIfActive()
                            },
                            onBlockAds = {
                                viewModel.setBlockAds(it)
                                markRestartRequiredIfActive()
                            },
                            onGooglePlay = {
                                viewModel.setGooglePlay(it)
                                markRestartRequiredIfActive()
                            },
                            onChinaDomains = {
                                viewModel.setChinaDomains(it)
                                markRestartRequiredIfActive()
                            },
                            onChinaIp = {
                                viewModel.setChinaIp(it)
                                markRestartRequiredIfActive()
                            },
                            onRestartConnection = ::restartVpnNow,
                        ),
                    )
                }
            } else {
                MorandiTheme(snapshot.settings.themeMode) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        SingBoxApp(
                    snapshot = snapshot,
                    connection = connection,
                    onToggleConnection = {
                        if (snapshot.settings.appProxyMode == AppProxyMode.INCLUDE &&
                            snapshot.settings.appPackages.isEmpty()
                        ) {
                            ConnectionStateBus.setError("白名单模式下请先勾选至少一个应用")
                        } else {
                            ensureVpnForAppProxy()
                            buildConfigOrReportError()?.let { (config, nodeName) ->
                                requestTunnelStart(config, nodeName)
                            }
                        }
                    },
                    onSelectProfile = { id ->
                        val changed = viewModel.snapshot.value.selectedProfileId != id
                        viewModel.selectProfile(id)
                        if (changed) restartVpnNow()
                    },
                    onDeleteProfile = {
                        viewModel.deleteProfile(it)
                        markRestartRequiredIfActive()
                    },
                    onLatencies = viewModel::updateLatencies,
                    onFavorite = viewModel::setFavorite,
                    onNodeSort = viewModel::setNodeSortOrder,
                    onImport = viewModel::importProfiles,
                    onUpdateSubscription = ::updateSubscription,
                    onUpdateAllSubscriptions = ::updateAllSubscriptions,
                    onTheme = viewModel::updateTheme,
                    onRoutingMode = {
                        viewModel.setRoutingMode(it)
                        markRestartRequiredIfActive()
                    },
                    onBypassLan = {
                        viewModel.setBypassLan(it)
                        markRestartRequiredIfActive()
                    },
                    onBlockQuic = {
                        viewModel.setBlockQuic(it)
                        markRestartRequiredIfActive()
                    },
                    onBlockAds = {
                        viewModel.setBlockAds(it)
                        markRestartRequiredIfActive()
                    },
                    onGooglePlay = {
                        viewModel.setGooglePlay(it)
                        markRestartRequiredIfActive()
                    },
                    onChinaDomains = {
                        viewModel.setChinaDomains(it)
                        markRestartRequiredIfActive()
                    },
                    onChinaIp = {
                        viewModel.setChinaIp(it)
                        markRestartRequiredIfActive()
                    },
                    onAddCustomRule = {
                        viewModel.addCustomRule(it)
                        markRestartRequiredIfActive()
                    },
                    onUpdateCustomRules = {
                        viewModel.replaceCustomRules(it)
                        markRestartRequiredIfActive()
                    },
                    onDeleteCustomRule = {
                        viewModel.deleteCustomRule(it)
                        markRestartRequiredIfActive()
                    },
                    onToggleCustomRule = { id, enabled ->
                        viewModel.setCustomRuleEnabled(id, enabled)
                        markRestartRequiredIfActive()
                    },
                    onAppProxy = { mode, packages ->
                        viewModel.setAppProxy(mode, packages)
                        ensureVpnForAppProxy()
                        markRestartRequiredIfActive()
                    },
                    onConfirmAppListAccess = viewModel::confirmAppListAccess,
                    onBlockedWifi = {
                        viewModel.setBlockedWifi(it)
                        markRestartRequiredIfActive()
                    },
                    onDnsSettings = { direct, remote ->
                        viewModel.setDnsSettings(direct, remote)
                        markRestartRequiredIfActive()
                    },
                    onRuntimeMode = {
                        viewModel.setRuntimeMode(it)
                        markRestartRequiredIfActive()
                    },
                    onTunMode = {
                        viewModel.setTunImplementation(it)
                        markRestartRequiredIfActive()
                    },
                    onIpv6 = {
                        viewModel.setIpv6Enabled(it)
                        markRestartRequiredIfActive()
                    },
                    onAllowLan = {
                        viewModel.setAllowLan(it)
                        markRestartRequiredIfActive()
                    },
                    onProxyPort = {
                        viewModel.setProxyPort(it)
                        markRestartRequiredIfActive()
                    },
                    onClearCache = ::clearCache,
                    onRestartConnection = ::restartVpnNow,
                    openNodesRequested = openNodesRequested,
                    onOpenNodesHandled = { openNodesRequested = false },
                )
                        FlClashQuickSwitchPill(
                            onSwitch = {
                                styleStore.save(UiStyleMode.FLCLASH)
                                uiStyleMode = UiStyleMode.FLCLASH
                            },
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }
                }
            }
        }
        window.decorView.post { requestQuickTileIfNeeded() }
        handleExternalStart(intent)
        lifecycleScope.launch {
            val updated = runCatching {
                viewModel.refreshDueBuiltInRules()
            }.getOrDefault(0)
            if (updated > 0) markRestartRequiredIfActive()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(ServiceController.EXTRA_OPEN_NODES, false)) {
            openNodesRequested = true
        }
        handleExternalStart(intent)
    }

    override fun onStart() {
        super.onStart()
        ServiceController.setTrafficForeground(this, true)
    }

    override fun onStop() {
        ServiceController.setTrafficForeground(this, false)
        super.onStop()
    }

    private fun requestTunnelStart(config: String, nodeName: String) {
        if (viewModel.snapshot.value.settings.runtimeMode == RuntimeMode.PROXY) {
            ServiceController.start(this, config, nodeName)
            viewModel.clearConnectionRestart()
            return
        }
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent == null) {
            ServiceController.start(this, config, nodeName)
            viewModel.clearConnectionRestart()
        } else {
            pendingStart = config to nodeName
            vpnPermissionLauncher.launch(prepareIntent)
        }
    }

    private fun markRestartRequiredIfActive() {
        val status = ConnectionStateBus.state.value.status
        if (status == io.singbox.compose.core.VpnStatus.CONNECTED ||
            status == io.singbox.compose.core.VpnStatus.CONNECTING
        ) {
            viewModel.requireConnectionRestart()
        }
    }

    private fun restartVpnNow() {
        val status = ConnectionStateBus.state.value.status
        buildConfigOrReportError()?.let { (config, nodeName) ->
            if (status == io.singbox.compose.core.VpnStatus.CONNECTED ||
                status == io.singbox.compose.core.VpnStatus.CONNECTING
            ) {
                ServiceController.restart(this, config, nodeName)
            }
            viewModel.clearConnectionRestart()
        }
    }

    private fun ensureVpnForAppProxy() {
        val settings = viewModel.snapshot.value.settings
        if (settings.appProxyMode != AppProxyMode.ALL &&
            settings.appPackages.isNotEmpty() &&
            settings.runtimeMode == RuntimeMode.PROXY
        ) {
            viewModel.setRuntimeMode(RuntimeMode.VPN)
            Toast.makeText(
                this,
                "应用代理需要 VPN 模式，已自动切换",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun updateSubscription(id: String) {
        if (subscriptionUpdateInFlight) {
            Toast.makeText(this, "订阅正在更新", Toast.LENGTH_SHORT).show()
            return
        }
        val subscription = viewModel.snapshot.value.subscriptions.firstOrNull { it.id == id }
        if (subscription == null) {
            Toast.makeText(this, "没有找到可更新的订阅", Toast.LENGTH_SHORT).show()
            return
        }
        subscriptionUpdateInFlight = true
        Toast.makeText(this, "正在更新 ${subscription.name}", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            runCatching {
                fetchAndMergeSubscription(subscription)
            }.onSuccess { nodeCount ->
                markRestartRequiredIfActive()
                Toast.makeText(
                    this@MainActivity,
                    "订阅已更新：$nodeCount 个节点",
                    Toast.LENGTH_SHORT,
                ).show()
            }.onFailure {
                Toast.makeText(
                    this@MainActivity,
                    "订阅更新失败：${it.message ?: "网络错误"}",
                    Toast.LENGTH_LONG,
                ).show()
            }
            subscriptionUpdateInFlight = false
        }
    }

    private fun updateAllSubscriptions() {
        if (subscriptionUpdateInFlight) {
            Toast.makeText(this, "订阅正在更新", Toast.LENGTH_SHORT).show()
            return
        }
        val subscriptions = viewModel.snapshot.value.subscriptions
        if (subscriptions.isEmpty()) {
            Toast.makeText(this, "还没有可更新的订阅", Toast.LENGTH_SHORT).show()
            return
        }
        subscriptionUpdateInFlight = true
        lifecycleScope.launch {
            var succeeded = 0
            var failed = 0
            var totalNodes = 0
            var firstError = ""
            subscriptions.forEachIndexed { index, subscription ->
                Toast.makeText(
                    this@MainActivity,
                    "正在更新订阅 ${index + 1}/${subscriptions.size}：${subscription.name}",
                    Toast.LENGTH_SHORT,
                ).show()
                runCatching {
                    fetchAndMergeSubscription(subscription)
                }.onSuccess { nodeCount ->
                    succeeded++
                    totalNodes += nodeCount
                }.onFailure { error ->
                    failed++
                    if (firstError.isBlank()) {
                        firstError = error.message ?: "网络错误"
                    }
                }
            }
            if (succeeded > 0) markRestartRequiredIfActive()
            subscriptionUpdateInFlight = false
            val message = when {
                failed == 0 -> "已更新 $succeeded 个订阅，共 $totalNodes 个节点"
                succeeded == 0 -> "全部订阅更新失败：$firstError"
                else -> "已更新 $succeeded 个订阅，$failed 个失败"
            }
            Toast.makeText(
                this@MainActivity,
                message,
                if (failed == 0) Toast.LENGTH_SHORT else Toast.LENGTH_LONG,
            ).show()
        }
    }

    private suspend fun fetchAndMergeSubscription(subscription: SubscriptionGroup): Int {
        val profiles = SubscriptionImporter.fetch(subscription.url)
        viewModel.importProfiles(
            profiles,
            SubscriptionDraft(subscription.name, subscription.url),
        )
        return profiles.size
    }

    private fun clearCache() {
        val receiver = object : ResultReceiver(Handler(Looper.getMainLooper())) {
            override fun onReceiveResult(resultCode: Int, resultData: Bundle?) {
                val error = resultData
                    ?.getString(ServiceController.EXTRA_CACHE_ERROR)
                    .orEmpty()
                if (error.isNotBlank()) {
                    Toast.makeText(
                        this@MainActivity,
                        "缓存清理失败：$error",
                        Toast.LENGTH_LONG,
                    ).show()
                    return
                }
                Toast.makeText(
                    this@MainActivity,
                    "缓存已清理，共删除 ${
                        resultData?.getInt(ServiceController.EXTRA_CACHE_FILES_REMOVED) ?: 0
                    } 个文件",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        Toast.makeText(this, "正在清理缓存…", Toast.LENGTH_SHORT).show()
        ServiceController.clearCache(this, receiver)
    }

    private fun handleExternalStart(intent: Intent?) {
        val token = intent?.getStringExtra(ServiceController.EXTRA_INTERNAL_START_TOKEN) ?: return
        intent.removeExtra(ServiceController.EXTRA_INTERNAL_START_TOKEN)
        if (!AppRepository(this).consumeInternalStartToken(token)) return
        if (viewModel.snapshot.value.selectedProfile == null) {
            ConnectionStateBus.setError("没有可用的节点")
            return
        }
        val request = buildConfigOrReportError() ?: return
        val (config, nodeName) = request
        requestTunnelStart(config, nodeName)
    }

    private fun buildConfigOrReportError(): Pair<String, String>? = try {
        viewModel.buildConfig()
    } catch (error: Exception) {
        val message = error.message ?: error.javaClass.simpleName
        Toast.makeText(this, "连接配置无效：$message", Toast.LENGTH_LONG).show()
        val status = ConnectionStateBus.state.value.status
        if (status != io.singbox.compose.core.VpnStatus.CONNECTED &&
            status != io.singbox.compose.core.VpnStatus.CONNECTING
        ) {
            ConnectionStateBus.setError("连接配置无效：$message")
        }
        null
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            runtimePermissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
        }
    }

    private fun requestQuickTileIfNeeded() {
        if (viewModel.snapshot.value.settings.quickTileRequested) return
        QuickToggleTileService.requestAdd(this) {
            viewModel.markQuickTileRequested()
        }
    }

}
