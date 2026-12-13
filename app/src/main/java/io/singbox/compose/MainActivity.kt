package io.singbox.compose

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.core.ConnectionStateBus
import io.singbox.compose.core.ServiceController
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.ui.AppViewModel
import io.singbox.compose.ui.MorandiTheme
import io.singbox.compose.ui.SingBoxApp

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<AppViewModel>()
    private var pendingStart: Pair<String, String>? = null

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
                            viewModel.buildConfig()?.let { (config, nodeName) ->
                                requestTunnelStart(config, nodeName)
                            }
                        }
                    },
                    onSelectProfile = viewModel::selectProfile,
                    onDeleteProfile = viewModel::deleteProfile,
                    onLatency = viewModel::updateLatency,
                    onImport = viewModel::addProfiles,
                    onTheme = viewModel::updateTheme,
                    onRoutingMode = viewModel::setRoutingMode,
                    onBypassLan = viewModel::setBypassLan,
                    onBlockQuic = viewModel::setBlockQuic,
                    onBlockAds = viewModel::setBlockAds,
                    onGooglePlay = viewModel::setGooglePlay,
                    onChinaDomains = viewModel::setChinaDomains,
                    onChinaIp = viewModel::setChinaIp,
                    onAddCustomRule = viewModel::addCustomRule,
                    onUpdateCustomRules = viewModel::replaceCustomRules,
                    onDeleteCustomRule = viewModel::deleteCustomRule,
                    onToggleCustomRule = viewModel::setCustomRuleEnabled,
                    onAppProxy = viewModel::setAppProxy,
                    onBlockedWifi = viewModel::setBlockedWifi,
                    onRequestWifiPermission = ::requestWifiPermissions,
                )
            }
        }
        handleExternalStart(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalStart(intent)
    }

    private fun requestTunnelStart(config: String, nodeName: String) {
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent == null) {
            ServiceController.start(this, config, nodeName)
        } else {
            pendingStart = config to nodeName
            vpnPermissionLauncher.launch(prepareIntent)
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

    private fun requestWifiPermissions() {
        val permissions = buildList {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }
        runtimePermissionLauncher.launch(permissions.toTypedArray())
    }
}
