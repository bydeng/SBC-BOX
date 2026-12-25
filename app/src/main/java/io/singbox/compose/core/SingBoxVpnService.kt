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
import android.os.Bundle
import android.os.IBinder
import android.os.ResultReceiver
import android.util.Log
import androidx.core.content.IntentCompat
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
import io.singbox.compose.data.AppNetworking
import io.singbox.compose.data.AppRepository
import io.singbox.compose.data.CacheManager
import io.singbox.compose.data.ConfigBuilder
import io.singbox.compose.data.TrafficSnapshot
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

class SingBoxVpnService : VpnService(), CommandServerHandler {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repository by lazy { AppRepository(applicationContext) }
    private val stopping = AtomicBoolean(false)
    private val desiredRunning = AtomicBoolean(false)
    private val lifecycleRequest = AtomicLong(0)
    private val lifecycleMutex = Mutex()
    private var platform: AndroidPlatform? = null
    private var commandServer: CommandServer? = null
    @Volatile
    private var commandClient: CommandClient? = null
    private var statusHandler: StatusHandler? = null
    @Volatile
    private var activeStatusInterval = 5_000L
    @Volatile
    private var activeConfig = ""
    @Volatile
    private var activeNodeName = ""
    @Volatile
    private var coreStarted = false
    @Volatile
    private var blockedWifiSsids: Set<String> = emptySet()
    @Volatile
    private var pendingWifiGuardSsids: Set<String>? = null
    private val wifiGuardLock = Any()
    private var wifiNetworkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile
    private var latencyTestJob: kotlinx.coroutines.Job? = null
    @Volatile
    private var statusReconnectJob: kotlinx.coroutines.Job? = null
    @Volatile
    private var clashApiPort = 0
    @Volatile
    private var clashApiSecret = ""
    @Volatile
    private var profileTagsByProfileId: Map<String, String> = emptyMap()
    private val connectionEvents = ConnectionEventTracker()
    private val connectionsPublishLock = Any()
    private var connectionsPublishGeneration = 0L
    private var connectionsPublishJob: kotlinx.coroutines.Job? = null
    private var lastConnectionsPublishAt = 0L
    @Volatile
    private var profileNamesByTag: Map<String, String> = emptyMap()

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
                queueStart(
                    config,
                    nodeName,
                    restart = true,
                    profileTags = ServiceController.readProfileTags(intent),
                )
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
                    scheduleStatusClient(interval, "流量统计刷新失败")
                }
            }
            ServiceController.ACTION_UPDATE_WIFI_GUARD -> {
                val ssids = intent.getStringArrayListExtra(
                    ServiceController.EXTRA_BLOCKED_WIFI_SSIDS,
                )?.toSet().orEmpty()
                if (coreStarted) {
                    updateWifiGuard(ssids)
                } else {
                    pendingWifiGuardSsids = ssids
                    if (!desiredRunning.get()) stopSelf()
                }
                return START_NOT_STICKY
            }
            ServiceController.ACTION_CLOSE_CONNECTIONS -> closeAllConnections()
            ServiceController.ACTION_CLEAR_CACHE -> handleClearCache(intent)
            ServiceController.ACTION_START -> {
                val config = intent.getStringExtra(ServiceController.EXTRA_CONFIG)
                val nodeName = intent.getStringExtra(ServiceController.EXTRA_NODE_NAME).orEmpty()
                if (config.isNullOrBlank()) {
                    failAndStop("没有可用的节点配置")
                    return START_NOT_STICKY
                }
                if (coreStarted && config == activeConfig) return START_STICKY
                queueStart(
                    config,
                    nodeName,
                    restart = false,
                    profileTags = ServiceController.readProfileTags(intent),
                )
            }
            else -> {
                if (!coreStarted) {
                    repository.loadActiveService()?.let { record ->
                        queueStart(
                            record.config,
                            record.nodeName,
                            restart = false,
                            profileTags = record.profileTags,
                        )
                    } ?: stopSelf()
                }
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
        stopping.set(true)
        lifecycleRequest.incrementAndGet()
        scope.cancel()
        val currentStatus = ConnectionStateBus.state.value.status
        if (currentStatus == VpnStatus.CONNECTING || currentStatus == VpnStatus.CONNECTED) {
            ConnectionStateBus.setDisconnected("VPN 服务已停止")
        }
        cleanupScope.launch {
            lifecycleMutex.withLock {
                shutdownCore()
            }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = super.onBind(intent)

    private fun queueStart(
        config: String,
        nodeName: String,
        restart: Boolean,
        profileTags: Map<String, String> = emptyMap(),
    ) {
        desiredRunning.set(true)
        stopping.set(false)
        profileTagsByProfileId = profileTags
        clearConnectionEvents()
        repository.saveActiveService(config, nodeName, profileTags)
        ConnectionStateBus.setConnecting(nodeName)
        startInForeground()
        val request = lifecycleRequest.incrementAndGet()
        scope.launch {
            lifecycleMutex.withLock {
                if (!isCurrentRequest(request) || !desiredRunning.get()) return@withLock
                val canReload = restart &&
                    coreStarted &&
                    commandServer != null &&
                    platform != null
                if (canReload) {
                    startCore(config, nodeName, request, reload = true)
                } else {
                    shutdownCore()
                    if (restart) delay(150)
                    if (!isCurrentRequest(request) || !desiredRunning.get()) return@withLock
                    startCore(config, nodeName, request, reload = false)
                }
            }
        }
    }

    private fun isCurrentRequest(request: Long): Boolean =
        request == lifecycleRequest.get() && !stopping.get()

    private suspend fun startCore(
        config: String,
        nodeName: String,
        request: Long,
        reload: Boolean,
    ) {
        try {
            val server = if (reload) {
                cancelLatencyTest("连接已变更，测速已取消")
                Libbox.checkConfig(config)
                readServiceConfig(config)
                updateProfileNames()
                commandServer ?: error("内核服务尚未初始化")
            } else {
                ensureSetup()
                Libbox.checkConfig(config)
                readServiceConfig(config)
                updateProfileNames()
                val androidPlatform = AndroidPlatform(this)
                platform = androidPlatform
                val newServer = Libbox.newCommandServer(this, androidPlatform)
                commandServer = newServer
                newServer.start()
                newServer
            }
            server.startOrReloadService(config, OverrideOptions())
            if (!isCurrentRequest(request)) {
                shutdownCore()
                return
            }
            activeConfig = config
            activeNodeName = nodeName
            coreStarted = true

            val interval = if (AppForegroundState.isForeground) 1_000L else 5_000L
            replaceStatusClient(interval)
            ConnectionStateBus.setConnected(nodeName)
            VpnNotification.update(this)
            startWifiGuard()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (!isCurrentRequest(request)) return
            val message = error.message ?: error.javaClass.simpleName
            if (reload) {
                Log.w(TAG, "VPN core reload failed, rebuilding service: $message")
                shutdownCore()
                if (!isCurrentRequest(request) || !desiredRunning.get()) return
                delay(150)
                if (!isCurrentRequest(request) || !desiredRunning.get()) return
                startCore(config, nodeName, request, reload = false)
            } else {
                Log.e(TAG, "VPN core start failed: $message")
                failAndStop(message)
            }
        }
    }

    private fun updateProfileNames() {
        val tags = profileTagsByProfileId
        profileNamesByTag = runCatching {
            repository.load().profiles.mapNotNull { profile ->
                tags[profile.id]?.let { tag -> tag to profile.name }
            }.toMap()
        }.getOrDefault(emptyMap())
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

    private fun replaceStatusClient(interval: Long) {
        activeStatusInterval = interval
        val oldClient = commandClient
        val handler = StatusHandler(interval)
        statusHandler = handler
        runCatching { oldClient?.disconnect() }
        val options = CommandClientOptions().apply {
            statusInterval = interval * 1_000_000L
            addCommand(Libbox.CommandStatus)
            addCommand(Libbox.CommandConnections)
            addCommand(Libbox.CommandLog)
        }
        val client = Libbox.newCommandClient(handler, options)
        commandClient = client
        client.connect()
    }

    private fun scheduleStatusClient(interval: Long, reason: String) {
        statusReconnectJob?.cancel()
        statusReconnectJob = scope.launch {
            var lastError = reason
            repeat(STATUS_RECONNECT_ATTEMPTS) { attempt ->
                if (!coreStarted || stopping.get()) return@launch
                if (attempt > 0) delay(STATUS_RECONNECT_DELAY_MS shl (attempt - 1))
                if (!coreStarted || stopping.get()) return@launch
                try {
                    replaceStatusClient(interval)
                    return@launch
                } catch (error: Throwable) {
                    lastError = error.message ?: reason
                }
            }
            failAndStop(lastError)
        }
    }

    private fun closeAllConnections() {
        if (!coreStarted || stopping.get()) return
        val client = commandClient ?: return
        scope.launch {
            runCatching { client.closeConnections() }
                .onFailure { error ->
                    Log.w(TAG, "Close all connections failed: ${error.message}")
                }
        }
    }

    private fun copyBundledRules(working: File) {
        val rules = File(working, "rules").apply { mkdirs() }
        val marker = File(working, BUNDLED_RULES_MARKER)
        val versionStamp = "${BuildConfig.VERSION_NAME}:${BuildConfig.CORE_SHA256}"
        val current = runCatching { marker.readText().trim() }.getOrNull()
        val allPresent = BUNDLED_RULES.all { (_, targetName) ->
            File(rules, targetName).let { it.isFile && it.length() > 0L }
        }
        if (current == versionStamp && allPresent) return

        BUNDLED_RULES.forEach { (assetName, targetName) ->
            val target = File(rules, targetName)
            val temporary = File(rules, "$targetName.tmp")
            try {
                assets.open("rules/$assetName").use { input ->
                    temporary.outputStream().use(input::copyTo)
                }
                try {
                    Files.move(
                        temporary.toPath(),
                        target.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(
                        temporary.toPath(),
                        target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                }
            } finally {
                if (temporary.exists()) temporary.delete()
            }
        }
        marker.writeText(versionStamp)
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
        repository.clearActiveService()
        val request = lifecycleRequest.incrementAndGet()
        ConnectionStateBus.setDisconnected(message)
        scope.launch {
            lifecycleMutex.withLock {
                if (request != lifecycleRequest.get()) return@withLock
                shutdownCore()
                if (request != lifecycleRequest.get() || desiredRunning.get()) {
                    return@withLock
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun failAndStop(message: String) {
        Log.e(TAG, "VPN stopped with error: $message")
        repository.clearActiveService()
        ConnectionStateBus.setError(message)
        runCatching { VpnNotification.update(this) }
        if (!stopping.getAndSet(true)) {
            desiredRunning.set(false)
            val request = lifecycleRequest.incrementAndGet()
            scope.launch {
                lifecycleMutex.withLock {
                    if (request != lifecycleRequest.get()) return@withLock
                    shutdownCore()
                    if (request != lifecycleRequest.get() || desiredRunning.get()) {
                        return@withLock
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
    }

    private fun shutdownCore() {
        stopWifiGuard()
        statusReconnectJob?.cancel()
        statusReconnectJob = null
        cancelLatencyTest("连接已断开，测速已取消")
        clashApiPort = 0
        clashApiSecret = ""
        AppNetworking.setMixedProxyPort(AppNetworking.DEFAULT_MIXED_PROXY_PORT)
        coreStarted = false
        runCatching { commandClient?.disconnect() }
        commandClient = null
        runCatching { commandServer?.closeService() }
        runCatching { commandServer?.close() }
        commandServer = null
        runCatching { platform?.close() }
        platform = null
        activeConfig = ""
        activeNodeName = ""
        profileNamesByTag = emptyMap()
        clearConnectionEvents()
    }

    private fun updateWifiGuard(ssids: Set<String>) {
        synchronized(wifiGuardLock) {
            blockedWifiSsids = ssids
            if (stopping.get() || !coreStarted) return
            if (ssids.isEmpty()) {
                unregisterWifiCallbackLocked()
                return
            }
            if (wifiNetworkCallback == null) {
                registerWifiCallbackLocked()
            }
        }
        checkWifiRule()
    }

    private fun cancelLatencyTest(message: String) {
        val wasRunning = latencyTestJob?.isActive == true
        latencyTestJob?.cancel()
        latencyTestJob = null
        if (wasRunning) {
            LatencyTestBus.fail(message)
        }
    }

    private fun handleClearCache(intent: Intent) {
        val receiver = IntentCompat.getParcelableExtra(
            intent,
            ServiceController.EXTRA_RESULT_RECEIVER,
            ResultReceiver::class.java,
        )
        scope.launch {
            var filesRemoved = 0
            var bytesFreed = 0L
            var errorMessage: String? = null
            lifecycleMutex.withLock {
                val request = lifecycleRequest.get()
                val resumeConfig = activeConfig
                val resumeNodeName = activeNodeName
                val shouldResume = coreStarted &&
                    desiredRunning.get() &&
                    !stopping.get() &&
                    ConnectionStateBus.state.value.status == VpnStatus.CONNECTED
                if (shouldResume) {
                    ConnectionStateBus.setConnecting(resumeNodeName)
                }
                shutdownCore()
                val result = runCatching {
                    CacheManager.clear(applicationContext)
                }.onFailure {
                    errorMessage = it.message ?: it.javaClass.simpleName
                }.getOrNull()
                if (result != null) {
                    filesRemoved = result.filesRemoved
                    bytesFreed = result.bytesFreed
                }
                if (shouldResume &&
                    request == lifecycleRequest.get() &&
                    desiredRunning.get() &&
                    !stopping.get()
                ) {
                    startCore(resumeConfig, resumeNodeName, request, reload = false)
                }
            }
            val data = Bundle().apply {
                putInt(ServiceController.EXTRA_CACHE_FILES_REMOVED, filesRemoved)
                putLong(ServiceController.EXTRA_CACHE_BYTES_FREED, bytesFreed)
                putString(ServiceController.EXTRA_CACHE_ERROR, errorMessage)
            }
            receiver?.send(0, data)
            if (!desiredRunning.get() && !coreStarted) {
                stopSelf()
            }
        }
    }

    private fun startWifiGuard() {
        val ssids = pendingWifiGuardSsids ?: repository.loadBlockedWifiSsids()
        pendingWifiGuardSsids = null
        updateWifiGuard(ssids)
    }

    private fun registerWifiCallbackLocked() {
        val connectivity = getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                checkWifiRule()
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    checkWifiRule(
                        WifiSsidReader.fromCapabilities(networkCapabilities)?.ssid,
                    )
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
    }

    private fun unregisterWifiCallbackLocked() {
        wifiNetworkCallback?.let { callback ->
            runCatching {
                getSystemService(ConnectivityManager::class.java)
                    .unregisterNetworkCallback(callback)
            }
        }
        wifiNetworkCallback = null
    }

    private fun checkWifiRule(ssid: String? = null) {
        if (stopping.get() || !coreStarted) return
        val blocked = blockedWifiSsids
        if (blocked.isEmpty()) return
        val current = ssid ?: currentWifiSsid() ?: return
        if (current in blocked) {
            stopCore("已连接 $current，VPN 已按 Wi-Fi 规则停止")
        }
    }

    private fun stopWifiGuard() {
        synchronized(wifiGuardLock) {
            blockedWifiSsids = emptySet()
            unregisterWifiCallbackLocked()
        }
    }

    private fun currentWifiSsid(): String? {
        return WifiSsidReader.currentSsid(this)
    }

    private fun readServiceConfig(config: String) {
        val root = JSONObject(config)
        val clashApi = root
            .getJSONObject("experimental")
            .getJSONObject("clash_api")
        clashApiPort = clashApi
            .getString("external_controller")
            .substringAfterLast(':')
            .toIntOrNull()
            ?: 0
        clashApiSecret = clashApi.optString("secret")
        val inbounds = root.optJSONArray("inbounds")
        if (inbounds != null) {
            for (index in 0 until inbounds.length()) {
                val inbound = inbounds.optJSONObject(index) ?: continue
                if (inbound.optString("tag") == "mixed-in") {
                    AppNetworking.setMixedProxyPort(
                        inbound.optInt(
                            "listen_port",
                            AppNetworking.DEFAULT_MIXED_PROXY_PORT,
                        ),
                    )
                    break
                }
            }
        }
    }

    private fun handleConnectionEvents(
        events: io.nekohasekai.libbox.ConnectionEvents,
    ) {
        if (!coreStarted || stopping.get()) return
        if (events.reset) connectionEvents.resetActive()
        val iterator = events.iterator()
        while (iterator.hasNext()) {
            val event = iterator.next()
            val eventType = event.type.toLong()
            val rawConnection = event.connection
            val id = event.id.orEmpty().trim()
                .ifBlank { rawConnection?.id.orEmpty().trim() }
            if (id.isEmpty()) continue
            when (eventType) {
                Libbox.ConnectionEventNew,
                Libbox.ConnectionEventUpdate -> {
                    val connection = rawConnection ?: continue
                    connectionEvents.upsert(
                        buildConnectionInfo(
                            connection = connection,
                            id = id,
                            connected = true,
                            closedAt = 0,
                        ),
                    )
                }
                Libbox.ConnectionEventClosed -> {
                    connectionEvents.close(
                        id = id,
                        closing = rawConnection?.let {
                            buildConnectionInfo(
                                connection = it,
                                id = id,
                                connected = false,
                                closedAt = event.closedAt,
                            )
                        },
                        closedAt = event.closedAt,
                    )
                }
            }
        }
        publishConnectionEvents()
    }

    private fun clearConnectionEvents() {
        synchronized(connectionsPublishLock) {
            connectionsPublishGeneration++
            connectionsPublishJob?.cancel()
            connectionsPublishJob = null
            lastConnectionsPublishAt = 0L
            connectionEvents.clear()
            ConnectionsBus.clear()
        }
    }

    private fun publishConnectionEvents() {
        val now = System.currentTimeMillis()
        synchronized(connectionsPublishLock) {
            val elapsed = now - lastConnectionsPublishAt
            if (lastConnectionsPublishAt == 0L || elapsed >= CONNECTIONS_PUBLISH_INTERVAL_MS) {
                lastConnectionsPublishAt = now
                ConnectionsBus.update(connectionEvents.snapshot())
                return
            }
            if (connectionsPublishJob?.isActive == true) return
            val generation = connectionsPublishGeneration
            val delayMs = CONNECTIONS_PUBLISH_INTERVAL_MS - elapsed
            connectionsPublishJob = scope.launch {
                delay(delayMs)
                synchronized(connectionsPublishLock) {
                    if (generation != connectionsPublishGeneration) return@synchronized
                    lastConnectionsPublishAt = System.currentTimeMillis()
                    ConnectionsBus.update(connectionEvents.snapshot())
                }
            }
        }
    }

    private fun buildConnectionInfo(
        connection: io.nekohasekai.libbox.Connection,
        id: String,
        connected: Boolean,
        closedAt: Long,
    ): ConnectionInfo {
        val chain = runCatching {
            buildList {
                val iterator = connection.chain()
                while (iterator.hasNext()) add(iterator.next())
            }
        }.getOrDefault(emptyList())
        val domain = connection.domain.orEmpty().trim()
        val destination = connection.destination.orEmpty().trim()
        val outbound = connection.outbound.orEmpty().trim()
        val uploadTotal = connection.uplinkTotal.coerceAtLeast(0)
        val downloadTotal = connection.downlinkTotal.coerceAtLeast(0)
        return ConnectionInfo(
            id = id,
            host = domain.ifBlank { destination }.ifBlank { "未知目标" },
            destination = destination,
            network = connection.network.orEmpty().trim(),
            protocol = connection.protocol.orEmpty().trim(),
            nodeName = ConnectionLabels.nodeName(
                outbound = outbound,
                chain = chain,
                activeNodeName = activeNodeName,
                profileNamesByTag = profileNamesByTag,
            ),
            uploadBytes = uploadTotal.takeIf { it > 0 }
                ?: connection.uplink.coerceAtLeast(0),
            downloadBytes = downloadTotal.takeIf { it > 0 }
                ?: connection.downlink.coerceAtLeast(0),
            createdAt = connection.createdAt,
            connected = connected,
            closedAt = closedAt.takeIf { it > 0 } ?: connection.closedAt,
            rule = connection.rule.orEmpty().trim(),
            direct = ConnectionLabels.isDirectOutbound(outbound, chain),
        )
    }

    private fun startLatencyTest() {
        val testState = LatencyTestBus.state.value
        val runId = testState.runId
        val profileIds = testState.expectedProfileIds.toList()
        if (profileIds.isEmpty()) {
            LatencyTestBus.fail("没有可测速的节点")
            return
        }
        latencyTestJob?.cancel()
        latencyTestJob = scope.launch {
            val queue = ConcurrentLinkedQueue(profileIds)
            val pendingResults = ConcurrentHashMap<String, Int>()
            val pendingErrors = ConcurrentHashMap<String, String>()
            fun flushPending() {
                val results = HashMap<String, Int>()
                pendingResults.keys.forEach { id ->
                    pendingResults.remove(id)?.let { value -> results[id] = value }
                }
                val errors = HashMap<String, String>()
                pendingErrors.keys.forEach { id ->
                    pendingErrors.remove(id)?.let { value -> errors[id] = value }
                }
                LatencyTestBus.updateBatch(runId, results, errors)
            }
            val flushJob = launch {
                while (isActive) {
                    delay(120)
                    flushPending()
                }
            }
            val workers = List(minOf(LATENCY_TEST_CONCURRENCY, profileIds.size)) {
                launch {
                    while (isActive) {
                        val profileId = queue.poll() ?: break
                        testProfileLatency(
                            profileId = profileId,
                            onSuccess = { delay -> pendingResults[profileId] = delay },
                            onFailure = { message -> pendingErrors[profileId] = message },
                        )
                    }
                }
            }
            workers.joinAll()
            flushJob.cancelAndJoin()
            flushPending()
            if (LatencyTestBus.state.value.runId == runId &&
                LatencyTestBus.state.value.running
            ) {
                LatencyTestBus.finish(runId)
            }
        }
    }

    private suspend fun testProfileLatency(
        profileId: String,
        onSuccess: (Int) -> Unit,
        onFailure: (String) -> Unit,
    ) {
        val port = clashApiPort
        val secret = clashApiSecret
        val tag = profileTagsByProfileId[profileId]
        if (tag.isNullOrBlank()) {
            onFailure("当前配置未包含该节点")
            return
        }
        if (port <= 0) {
            onFailure("本机测速接口尚未就绪")
            return
        }
        val encodedTag = URLEncoder.encode(tag, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        val encodedUrl = URLEncoder.encode(LATENCY_TEST_URL, StandardCharsets.UTF_8.name())
        val endpoint = URL(
            "http://127.0.0.1:$port/proxies/$encodedTag/delay" +
                "?url=$encodedUrl&timeout=5000",
        )
        val connection = endpoint.openConnection() as HttpURLConnection
        connection.connectTimeout = 6_000
        connection.readTimeout = 7_000
        connection.setRequestProperty("Authorization", "Bearer $secret")
        connection.setRequestProperty("Accept", "application/json")
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4 * 1024)
                while (output.size() <= MAX_LOCAL_CONTROL_RESPONSE_BYTES) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                }
                if (output.size() > MAX_LOCAL_CONTROL_RESPONSE_BYTES) {
                    error("本机测速接口响应过大")
                }
                output.toString(StandardCharsets.UTF_8.name())
            }.orEmpty()
            if (code in 200..299) {
                val delay = runCatching { JSONObject(body).optInt("delay") }.getOrDefault(0)
                if (delay > 0) {
                    onSuccess(delay)
                } else {
                    onFailure("未返回延迟")
                }
            } else {
                val message = runCatching {
                    JSONObject(body).optString("message")
                }.getOrNull().orEmpty().ifBlank { "HTTP $code" }
                onFailure(message)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            onFailure(error.message ?: error.javaClass.simpleName)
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
                scheduleStatusClient(
                    interval,
                    message.ifBlank { "内核状态连接已中断" },
                )
            }
        }

        override fun writeStatus(message: StatusMessage) {
            if (statusHandler !== this || stopping.get() || !coreStarted) return
            // Libbox reports per-interval byte deltas, not bytes per second.
            val intervalSeconds = (interval / 1_000L).coerceAtLeast(1L)
            val traffic = TrafficSnapshot(
                uplink = message.uplink.coerceAtLeast(0) / intervalSeconds,
                downlink = message.downlink.coerceAtLeast(0) / intervalSeconds,
            )
            ConnectionStateBus.updateTraffic(traffic)
        }

        override fun initializeClashMode(modeList: StringIterator, currentMode: String) = Unit

        override fun updateClashMode(newMode: String) = Unit

        override fun setDefaultLogLevel(level: Int) = Unit

        override fun clearLogs() = Unit

        override fun writeLogs(messageList: LogIterator) {
            while (messageList.hasNext()) {
                val entry = messageList.next()
                if (entry.level <= 3) {
                    Log.w("${TAG}-CORE", "${entry.level}: ${entry.message}")
                }
            }
        }

        override fun writeGroups(message: OutboundGroupIterator) = Unit

        override fun writeOutbounds(message: OutboundGroupItemIterator) = Unit

        override fun writeConnectionEvents(events: io.nekohasekai.libbox.ConnectionEvents) {
            if (statusHandler !== this || stopping.get() || !coreStarted) return
            handleConnectionEvents(events)
        }
    }

    private companion object {
        const val STATUS_RECONNECT_ATTEMPTS = 3
        const val STATUS_RECONNECT_DELAY_MS = 500L
        const val LATENCY_TEST_CONCURRENCY = 8
        const val LATENCY_TEST_URL = "https://www.gstatic.com/generate_204"
        const val MAX_LOCAL_CONTROL_RESPONSE_BYTES = 64 * 1024
        const val CONNECTIONS_PUBLISH_INTERVAL_MS = 250L
        const val TAG = "SBC-BOX"
        const val BUNDLED_RULES_MARKER = ".bundled-rules-version"
        val BUNDLED_RULES = listOf(
            "geosite-category-ads-all.srs" to "geosite-category-ads-all.srs",
            "geosite-cn.srs" to "geosite-cn.srs",
            "geosite-bilibili.srs" to "geosite-bilibili.srs",
            "geoip-cn.srs" to "geoip-cn.srs",
            "geosite-private.srs" to "geosite-private.srs",
            "geosite-microsoft@cn.srs" to "geosite-microsoft@cn.srs",
            "geosite-geolocation-!cn.srs" to "geosite-geolocation-!cn.srs",
            "builtin/youtube.srs" to "geosite-youtube.srs",
            "fakeipfilter-cn.json" to "fakeipfilter-cn.json",
            "fakeipfilter-!cn.json" to "fakeipfilter-!cn.json",
        )
    }
}
