package io.singbox.compose

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.core.ConnectionStateBus
import io.singbox.compose.core.ServiceController
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.data.RuntimeMode
import io.singbox.compose.ui.AppViewModel
import io.singbox.compose.ui.MorandiTheme
import io.singbox.compose.ui.SingBoxApp

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<AppViewModel>()
    private var pendingStart: Pair<String, String>? = null
    private var openNodesRequested by mutableStateOf(false)

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val request = pendingStart
        pendingStart = null
        if (result.resultCode == Activity.RESULT_OK && request != null) {
            ServiceController.start(this, request.first, request.second)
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
            MorandiTheme(snapshot.settings.themeMode) {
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
                            viewModel.buildConfig()?.let { (config, nodeName) ->
                                requestTunnelStart(config, nodeName)
                            }
                        }
                    },
                    onSelectProfile = { id ->
                        val changed = viewModel.snapshot.value.selectedProfileId != id
                        viewModel.selectProfile(id)
                        if (changed) restartVpnIfActive()
                    },
                    onDeleteProfile = viewModel::deleteProfile,
                    onLatency = viewModel::updateLatency,
                    onFavorite = viewModel::setFavorite,
                    onImport = viewModel::importProfiles,
                    onTheme = viewModel::updateTheme,
                    onRoutingMode = {
                        viewModel.setRoutingMode(it)
                        restartVpnIfActive()
                    },
                    onBypassLan = {
                        viewModel.setBypassLan(it)
                        restartVpnIfActive()
                    },
                    onBlockQuic = {
                        viewModel.setBlockQuic(it)
                        restartVpnIfActive()
                    },
                    onBlockAds = {
                        viewModel.setBlockAds(it)
                        restartVpnIfActive()
                    },
                    onGooglePlay = {
                        viewModel.setGooglePlay(it)
                        restartVpnIfActive()
                    },
                    onChinaDomains = {
                        viewModel.setChinaDomains(it)
                        restartVpnIfActive()
                    },
                    onChinaIp = {
                        viewModel.setChinaIp(it)
                        restartVpnIfActive()
                    },
                    onAddCustomRule = {
                        viewModel.addCustomRule(it)
                        restartVpnIfActive()
                    },
                    onUpdateCustomRules = {
                        viewModel.replaceCustomRules(it)
                        restartVpnIfActive()
                    },
                    onDeleteCustomRule = {
                        viewModel.deleteCustomRule(it)
                        restartVpnIfActive()
                    },
                    onToggleCustomRule = { id, enabled ->
                        viewModel.setCustomRuleEnabled(id, enabled)
                        restartVpnIfActive()
                    },
                    onAppProxy = { mode, packages ->
                        viewModel.setAppProxy(mode, packages)
                        ensureVpnForAppProxy()
                        restartVpnIfActive()
                    },
                    onConfirmAppListAccess = viewModel::confirmAppListAccess,
                    onBlockedWifi = {
                        viewModel.setBlockedWifi(it)
                        restartVpnIfActive()
                    },
                    onDnsSettings = { direct, remote ->
                        viewModel.setDnsSettings(direct, remote)
                        restartVpnIfActive()
                    },
                    onRuntimeMode = {
                        viewModel.setRuntimeMode(it)
                        restartVpnIfActive()
                    },
                    onTunMode = {
                        viewModel.setTunImplementation(it)
                        restartVpnIfActive()
                    },
                    openNodesRequested = openNodesRequested,
                    onOpenNodesHandled = { openNodesRequested = false },
                )
            }
        }
        handleExternalStart(intent)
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
            return
        }
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent == null) {
            ServiceController.start(this, config, nodeName)
        } else {
            pendingStart = config to nodeName
            vpnPermissionLauncher.launch(prepareIntent)
        }
    }

    private fun restartVpnIfActive() {
        val status = ConnectionStateBus.state.value.status
        if (status != io.singbox.compose.core.VpnStatus.CONNECTED &&
            status != io.singbox.compose.core.VpnStatus.CONNECTING
        ) {
            return
        }
        viewModel.buildConfig()?.let { (config, nodeName) ->
            ServiceController.restart(this, config, nodeName)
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

    private fun handleExternalStart(intent: Intent?) {
        val config = intent?.getStringExtra(ServiceController.EXTRA_CONFIG) ?: return
        val nodeName = intent.getStringExtra(ServiceController.EXTRA_NODE_NAME).orEmpty()
        intent.removeExtra(ServiceController.EXTRA_CONFIG)
        intent.removeExtra(ServiceController.EXTRA_NODE_NAME)
        requestTunnelStart(config, nodeName)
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

}
