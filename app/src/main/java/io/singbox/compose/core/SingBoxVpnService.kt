package io.singbox.compose.core

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.IBinder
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
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

class SingBoxVpnService : VpnService(), CommandServerHandler {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stopping = AtomicBoolean(false)
    private val desiredRunning = AtomicBoolean(false)
    private val lifecycleRequest = AtomicLong(0)
    private val lifecycleMutex = Mutex()
    private var platform: AndroidPlatform? = null
    private var commandServer: CommandServer? = null
    private var commandClient: CommandClient? = null
    private var statusHandler: StatusHandler? = null
    private var activeStatusInterval = 5_000L
    private var activeNode = ""
    private var activeConfig = ""
    private var traffic = TrafficSnapshot()
    private var coreStarted = false
    private var wifiGuardJob: kotlinx.coroutines.Job? = null
    private var wifiNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private var latencyTestJob: kotlinx.coroutines.Job? = null
    private var clashApiPort = 0
    private var clashApiSecret = ""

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
                queueStart(config, nodeName, restart = true)
            }
            ServiceController.ACTION_TEST_LATENCY -> {
                if (!coreStarted || clashApiPort == 0) {
                    LatencyTestBus.fail("请先连接一个节点再测试真实延迟")
                    return START_STICKY
                }
                startLatencyTest()
            }
            ServiceController.ACTION_TRAFFIC_FOREGROUND -> {
                val interval = if (intent.getBooleanExtra("foreground", false)) 1_000L else 5_000L
                if (coreStarted && interval != activeStatusInterval) {
                    replaceStatusClient(interval)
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
                queueStart(config, nodeName, restart = false)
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
        desiredRunning.set(false)
        lifecycleRequest.incrementAndGet()
        shutdownCore()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = super.onBind(intent)

    private fun queueStart(config: String, nodeName: String, restart: Boolean) {
        desiredRunning.set(true)
        stopping.set(false)
        activeNode = nodeName
        ConnectionStateBus.setConnecting(nodeName)
        startInForeground()
        val request = lifecycleRequest.incrementAndGet()
        scope.launch {
            lifecycleMutex.withLock {
                if (!isCurrentRequest(request) || !desiredRunning.get()) return@withLock
                shutdownCore()
                if (restart) delay(150)
                if (!isCurrentRequest(request) || !desiredRunning.get()) return@withLock
                startCore(config, nodeName, request)
            }
        }
    }

    private fun isCurrentRequest(request: Long): Boolean =
        request == lifecycleRequest.get() && !stopping.get()

    private fun startCore(config: String, nodeName: String, request: Long) {
        try {
            ensureSetup()
            Libbox.checkConfig(config)
            readClashApiConfig(config)
            val androidPlatform = AndroidPlatform(this)
            platform = androidPlatform
            val server = Libbox.newCommandServer(this, androidPlatform)
            commandServer = server
            server.start()
            server.startOrReloadService(config, OverrideOptions())
            if (!isCurrentRequest(request)) {
                shutdownCore()
                return
            }
            activeConfig = config
            coreStarted = true

            val interval = if (AppForegroundState.isForeground) 1_000L else 5_000L
            replaceStatusClient(interval, initial = true)
            ConnectionStateBus.setConnected(nodeName)
            VpnNotification.update(this)
            startWifiGuard()
        } catch (error: Throwable) {
            if (isCurrentRequest(request)) {
                failAndStop(error.message ?: error.javaClass.simpleName)
            }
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

    private fun replaceStatusClient(interval: Long, initial: Boolean = false) {
        activeStatusInterval = interval
        val oldClient = commandClient
        val handler = StatusHandler(interval)
        statusHandler = handler
        runCatching { oldClient?.disconnect() }
        val options = CommandClientOptions().apply {
            statusInterval = interval * 1_000_000L
            addCommand(Libbox.CommandStatus)
        }
        val client = Libbox.newCommandClient(handler, options)
        commandClient = client
        try {
            client.connect()
        } catch (error: Throwable) {
            if (initial) throw error
            failAndStop(error.message ?: "流量统计刷新失败")
        }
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
        val notification = VpnNotification.build(this)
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
        requestStop("")
    }

    private fun stopCore(message: String?) {
        requestStop(message.orEmpty())
    }

    private fun requestStop(message: String) {
        if (stopping.getAndSet(true)) return
        desiredRunning.set(false)
        val request = lifecycleRequest.incrementAndGet()
        ConnectionStateBus.setDisconnected(message)
        scope.launch {
            lifecycleMutex.withLock {
                if (request != lifecycleRequest.get()) return@withLock
                shutdownCore()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun failAndStop(message: String) {
        ConnectionStateBus.setError(message)
        runCatching { VpnNotification.update(this) }
        if (!stopping.getAndSet(true)) {
            desiredRunning.set(false)
            val request = lifecycleRequest.incrementAndGet()
            scope.launch {
                lifecycleMutex.withLock {
                    if (request != lifecycleRequest.get()) return@withLock
                    shutdownCore()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
    }

    private fun shutdownCore() {
        stopWifiGuard()
        latencyTestJob?.cancel()
        latencyTestJob = null
        clashApiPort = 0
        clashApiSecret = ""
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
        stopWifiGuard()
        if (AppRepository(this).loadBlockedWifiSsids().isEmpty()) return
        val connectivity = getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                checkWifiRule()
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    checkWifiRule()
                }
            }
        }
        runCatching {
            connectivity.registerNetworkCallback(
                NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .build(),
                callback,
            )
            wifiNetworkCallback = callback
        }
        wifiGuardJob = scope.launch {
            while (isActive && coreStarted && !stopping.get()) {
                checkWifiRule()
                delay(15_000)
            }
        }
    }

    private fun checkWifiRule() {
        if (stopping.get() || !coreStarted) return
        val blocked = AppRepository(this).loadBlockedWifiSsids()
        if (blocked.isEmpty()) return
        val current = currentWifiSsid() ?: return
        if (current in blocked) {
            stopCore("已连接 $current，VPN 已按 Wi-Fi 规则停止")
        }
    }

    private fun stopWifiGuard() {
        wifiGuardJob?.cancel()
        wifiGuardJob = null
        wifiNetworkCallback?.let { callback ->
            runCatching {
                getSystemService(ConnectivityManager::class.java)
                    .unregisterNetworkCallback(callback)
            }
        }
        wifiNetworkCallback = null
    }

    private fun currentWifiSsid(): String? {
        return WifiSsidReader.currentSsid(this)
    }

    private fun readClashApiConfig(config: String) {
        val clashApi = JSONObject(config)
            .getJSONObject("experimental")
            .getJSONObject("clash_api")
        clashApiPort = clashApi
            .getString("external_controller")
            .substringAfterLast(':')
            .toIntOrNull()
            ?: 0
        clashApiSecret = clashApi.optString("secret")
    }

    private fun startLatencyTest() {
        val profileIds = LatencyTestBus.state.value.expectedProfileIds.toList()
        if (profileIds.isEmpty()) {
            LatencyTestBus.fail("没有可测速的节点")
            return
        }
        latencyTestJob?.cancel()
        latencyTestJob = scope.launch {
            val queue = ConcurrentLinkedQueue(profileIds)
            val workers = List(minOf(LATENCY_TEST_CONCURRENCY, profileIds.size)) {
                launch {
                    while (isActive) {
                        val profileId = queue.poll() ?: break
                        testProfileLatency(profileId)
                    }
                }
            }
            workers.joinAll()
            if (LatencyTestBus.state.value.running) {
                LatencyTestBus.finish()
            }
        }
    }

    private suspend fun testProfileLatency(profileId: String) {
        val tag = io.singbox.compose.data.ConfigBuilder.profileNodeTag(profileId)
        val encodedTag = URLEncoder.encode(tag, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        val encodedUrl = URLEncoder.encode(LATENCY_TEST_URL, StandardCharsets.UTF_8.name())
        val endpoint = URL(
            "http://127.0.0.1:$clashApiPort/proxies/$encodedTag/delay" +
                "?url=$encodedUrl&timeout=5000",
        )
        val connection = endpoint.openConnection() as HttpURLConnection
        connection.connectTimeout = 6_000
        connection.readTimeout = 7_000
        connection.setRequestProperty("Authorization", "Bearer $clashApiSecret")
        connection.setRequestProperty("Accept", "application/json")
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                val delay = runCatching { JSONObject(body).optInt("delay") }.getOrDefault(0)
                if (delay > 0) {
                    LatencyTestBus.update(profileId, delay)
                } else {
                    LatencyTestBus.failNode(profileId, "未返回延迟")
                }
            } else {
                val message = runCatching {
                    JSONObject(body).optString("message")
                }.getOrNull().orEmpty().ifBlank { "HTTP $code" }
                LatencyTestBus.failNode(profileId, message)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            LatencyTestBus.failNode(
                profileId,
                error.message ?: error.javaClass.simpleName,
            )
        } finally {
            connection.disconnect()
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

    private inner class StatusHandler(
        private val interval: Long,
    ) : CommandClientHandler {
        override fun connected() = Unit

        override fun disconnected(message: String) {
            if (statusHandler !== this || activeStatusInterval != interval) return
            if (!stopping.get() && coreStarted) {
                failAndStop(message.ifBlank { "内核连接已中断" })
            }
        }

        override fun writeStatus(message: StatusMessage) {
            if (statusHandler !== this || stopping.get() || !coreStarted) return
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
        }

        override fun initializeClashMode(modeList: StringIterator, currentMode: String) = Unit

        override fun updateClashMode(newMode: String) = Unit

        override fun setDefaultLogLevel(level: Int) = Unit

        override fun clearLogs() = Unit

        override fun writeLogs(messageList: LogIterator) = Unit

        override fun writeGroups(message: OutboundGroupIterator) = Unit

        override fun writeOutbounds(message: OutboundGroupItemIterator) = Unit

        override fun writeConnectionEvents(events: io.nekohasekai.libbox.ConnectionEvents) = Unit
    }

    private companion object {
        const val LATENCY_TEST_CONCURRENCY = 8
        const val LATENCY_TEST_URL = "https://www.gstatic.com/generate_204"
    }
}
