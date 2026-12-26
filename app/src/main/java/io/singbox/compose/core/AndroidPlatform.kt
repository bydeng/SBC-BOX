package io.singbox.compose.core

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.IpPrefix
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.ProxyInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.net.VpnService
import androidx.annotation.RequiresApi
import io.nekohasekai.libbox.BridgeOptions
import io.nekohasekai.libbox.BridgeSession
import io.nekohasekai.libbox.ConnectionOwner
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.Int32Iterator
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.libbox.NeighborUpdateListener
import io.nekohasekai.libbox.NetworkInterface as LibboxNetworkInterface
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.Notification as LibboxNotification
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.PlatformUser
import io.nekohasekai.libbox.RoutePrefixIterator
import io.nekohasekai.libbox.ShellSession
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.Collections

class AndroidPlatform(
    private val service: SingBoxVpnService,
) : PlatformInterface {
    private val connectivity = service.getSystemService(ConnectivityManager::class.java)
    private val callbackThread = HandlerThread("sbc-network").apply { start() }
    private val handler = Handler(callbackThread.looper)
    private val monitorCallbacks =
        Collections.synchronizedMap(mutableMapOf<InterfaceUpdateListener, ConnectivityManager.NetworkCallback>())
    private val localDnsResolver = AndroidLocalDnsResolver {
        underlyingNetwork ?: findUnderlyingNetwork()
    }
    private var tunConnection: ParcelFileDescriptor? = null
    @Volatile
    private var underlyingNetwork: Network? = null

    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

    override fun autoDetectInterfaceControl(fd: Int) {
        check(service.protect(fd)) { "无法保护内核网络套接字" }
    }

    override fun openTun(options: TunOptions): Int {
        closeTun()
        val builder = service.Builder()
            .setSession("SBC-BOX")
            .setMtu(options.mtu.coerceIn(1280, 9000))
            .setBlocking(false)

        readRoutePrefixes(options.getInet4Address()).forEach {
            builder.addAddress(it.address, it.prefix)
        }
        readRoutePrefixes(options.getInet6Address()).forEach {
            builder.addAddress(it.address, it.prefix)
        }

        var routeCount = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (readRoutePrefixes(options.getInet4RouteAddress()) +
                readRoutePrefixes(options.getInet6RouteAddress())).forEach {
                builder.addRoute(it.address, it.prefix)
                routeCount++
            }
            val excludedRoutes = readRoutePrefixes(options.getInet4RouteExcludeAddress()) +
                readRoutePrefixes(options.getInet6RouteExcludeAddress())
            excludedRoutes.distinct().forEach { prefix ->
                runCatching {
                    builder.excludeRoute(
                        IpPrefix(
                            InetAddress.getByName(prefix.address),
                            prefix.prefix,
                        ),
                    )
                }
            }
        } else {
            // Before Android 13 excludeRoute is unavailable. libbox instead
            // supplies the already-split effective route ranges.
            (readRoutePrefixes(options.getInet4RouteRange()) +
                readRoutePrefixes(options.getInet6RouteRange())).forEach {
                builder.addRoute(it.address, it.prefix)
                routeCount++
            }
        }
        if (routeCount == 0) {
            builder.addRoute("0.0.0.0", 0)
            builder.addRoute("::", 0)
        }

        readStrings(options.getDNSServerAddress()).forEach {
            runCatching { builder.addDnsServer(it) }
        }

        val requestedIncluded = readStrings(options.getIncludePackage())
            .filter(String::isNotBlank)
        val excluded = readStrings(options.getExcludePackage())
            .filter(String::isNotBlank)
        if (requestedIncluded.isNotEmpty()) {
            val included = resolveVpnAllowedPackages(requestedIncluded, service.packageName)
            check(included.isNotEmpty()) { "白名单至少需要一个其他应用" }
            var addedCount = 0
            included.forEach { packageName ->
                try {
                    builder.addAllowedApplication(packageName)
                    addedCount++
                } catch (error: Exception) {
                    if (error !is android.content.pm.PackageManager.NameNotFoundException) {
                        throw IllegalStateException("无法将白名单应用加入 VPN：$packageName", error)
                    }
                }
            }
            check(addedCount > 0) { "白名单应用均已卸载，请重新选择" }
            // System/Mixed 栈的内核 TCP listener 以自身 uid 回包，需让自身流量进入 tun；出站套接字由 protect(fd) 绕过。
            builder.addAllowedApplication(service.packageName)
        } else {
            resolveVpnDisallowedPackages(excluded, service.packageName).forEach { packageName ->
                runCatching { builder.addDisallowedApplication(packageName) }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(isUnderlyingNetworkMetered())
            if (options.isHTTPProxyEnabled) {
                runCatching {
                    builder.setHttpProxy(
                        ProxyInfo.buildDirectProxy(
                            options.httpProxyServer,
                            options.httpProxyServerPort,
                        ),
                    )
                }
            }
        }
        underlyingNetwork?.let { builder.setUnderlyingNetworks(arrayOf(it)) }
        tunConnection = builder.establish()
            ?: throw IllegalStateException("VPN 建立失败，请检查其他 VPN 是否正在运行")
        return tunConnection!!.fd
    }

    override fun findConnectionOwner(
        ipProtocol: Int,
        sourceAddress: String,
        sourcePort: Int,
        destinationAddress: String,
        destinationPort: Int,
    ): ConnectionOwner {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            throw UnsupportedOperationException("系统版本不支持连接归属查询")
        }
        return findConnectionOwnerQ(
            ipProtocol,
            sourceAddress,
            sourcePort,
            destinationAddress,
            destinationPort,
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun findConnectionOwnerQ(
        ipProtocol: Int,
        sourceAddress: String,
        sourcePort: Int,
        destinationAddress: String,
        destinationPort: Int,
    ): ConnectionOwner {
        val uid = connectivity.getConnectionOwnerUid(
            ipProtocol,
            InetSocketAddress(sourceAddress, sourcePort),
            InetSocketAddress(destinationAddress, destinationPort),
        )
        check(uid >= 0) { "未找到连接所属应用" }
        val packages = service.packageManager.getPackagesForUid(uid).orEmpty().toList()
        return ConnectionOwner().apply {
            userId = uid
            userName = ""
            processPath = packages.firstOrNull().orEmpty()
            setAndroidPackageNames(StringArrayIterator(packages))
        }
    }

    @SuppressLint("MissingPermission")
    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        closeDefaultInterfaceMonitor(listener)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val capabilities = connectivity.getNetworkCapabilities(network)
                updateUnderlyingNetwork(listener, network, capabilities)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                if (underlyingNetwork == null || network == underlyingNetwork) {
                    updateUnderlyingNetwork(listener, network, networkCapabilities)
                }
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                if (network == underlyingNetwork) {
                    notifyInterface(listener, network)
                }
            }

            override fun onLost(network: Network) {
                if (underlyingNetwork == network) {
                    underlyingNetwork = null
                    handler.post {
                        runCatching {
                            listener.updateDefaultInterface("", -1, false, false)
                        }
                    }
                }
            }
        }
        // VALIDATED is a mutable capability and is rejected by requestNetwork /
        // registerBestMatchingNetworkCallback. It is checked in the callback.
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                connectivity.registerBestMatchingNetworkCallback(request, callback, handler)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                connectivity.requestNetwork(request, callback, handler)
            }
            else -> {
                connectivity.registerDefaultNetworkCallback(callback, handler)
            }
        }
        monitorCallbacks[listener] = callback
    }

    private fun updateUnderlyingNetwork(
        listener: InterfaceUpdateListener,
        network: Network,
        capabilities: NetworkCapabilities?,
    ) {
        if (capabilities == null ||
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        ) {
            return
        }
        underlyingNetwork = network
        runCatching { service.setUnderlyingNetworks(arrayOf(network)) }
        notifyInterface(listener, network, capabilities)
    }

    private fun isUnderlyingNetworkMetered(): Boolean {
        val network = underlyingNetwork
            ?: findUnderlyingNetwork()
            ?: return true
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return true
        return !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    @SuppressLint("MissingPermission")
    private fun findUnderlyingNetwork(): Network? =
        connectivity.allNetworks.firstOrNull { candidate ->
            val capabilities = connectivity.getNetworkCapabilities(candidate)
            capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        monitorCallbacks.remove(listener)?.let { callback ->
            runCatching { connectivity.unregisterNetworkCallback(callback) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun notifyInterface(
        listener: InterfaceUpdateListener,
        network: Network,
        capabilities: NetworkCapabilities? = connectivity.getNetworkCapabilities(network),
    ) {
        val linkProperties = connectivity.getLinkProperties(network) ?: return
        val interfaceName = interfaceName(linkProperties) ?: return
        val expensive = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false
        handler.post {
            runCatching {
                listener.updateDefaultInterface(interfaceName, networkIndex(interfaceName), expensive, false)
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun getInterfaces(): NetworkInterfaceIterator {
        val networkInterfaces = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        }.getOrDefault(emptyList())
        val interfaces = buildList {
            for (network in connectivity.allNetworks) {
                val capabilities = connectivity.getNetworkCapabilities(network) ?: continue
                if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
                val properties = connectivity.getLinkProperties(network) ?: continue
                val name = interfaceName(properties) ?: continue
                val networkInterface = networkInterfaces.firstOrNull { it.name == name } ?: continue
                if (!networkInterface.isUp || networkInterface.isLoopback) continue
                val addresses = networkInterface.interfaceAddresses.mapNotNull { interfaceAddress ->
                    interfaceAddress.address?.hostAddress?.let {
                        "$it/${interfaceAddress.networkPrefixLength}"
                    }
                }.filterNot { it.contains('%') }
                if (addresses.isEmpty()) continue
                val dns = properties.dnsServers.mapNotNull { it.hostAddress }
                val gateways = properties.routes
                    .filter { it.destination.prefixLength == 0 }
                    .mapNotNull { it.gateway }
                    .filterNot { it.isAnyLocalAddress }
                    .mapNotNull { it.hostAddress }
                    .distinct()
                val type = when {
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ->
                        Libbox.InterfaceTypeWIFI
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                        Libbox.InterfaceTypeCellular
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
                        Libbox.InterfaceTypeEthernet
                    else -> Libbox.InterfaceTypeOther
                }
                add(
                    LibboxNetworkInterface().apply {
                        index = networkInterface.index
                        mtu = runCatching { networkInterface.mtu }.getOrDefault(1500)
                        this.name = name
                        setAddresses(StringArrayIterator(addresses))
                        flags = flags(networkInterface)
                        this.type = type
                        setDNSServer(StringArrayIterator(dns))
                        setGateway(StringArrayIterator(gateways))
                        metered = !capabilities.hasCapability(
                            NetworkCapabilities.NET_CAPABILITY_NOT_METERED,
                        )
                    },
                )
            }
        }
        return NetworkIterator(interfaces)
    }

    override fun underNetworkExtension(): Boolean = false

    override fun underAppStore(): Boolean = false

    override fun includeAllNetworks(): Boolean = false

    override fun readWIFIState(): WIFIState? {
        val wifi = WifiSsidReader.current(service) ?: return null
        return Libbox.newWIFIState(wifi.ssid, wifi.bssid)
    }

    override fun clearDNSCache() = Unit

    override fun sendNotification(notification: LibboxNotification) {
        // The foreground service owns the persistent notification so it keeps one visual language.
    }

    override fun cancelNotification(identifier: String, typeID: Int) = Unit

    override fun startNeighborMonitor(listener: NeighborUpdateListener) = Unit

    override fun closeNeighborMonitor(listener: NeighborUpdateListener) = Unit

    override fun registerMyInterface(name: String) = Unit

    override fun usePlatformShell(): Boolean = false

    override fun checkPlatformShell() {
        throw UnsupportedOperationException("平台 Shell 未启用")
    }

    override fun openShellSession(
        user: PlatformUser?,
        command: String?,
        environ: StringIterator?,
        term: String?,
        rows: Int,
        cols: Int,
    ): ShellSession {
        throw UnsupportedOperationException("平台 Shell 未启用")
    }

    override fun lookupUser(username: String?): PlatformUser? = null

    override fun lookupSFTPServer(): String {
        throw UnsupportedOperationException("SFTP 服务未启用")
    }

    override fun readSystemSSHHostKey(): String {
        throw UnsupportedOperationException("系统 SSH 主机密钥未启用")
    }

    override fun tailscaleHostname(): String = ""

    override fun usePlatformBridge(): Boolean = false

    override fun createBridge(options: BridgeOptions?): BridgeSession {
        throw UnsupportedOperationException("桥接服务未启用")
    }

    override fun localDNSTransport(): LocalDNSTransport? = localDnsResolver

    fun close() {
        monitorCallbacks.keys.toList().forEach(::closeDefaultInterfaceMonitor)
        closeTun()
        handler.removeCallbacksAndMessages(null)
        callbackThread.quitSafely()
    }

    private fun closeTun() {
        runCatching { tunConnection?.close() }
        tunConnection = null
    }

    private fun interfaceName(properties: LinkProperties): String? {
        return properties.interfaceName ?: parseInterfaceName(properties.toString())
    }

    private fun parseInterfaceName(value: String): String? {
        return Regex("""InterfaceName:\s*([^\s,}]+)""")
            .find(value)?.groupValues?.getOrNull(1)
            ?.takeIf { it != "null" }
    }

    private fun networkIndex(name: String): Int =
        runCatching { NetworkInterface.getByName(name)?.index ?: -1 }.getOrDefault(-1)

    private fun flags(networkInterface: NetworkInterface): Int {
        var value = 0
        if (networkInterface.isUp) value = value or 0x1
        if (networkInterface.isLoopback) value = value or 0x8
        if (networkInterface.isPointToPoint) value = value or 0x10
        if (networkInterface.supportsMulticast()) value = value or 0x1000
        return value
    }

    private fun readStrings(iterator: StringIterator?): List<String> {
        if (iterator == null) return emptyList()
        return buildList {
            while (iterator.hasNext()) add(iterator.next())
        }
    }

    private data class Prefix(val address: String, val prefix: Int)

    private fun readRoutePrefixes(iterator: RoutePrefixIterator?): List<Prefix> {
        if (iterator == null) return emptyList()
        return buildList {
            while (iterator.hasNext()) {
                val item = iterator.next()
                add(Prefix(item.address(), item.prefix()))
            }
        }
    }

    private class NetworkIterator(
        private val values: List<LibboxNetworkInterface>,
    ) : NetworkInterfaceIterator {
        private var index = 0
        override fun hasNext(): Boolean = index < values.size
        override fun next(): LibboxNetworkInterface = values[index++]
    }

    private class StringArrayIterator(
        private val values: List<String>,
    ) : StringIterator {
        private var index = 0
        override fun hasNext(): Boolean = index < values.size
        override fun len(): Int = values.size - index
        override fun next(): String = values[index++]
    }
}

internal fun resolveVpnAllowedPackages(
    requested: List<String>,
    selfPackage: String,
): List<String> = requested
    .filter(String::isNotBlank)
    .filterNot { it == selfPackage }
    .distinct()

internal fun resolveVpnDisallowedPackages(
    requested: List<String>,
    selfPackage: String,
): List<String> = requested
    .filter(String::isNotBlank)
    .filterNot { it == selfPackage }
    .distinct()
