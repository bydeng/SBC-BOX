package io.singbox.compose.data

import org.json.JSONArray
import org.json.JSONObject

data class SanitizedOutbound(
    val outbound: JSONObject,
    val type: ProxyType,
    val host: String,
    val port: Int,
    val domainStrategy: String? = null,
)

/**
 * Rebuilds imported outbound objects from an explicit allowlist instead of
 * forwarding arbitrary sing-box configuration supplied by a subscription.
 */
object OutboundSanitizer {
    private const val CACHE_CAPACITY = 512

    private data class CachedOutbound(
        val json: String,
        val type: ProxyType,
        val host: String,
        val port: Int,
        val domainStrategy: String?,
    )

    private val cache = object : LinkedHashMap<String, CachedOutbound>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CachedOutbound>?,
        ): Boolean = size > CACHE_CAPACITY
    }

    private val commonFields = setOf(
        "type",
        "tag",
        "server",
        "server_port",
        "connect_timeout",
        "tcp_fast_open",
        "tcp_multi_path",
        "udp_fragment",
    )

    private val protocolDefinitions = mapOf(
        "vless" to (
            ProxyType.VLESS to setOf("uuid", "flow", "packet_encoding", "network")
            ),
        "vmess" to (
            ProxyType.VMESS to setOf(
                "uuid",
                "security",
                "alter_id",
                "global_padding",
                "authenticated_length",
                "packet_encoding",
                "network",
            )
            ),
        "trojan" to (ProxyType.TROJAN to setOf("password", "network")),
        "shadowsocks" to (
            ProxyType.SHADOWSOCKS to setOf(
                "method",
                "password",
                "network",
                "udp_over_tcp",
            )
            ),
        "socks" to (
            ProxyType.SOCKS to setOf(
                "version",
                "username",
                "password",
                "network",
                "udp_over_tcp",
            )
            ),
        "http" to (
            ProxyType.HTTP to setOf("username", "password", "path")
            ),
        "hysteria2" to (
            ProxyType.HYSTERIA2 to setOf(
                "password",
                "up_mbps",
                "down_mbps",
                "server_ports",
                "hop_interval",
                "hop_interval_max",
                "network",
                "bbr_profile",
                "brutal_debug",
                "disable_chrome_parrot",
                "idle_timeout",
                "keep_alive_period",
                "stream_receive_window",
                "connection_receive_window",
                "max_concurrent_streams",
                "initial_packet_size",
                "disable_path_mtu_discovery",
            )
            ),
        "tuic" to (
            ProxyType.TUIC to setOf(
                "uuid",
                "password",
                "congestion_control",
                "udp_relay_mode",
                "udp_over_stream",
                "zero_rtt_handshake",
                "heartbeat",
                "network",
                "idle_timeout",
                "keep_alive_period",
                "stream_receive_window",
                "connection_receive_window",
                "max_concurrent_streams",
                "initial_packet_size",
                "disable_path_mtu_discovery",
            )
            ),
    )

    private val tlsFields = setOf(
        "enabled",
        "disable_sni",
        "server_name",
        "insecure",
        "alpn",
        "min_version",
        "max_version",
        "certificate",
        "certificate_public_key_sha256",
        "client_certificate",
        "client_key",
        "fragment",
        "fragment_fallback_delay",
        "record_fragment",
        "handshake_timeout",
    )

    private val transportFields = setOf(
        "type",
        "path",
        "host",
        "service_name",
        "method",
        "idle_timeout",
        "ping_timeout",
        "permit_without_stream",
        "max_early_data",
        "early_data_header_name",
    )

    private val allowedTransportTypes = setOf(
        "http",
        "ws",
        "httpupgrade",
        "grpc",
        "quic",
    )

    private val tlsProtocols = setOf("vless", "vmess", "trojan", "http", "hysteria2", "tuic")
    private val transportProtocols = setOf("vless", "vmess", "trojan")
    private val multiplexProtocols = setOf("vless", "vmess", "trojan", "shadowsocks")
    private val udpOverTcpProtocols = setOf("shadowsocks", "socks")
    private val domainStrategies = setOf(
        "prefer_ipv4",
        "prefer_ipv6",
        "ipv4_only",
        "ipv6_only",
    )

    fun sanitize(value: JSONObject): SanitizedOutbound {
        val typeName = value.optString("type").trim().lowercase()
        val definition = protocolDefinitions[typeName]
            ?: throw IllegalArgumentException("不支持的出站节点类型：${typeName.ifBlank { "unknown" }}")
        val (proxyType, protocolFields) = definition
        val host = value.optString("server").trim()
        val port = value.optInt("server_port")
        require(host.isNotBlank()) { "节点缺少服务器地址" }
        require(port in 1..65535) { "节点端口无效" }

        val sanitized = JSONObject()
        copyFields(value, sanitized, commonFields + protocolFields)
        sanitized.put("type", typeName)
        sanitized.put("server", host)
        sanitized.put("server_port", port)
        val domainStrategy = value.requestedDomainStrategy()
        if (domainStrategy != null) {
            sanitized.put(
                "domain_resolver",
                JSONObject()
                    .put("server", "dns-bootstrap")
                    .put("strategy", domainStrategy),
            )
        }

        if (typeName in tlsProtocols) {
            sanitizeTls(value.optJSONObject("tls"))?.let { sanitized.put("tls", it) }
        }
        if (typeName in transportProtocols) {
            sanitizeTransport(value.optJSONObject("transport"))?.let {
                sanitized.put("transport", it)
            }
        }
        if (typeName in multiplexProtocols) {
            sanitizeMultiplex(value.optJSONObject("multiplex"))?.let {
                sanitized.put("multiplex", it)
            }
        }
        if (typeName == "hysteria2") {
            sanitizeObfs(value.optJSONObject("obfs"))?.let { sanitized.put("obfs", it) }
        }
        if (typeName == "http") {
            sanitizeHeaders(value.optJSONObject("headers"))?.let {
                sanitized.put("headers", it)
            }
        }
        if (typeName in udpOverTcpProtocols) {
            when (val udpOverTcp = value.opt("udp_over_tcp")) {
                is JSONObject -> sanitizeUdpOverTcp(udpOverTcp)?.let {
                    sanitized.put("udp_over_tcp", it)
                }
                true -> sanitized.put(
                    "udp_over_tcp",
                    JSONObject().put("enabled", true),
                )
            }
        }
        return SanitizedOutbound(
            outbound = sanitized,
            type = proxyType,
            host = host,
            port = port,
            domainStrategy = domainStrategy,
        )
    }

    /**
     * Caches the sanitized result per raw outbound JSON so repeated config
     * builds do not re-parse and re-validate every node. Each call returns an
     * independent [SanitizedOutbound] whose JSON object can be mutated safely.
     */
    fun sanitizeCached(rawOutbound: String): SanitizedOutbound = synchronized(cache) {
        val cached = cache[rawOutbound]
        if (cached != null) return@synchronized cached.toResult()
        val sanitized = sanitize(JSONObject(rawOutbound))
        val entry = CachedOutbound(
            json = sanitized.outbound.toString(),
            type = sanitized.type,
            host = sanitized.host,
            port = sanitized.port,
            domainStrategy = sanitized.domainStrategy,
        )
        cache[rawOutbound] = entry
        entry.toResult()
    }

    private fun CachedOutbound.toResult(): SanitizedOutbound = SanitizedOutbound(
        outbound = JSONObject(json),
        type = type,
        host = host,
        port = port,
        domainStrategy = domainStrategy,
    )

    private fun JSONObject.requestedDomainStrategy(): String? {
        val legacy = optString("domain_strategy").trim()
        if (legacy in domainStrategies) return legacy
        return optJSONObject("domain_resolver")
            ?.optString("strategy")
            ?.trim()
            ?.takeIf { it in domainStrategies }
    }

    private fun sanitizeTls(source: JSONObject?): JSONObject? {
        if (source == null) return null
        val result = JSONObject()
        copyFields(source, result, tlsFields)
        source.optJSONObject("utls")?.let { utls ->
            val safeUtls = JSONObject()
            copyFields(utls, safeUtls, setOf("enabled", "fingerprint"))
            if (safeUtls.length() > 0) result.put("utls", safeUtls)
        }
        source.optJSONObject("reality")?.let { reality ->
            val safeReality = JSONObject()
            copyFields(
                reality,
                safeReality,
                setOf("enabled", "public_key", "short_id"),
            )
            if (safeReality.length() > 0) result.put("reality", safeReality)
        }
        return result.takeIf { it.length() > 0 }
    }

    private fun sanitizeTransport(source: JSONObject?): JSONObject? {
        if (source == null) return null
        val type = source.optString("type").trim().lowercase()
        if (type !in allowedTransportTypes) {
            throw IllegalArgumentException("不支持的传输方式：${type.ifBlank { "unknown" }}")
        }
        val result = JSONObject()
        copyFields(source, result, transportFields)
        result.put("type", type)
        sanitizeHeaders(source.optJSONObject("headers"))?.let {
            result.put("headers", it)
        }
        return result
    }

    private fun sanitizeMultiplex(source: JSONObject?): JSONObject? {
        if (source == null) return null
        val result = JSONObject()
        copyFields(
            source,
            result,
            setOf(
                "enabled",
                "protocol",
                "max_connections",
                "min_streams",
                "max_streams",
                "padding",
            ),
        )
        sanitizeBrutal(source.optJSONObject("brutal"))?.let {
            result.put("brutal", it)
        }
        return result.takeIf { it.length() > 0 }
    }

    private fun sanitizeBrutal(source: JSONObject?): JSONObject? {
        if (source == null) return null
        val result = JSONObject()
        copyFields(source, result, setOf("enabled", "up_mbps", "down_mbps"))
        return result.takeIf { it.length() > 0 }
    }

    private fun sanitizeUdpOverTcp(source: JSONObject?): JSONObject? {
        if (source == null) return null
        val result = JSONObject()
        copyFields(source, result, setOf("enabled", "version"))
        return result.takeIf { it.length() > 0 }
    }

    private fun sanitizeObfs(source: JSONObject?): JSONObject? {
        if (source == null) return null
        val result = JSONObject()
        copyFields(source, result, setOf("type", "password"))
        return result.takeIf { it.length() > 0 }
    }

    private fun sanitizeHeaders(source: JSONObject?): JSONObject? {
        if (source == null) return null
        val result = JSONObject()
        val keys = source.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = source.opt(key)
            if (value is String || value is Number || value is Boolean) {
                result.put(key, value)
            }
        }
        return result.takeIf { it.length() > 0 }
    }

    private fun copyFields(source: JSONObject, target: JSONObject, fields: Set<String>) {
        fields.forEach { field ->
            if (!source.has(field) || source.isNull(field)) return@forEach
            when (field) {
                "headers",
                "brutal",
                "udp_over_tcp",
                "peers",
                "obfs",
                "tls",
                "transport",
                "multiplex",
                "utls",
                "reality",
                -> Unit
                else -> sanitizeScalarValue(source.opt(field))?.let { target.put(field, it) }
            }
        }
    }

    private fun sanitizeScalarValue(value: Any?): Any? = when (value) {
        is String, is Number, is Boolean -> value
        is JSONArray -> sanitizePrimitiveArray(value)
        else -> null
    }

    private fun sanitizePrimitiveArray(source: JSONArray): JSONArray? {
        val result = JSONArray()
        for (index in 0 until source.length()) {
            when (val value = source.opt(index)) {
                is String, is Number, is Boolean -> result.put(value)
                else -> return null
            }
        }
        return result
    }

}
