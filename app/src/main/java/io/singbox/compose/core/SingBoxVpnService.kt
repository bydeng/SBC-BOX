package io.singbox.compose.core

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.net.wifi.WifiManager
import io.nekohasekai.libbox.CommandClient
import io.nekohasekai.libbox.CommandClientHandler
import io.nekohasekai.libbox.CommandClientOptions
import io.nekohasekai.libbox.CommandServer
import io.nekohasekai.libbox.CommandServerHandler
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.LogIterator
import io.nekohasekai.libbox.OutboundGroupItemIterator
import io.nekohasekai.libbox.OutboundGroupIterator
import io.nekohasekai.libbox.OverrideOptions
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.StatusMessage
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.SystemProxyStatus
import io.singbox.compose.BuildConfig
import io.singbox.compose.data.AppRepository
import io.singbox.compose.data.TrafficSnapshot
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SingBoxVpnService : VpnService(), CommandServerHandler {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stopping = AtomicBoolean(false)
    private var platform: AndroidPlatform? = null
    private var commandServer: CommandServer? = null
    private var commandClient: CommandClient? = null
    private var activeNode = ""
    private var activeConfig = ""
    private var traffic = TrafficSnapshot()
    private var coreStarted = false
    private var wifiGuardJob: kotlinx.coroutines.Job? = null
    private var lastNotificationUpdate = 0L

    override fun onCreate() {
        super.onCreate()
        VpnNotification.createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ServiceController.ACTION_STOP -> {
                stopCore()
                return START_NOT_STICKY
            }
            ServiceController.ACTION_RESTART -> {
                val config = intent.getStringExtra(ServiceController.EXTRA_CONFIG)
                val nodeName = intent.getStringExtra(ServiceController.EXTRA_NODE_NAME).orEmpty()
                if (config.isNullOrBlank()) {
                    failAndStop("没有可用的节点配置")
                    return START_NOT_STICKY
                }
                activeNode = nodeName
                ConnectionStateBus.setConnecting(nodeName)
                startInForeground()
                scope.launch {
                    shutdownCore()
                    delay(150)
                    startCore(config, nodeName)
                }
            }
            ServiceController.ACTION_TEST_LATENCY -> {
                if (!coreStarted || commandClient == null) {
                    LatencyTestBus.fail("请先连接一个节点再测试真实延迟")
                    return START_STICKY
                }
                runCatching {
                    commandClient?.urlTest(io.singbox.compose.data.ConfigBuilder.LATENCY_TEST_TAG)
                }.onFailure {
                    LatencyTestBus.fail(it.message ?: "测速启动失败")
                }
                scope.launch {
                    delay(12_000)
                    LatencyTestBus.finish()
                }
            }
            ServiceController.ACTION_START -> {
                val config = intent.getStringExtra(ServiceController.EXTRA_CONFIG)
                val nodeName = intent.getStringExtra(ServiceController.EXTRA_NODE_NAME).orEmpty()
                if (config.isNullOrBlank()) {
                    failAndStop("没有可用的节点配置")
                    return START_NOT_STICKY
                }
                if (coreStarted && config == activeConfig) return START_STICKY
                activeConfig = config
                activeNode = nodeName
                ConnectionStateBus.setConnecting(nodeName)
                startInForeground()
                scope.launch { startCore(config, nodeName) }
            }
            else -> {
                if (!coreStarted) stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        stopCore()
        super.onRevoke()
    }

    override fun onDestroy() {
        shutdownCore()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = super.onBind(intent)

    private fun startCore(config: String, nodeName: String) {
        try {
            ensureSetup()
            Libbox.checkConfig(config)
            val androidPlatform = AndroidPlatform(this)
            platform = androidPlatform
            val server = Libbox.newCommandServer(this, androidPlatform)
            commandServer = server
            server.start()
            server.startOrReloadService(config, OverrideOptions())
            coreStarted = true

            val options = CommandClientOptions().apply {
                statusInterval = 1000
                addCommand(Libbox.CommandStatus)
                addCommand(Libbox.CommandOutbounds)
            }
            val handler = StatusHandler()
            val client = Libbox.newCommandClient(handler, options)
            commandClient = client
            client.connect()
            ConnectionStateBus.setConnected(nodeName)
            VpnNotification.update(this, nodeName, traffic, true)
            lastNotificationUpdate = SystemClock.elapsedRealtime()
            startWifiGuard()
        } catch (error: Throwable) {
            failAndStop(error.message ?: error.javaClass.simpleName)
        }
    }

    private fun ensureSetup() {
        val base = File(filesDir, "singbox").apply { mkdirs() }
        val working = File(base, "working").apply { mkdirs() }
        val temp = File(cacheDir, "singbox").apply { mkdirs() }
        copyBundledRules(working)
        Libbox.setup(
            SetupOptions().apply {
                basePath = base.absolutePath
                workingPath = working.absolutePath
                tempPath = temp.absolutePath
                fixAndroidStack = true
                logMaxLines = 1000
                appVersion = BuildConfig.VERSION_NAME
                appMarketingVersion = BuildConfig.VERSION_NAME
                crashReportSource = "android"
                commandServerListenPort = 0
                commandServerSecret = ""
                oomKillerEnabled = false
                oomKillerDisabled = true
                oomMemoryLimit = 0
                powerReportEnabled = false
                platformMetadata = ""
            },
        )
    }

    private fun copyBundledRules(working: File) {
        val rules = File(working, "rules").apply { mkdirs() }
        listOf(
            "geosite-category-ads-all.srs",
            "geosite-cn.srs",
            "geoip-cn.srs",
        ).forEach { name ->
            val target = File(rules, name)
            if (target.exists() && target.length() > 0) return@forEach
            assets.open("rules/$name").use { input ->
                target.outputStream().use(input::copyTo)
            }
        }
    }

    private fun startInForeground() {
        val notification = VpnNotification.build(this, activeNode, traffic, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                VpnNotification.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(VpnNotification.NOTIFICATION_ID, notification)
        }
    }

    private fun stopCore() {
        stopCore(null)
    }

    private fun stopCore(message: String?) {
        if (stopping.getAndSet(true)) return
        ConnectionStateBus.setDisconnected(message.orEmpty())
        scope.launch {
            shutdownCore()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun failAndStop(message: String) {
        ConnectionStateBus.setError(message)
        runCatching { VpnNotification.update(this, activeNode, traffic, false) }
        if (!stopping.getAndSet(true)) {
            scope.launch {
                shutdownCore()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun shutdownCore() {
        wifiGuardJob?.cancel()
        wifiGuardJob = null
        coreStarted = false
        runCatching { commandClient?.disconnect() }
        commandClient = null
        runCatching { commandServer?.closeService() }
        runCatching { commandServer?.close() }
        commandServer = null
        runCatching { platform?.close() }
        platform = null
        activeConfig = ""
    }

    private fun startWifiGuard() {
        wifiGuardJob?.cancel()
        wifiGuardJob = scope.launch {
            while (isActive && coreStarted && !stopping.get()) {
                val blocked = AppRepository(this@SingBoxVpnService)
                    .load()
                    .settings
                    .blockedWifiSsids
                if (blocked.isNotEmpty()) {
                    val current = currentWifiSsid()
                    if (current != null && current in blocked) {
                        stopCore("已按 Wi-Fi 规则断开 · $current")
                        break
                    }
                }
                delay(5_000)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun currentWifiSsid(): String? {
        val manager = applicationContext.getSystemService(WIFI_SERVICE) as? WifiManager
            ?: return null
        val raw = runCatching { manager.connectionInfo.ssid }.getOrNull() ?: return null
        return raw.trim('"').takeIf {
            it.isNotBlank() && it != "<unknown ssid>"
        }
    }

    override fun serviceStop() {
        stopCore()
    }

    override fun serviceReload() = Unit

    override fun getSystemProxyStatus(): SystemProxyStatus = SystemProxyStatus().apply {
        available = false
        enabled = false
    }

    override fun setSystemProxyEnabled(enabled: Boolean) = Unit

    override fun triggerNativeCrash() = Unit

    override fun writeDebugMessage(message: String) = Unit

    override fun connectSSHAgent(): Int = -1

    private inner class StatusHandler : CommandClientHandler {
        override fun connected() = Unit

        override fun disconnected(message: String) {
            if (!stopping.get() && coreStarted) {
                failAndStop(message.ifBlank { "内核连接已中断" })
            }
        }

        override fun writeStatus(message: StatusMessage) {
            if (stopping.get() || !coreStarted) return
            traffic = TrafficSnapshot(
                uplink = message.uplink,
                downlink = message.downlink,
                uplinkTotal = message.uplinkTotal,
                downlinkTotal = message.downlinkTotal,
                connectionsIn = message.connectionsIn,
                connectionsOut = message.connectionsOut,
            )
            ConnectionStateBus.update {
                it.copy(
                    status = VpnStatus.CONNECTED,
                    nodeName = activeNode,
                    traffic = traffic,
                )
            }
            val now = SystemClock.elapsedRealtime()
            if (now - lastNotificationUpdate >= 3_000) {
                lastNotificationUpdate = now
                VpnNotification.update(this@SingBoxVpnService, activeNode, traffic, true)
            }
        }

        override fun initializeClashMode(modeList: StringIterator, currentMode: String) = Unit

        override fun updateClashMode(newMode: String) = Unit

        override fun setDefaultLogLevel(level: Int) = Unit

        override fun clearLogs() = Unit

        override fun writeLogs(messageList: LogIterator) = Unit

        override fun writeGroups(message: OutboundGroupIterator) = Unit

        override fun writeOutbounds(message: OutboundGroupItemIterator) {
            while (message.hasNext()) {
                val item = message.next()
                val profileId = item.tag
                    .takeIf { it.startsWith("node-") }
                    ?.removePrefix("node-")
                    ?: continue
                if (item.urlTestDelay > 0) {
                    LatencyTestBus.update(profileId, item.urlTestDelay)
                }
            }
        }

        override fun writeConnectionEvents(events: io.nekohasekai.libbox.ConnectionEvents) = Unit
    }
}
