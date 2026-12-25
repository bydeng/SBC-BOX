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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.singbox.compose.core.ConnectionStateBus
import io.singbox.compose.core.LatencyTestBus
import io.singbox.compose.core.QuickToggleTileService
import io.singbox.compose.core.ServiceController
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.data.AppProxyStartDecision
import io.singbox.compose.data.AppRepository
import io.singbox.compose.data.ConfigBuildResult
import io.singbox.compose.data.ConfigBuilder
import io.singbox.compose.data.RuntimeMode
import io.singbox.compose.data.StartRequest
import io.singbox.compose.data.SubscriptionDraft
import io.singbox.compose.data.SubscriptionGroup
import io.singbox.compose.data.SubscriptionImporter
import io.singbox.compose.data.ThemeMode
import io.singbox.compose.data.ThemeStyle
import io.singbox.compose.data.resolveAppProxyStart
import io.singbox.compose.ui.AppUiActions
import io.singbox.compose.ui.AppViewModel
import io.singbox.compose.ui.MorandiTheme
import io.singbox.compose.ui.SingBoxApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<AppViewModel>()
    private var pendingStart: StartRequest? = null
    private var configBuildInFlight = false
    private var restartInFlight = false
    private var restartPending = false
    private var openNodesRequested by mutableStateOf(false)
    private var subscriptionUpdateInFlight by mutableStateOf(false)

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val request = pendingStart
        pendingStart = null
        if (result.resultCode == Activity.RESULT_OK && request != null) {
            // Rebuild after the permission dialog so the Clash API port picked
            // before the dialog is not reused after another process claims it.
            requestConfiguredTunnelStart()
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
            val loaded by viewModel.loaded.collectAsStateWithLifecycle()
            val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
            val connection by ConnectionStateBus.state.collectAsStateWithLifecycle()

            val actions = AppUiActions(
                onStartConnection = {
                                val decision = snapshot.settings.resolveAppProxyStart()
                                if (!decision.allowed) {
                                    ConnectionStateBus.setError(
                                        decision.errorMessage ?: "无法开始连接",
                                    )
                                } else {
                                    applyAppProxyStartDecision(decision)
                                    requestConfiguredTunnelStart()
                                }
                },
                            onSelectProfile = { id ->
                                val changed = viewModel.snapshot.value.selectedLineId != id
                                viewModel.selectProfile(id)
                                if (changed) restartVpnNow()
                            },
                            onSelectRegion = { code ->
                                val before = viewModel.snapshot.value.selectedLineId
                                viewModel.selectRegion(code)
                                if (viewModel.snapshot.value.selectedLineId != before) {
                                    restartVpnNow()
                                }
                            },
                            onDeleteProfile = {
                                viewModel.deleteProfile(it)
                            },
                            onDeleteSubscription = ::deleteSubscription,
                            onFavorite = viewModel::setFavorite,
                            onNodeSort = viewModel::setNodeSortOrder,
                            onImport = viewModel::importProfiles,
                            onRoutingMode = {
                                viewModel.setRoutingMode(it)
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
                            },
                            onUpdateCustomRules = {
                                viewModel.replaceCustomRules(it)
                            },
                            onDeleteCustomRule = {
                                viewModel.deleteCustomRule(it)
                            },
                            onToggleCustomRule = { id, enabled ->
                                viewModel.setCustomRuleEnabled(id, enabled)
                            },
                            onAppProxy = { mode, packages ->
                                viewModel.setAppProxy(mode, packages)
                                ensureVpnForAppProxy()
                            },
                            onConfirmAppListAccess = viewModel::confirmAppListAccess,
                            onBlockedWifi = {
                                viewModel.setBlockedWifi(it)
                                ServiceController.updateWifiGuard(this@MainActivity, it)
                            },
                            onDnsSettings = { direct, remote ->
                                viewModel.setDnsSettings(direct, remote)
                            },
                            onRuntimeMode = {
                                viewModel.setRuntimeMode(it)
                            },
                            onTunMode = {
                                viewModel.setTunImplementation(it)
                            },
                            onIpv6 = {
                                viewModel.setIpv6Enabled(it)
                            },
                            onAllowLan = {
                                viewModel.setAllowLan(it)
                            },
                            onProxyPort = {
                                viewModel.setProxyPort(it)
                            },
                            onClearCache = ::clearCache,
                            onCloseAllConnections = {
                                ServiceController.closeConnections(this@MainActivity)
                            },
                            onTheme = viewModel::updateTheme,
                            onThemeStyle = viewModel::updateThemeStyle,
                            onBypassLan = {
                                viewModel.setBypassLan(it)
                            },
                            onBlockQuic = {
                                viewModel.setBlockQuic(it)
                            },
                            onBlockAds = {
                                viewModel.setBlockAds(it)
                            },
                            onGooglePlay = {
                                viewModel.setGooglePlay(it)
                            },
                            onChinaDomains = {
                                viewModel.setChinaDomains(it)
                            },
                            onChinaIp = {
                                viewModel.setChinaIp(it)
                            },
                onRestartConnection = ::restartVpnNow,
            )
            if (!loaded) {
                MorandiTheme(ThemeMode.SYSTEM, ThemeStyle.SEA_GLASS) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {}
                }
            } else {
                MorandiTheme(snapshot.settings.themeMode, snapshot.settings.themeStyle) {
                    SingBoxApp(
                        snapshot = snapshot,
                        connection = connection,
                        actions = actions,
                        openNodesRequested = openNodesRequested,
                        onOpenNodesHandled = { openNodesRequested = false },
                    )
                }
            }
        }
        window.decorView.post { requestQuickTileIfNeeded() }
        handleExternalStart(intent)
        lifecycleScope.launch {
            viewModel.awaitLoaded()
            LatencyTestBus.state
                .map { it.results }
                .distinctUntilChanged()
                .collectLatest { results ->
                    if (results.isNotEmpty()) {
                        delay(LATENCY_PERSIST_DELAY_MS)
                        viewModel.updateLatencies(results)
                    }
                }
        }
        lifecycleScope.launch {
            viewModel.awaitLoaded()
            delay(COLD_START_RULE_REFRESH_DELAY_MS)
            try {
                viewModel.refreshDueBuiltInRules()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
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

    private fun requestConfiguredTunnelStart() {
        if (configBuildInFlight) return
        configBuildInFlight = true
        lifecycleScope.launch {
            try {
                buildConfigOrReportError()
                    ?.toStartRequest()
                    ?.let(::requestTunnelStart)
            } finally {
                configBuildInFlight = false
            }
        }
    }

    private fun requestTunnelStart(request: StartRequest) {
        if (viewModel.snapshot.value.settings.runtimeMode == RuntimeMode.PROXY) {
            ServiceController.start(
                this,
                request.config,
                request.nodeName,
                request.profileTags,
            )
            viewModel.clearConnectionRestart()
            return
        }
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent == null) {
            ServiceController.start(
                this,
                request.config,
                request.nodeName,
                request.profileTags,
            )
            viewModel.clearConnectionRestart()
        } else {
            pendingStart = request
            vpnPermissionLauncher.launch(prepareIntent)
        }
    }

    private fun restartVpnNow() {
        restartPending = true
        if (restartInFlight) return
        restartInFlight = true
        lifecycleScope.launch {
            try {
                while (restartPending) {
                    restartPending = false
                    val status = ConnectionStateBus.state.value.status
                    if (status != VpnStatus.CONNECTED && status != VpnStatus.CONNECTING) break
                    val built = buildConfigOrReportError() ?: break
                    if (restartPending) continue
                    val currentStatus = ConnectionStateBus.state.value.status
                    if (currentStatus != VpnStatus.CONNECTED &&
                        currentStatus != VpnStatus.CONNECTING
                    ) {
                        break
                    }
                    if (ConfigBuilder.configFingerprint(viewModel.snapshot.value) !=
                        built.fingerprint
                    ) {
                        restartPending = true
                        continue
                    }
                    val request = built.toStartRequest()
                    ServiceController.restart(
                        this@MainActivity,
                        request.config,
                        request.nodeName,
                        request.profileTags,
                    )
                    viewModel.clearConnectionRestart(built.fingerprint)
                }
            } finally {
                restartInFlight = false
            }
        }
    }

    private fun ensureVpnForAppProxy() {
        applyAppProxyStartDecision(viewModel.snapshot.value.settings.resolveAppProxyStart())
    }

    private fun applyAppProxyStartDecision(decision: AppProxyStartDecision) {
        if (!decision.allowed) return
        if (decision.settings.runtimeMode != viewModel.snapshot.value.settings.runtimeMode) {
            viewModel.setRuntimeMode(decision.settings.runtimeMode)
        }
        decision.notice?.let { message ->
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun deleteSubscription(id: String) {
        if (subscriptionUpdateInFlight) {
            Toast.makeText(this, "订阅正在更新，请稍后再试", Toast.LENGTH_SHORT).show()
            return
        }
        viewModel.deleteSubscription(id)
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
            try {
                val nodeCount = fetchAndMergeSubscription(subscription)
                Toast.makeText(
                    this@MainActivity,
                    "订阅已更新：$nodeCount 个节点",
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    "订阅更新失败：${error.message ?: "网络错误"}",
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                subscriptionUpdateInFlight = false
            }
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
            try {
                subscriptions.forEachIndexed { index, subscription ->
                    Toast.makeText(
                        this@MainActivity,
                        "正在更新订阅 ${index + 1}/${subscriptions.size}：${subscription.name}",
                        Toast.LENGTH_SHORT,
                    ).show()
                    try {
                        val nodeCount = fetchAndMergeSubscription(subscription)
                        succeeded++
                        totalNodes += nodeCount
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        failed++
                        if (firstError.isBlank()) {
                            firstError = error.message ?: "网络错误"
                        }
                    }
                }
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
            } finally {
                subscriptionUpdateInFlight = false
            }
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
        lifecycleScope.launch {
            viewModel.awaitLoaded()
            val consumed = withContext(Dispatchers.IO) {
                AppRepository(this@MainActivity).consumeInternalStartToken(token)
            }
            if (!consumed) return@launch
            if (viewModel.snapshot.value.selectedProfile == null) {
                ConnectionStateBus.setError("没有可用的节点")
                return@launch
            }
            requestConfiguredTunnelStart()
        }
    }

    private suspend fun buildConfigOrReportError(): ConfigBuildResult? = try {
        viewModel.buildConfig()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        val message = error.message ?: error.javaClass.simpleName
        Toast.makeText(this, "连接配置无效：$message", Toast.LENGTH_LONG).show()
        val status = ConnectionStateBus.state.value.status
        if (status != VpnStatus.CONNECTED && status != VpnStatus.CONNECTING) {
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
        lifecycleScope.launch {
            viewModel.awaitLoaded()
            if (viewModel.snapshot.value.settings.quickTileRequested) return@launch
            QuickToggleTileService.requestAdd(this@MainActivity) {
                viewModel.markQuickTileRequested()
            }
        }
    }

    private companion object {
        const val LATENCY_PERSIST_DELAY_MS = 350L
        const val COLD_START_RULE_REFRESH_DELAY_MS = 1_500L
    }
}
