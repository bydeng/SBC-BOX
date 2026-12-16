package io.singbox.compose.core

import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ConnectionInfo(
    val id: String,
    val host: String,
    val destination: String,
    val network: String,
    val protocol: String,
    val nodeName: String,
    val uploadBytes: Long,
    val downloadBytes: Long,
    val createdAt: Long,
    val connected: Boolean = true,
    val closedAt: Long = 0,
    val rule: String = "",
    val direct: Boolean = false,
)

data class ConnectionsSnapshot(
    val connections: List<ConnectionInfo> = emptyList(),
) {
    val activeConnections: List<ConnectionInfo>
        get() = connections.filter { it.connected }

    val closedConnections: List<ConnectionInfo>
        get() = connections.filterNot { it.connected }

    val activeUploadBytes: Long
        get() = activeConnections.sumOf { it.uploadBytes }

    val activeDownloadBytes: Long
        get() = activeConnections.sumOf { it.downloadBytes }
}

object ConnectionsBus {
    private val mutableState = MutableStateFlow(ConnectionsSnapshot())
    val state = mutableState.asStateFlow()

    fun update(connections: List<ConnectionInfo>) {
        mutableState.value = ConnectionsSnapshot(
            connections = connections.sortedWith(
                compareByDescending<ConnectionInfo> { it.connected }
                    .thenByDescending { if (it.connected) it.createdAt else it.closedAt }
                    .thenBy { it.host },
            ),
        )
    }

    fun clear() {
        mutableState.value = ConnectionsSnapshot()
    }
}

class ConnectionEventTracker(
    private val maxClosedConnections: Int = 50,
) {
    private val lock = Any()
    private val active = LinkedHashMap<String, ConnectionInfo>()
    private val closed = ArrayDeque<ConnectionInfo>()

    init {
        require(maxClosedConnections > 0)
    }

    fun upsert(connection: ConnectionInfo) {
        synchronized(lock) {
            val current = connection.copy(connected = true, closedAt = 0)
            val previous = active[current.id]
            active[current.id] = if (previous == null) {
                current
            } else {
                current.copy(
                    uploadBytes = maxOf(previous.uploadBytes, current.uploadBytes),
                    downloadBytes = maxOf(previous.downloadBytes, current.downloadBytes),
                    createdAt = previous.createdAt.takeIf { it > 0 } ?: current.createdAt,
                )
            }
        }
    }

    fun close(
        id: String,
        closing: ConnectionInfo? = null,
        closedAt: Long = 0,
    ) {
        if (id.isBlank()) return
        synchronized(lock) {
            val previous = active.remove(id)
            val fromEvent = closing?.copy(
                id = id,
                connected = false,
                closedAt = closedAt.takeIf { it > 0 } ?: closing.closedAt,
            )
            val base = previous ?: fromEvent ?: return
            val finalized = base.copy(
                host = fromEvent?.host
                    ?.takeIf { it.isNotBlank() && it != "未知目标" }
                    ?: base.host,
                destination = fromEvent?.destination.orEmpty().ifBlank { base.destination },
                network = fromEvent?.network.orEmpty().ifBlank { base.network },
                protocol = fromEvent?.protocol.orEmpty().ifBlank { base.protocol },
                nodeName = fromEvent?.nodeName.orEmpty().ifBlank { base.nodeName },
                rule = fromEvent?.rule.orEmpty().ifBlank { base.rule },
                direct = fromEvent?.direct ?: base.direct,
                uploadBytes = maxOf(base.uploadBytes, fromEvent?.uploadBytes ?: 0),
                downloadBytes = maxOf(base.downloadBytes, fromEvent?.downloadBytes ?: 0),
                connected = false,
                closedAt = closedAt.takeIf { it > 0 }
                    ?: fromEvent?.closedAt
                    ?: System.currentTimeMillis(),
            )
            closed.removeAll { it.id == id }
            closed.addFirst(finalized)
            while (closed.size > maxClosedConnections) {
                closed.removeLast()
            }
        }
    }

    fun resetActive() {
        synchronized(lock) {
            active.clear()
        }
    }

    fun snapshot(): List<ConnectionInfo> = synchronized(lock) {
        active.values.toList() + closed.toList()
    }

    fun clear() {
        synchronized(lock) {
            active.clear()
            closed.clear()
        }
    }
}

object ConnectionLabels {
    private val ruleSetTagPattern =
        Regex("""rule_set=\[([^\]]+)]|rule_set=([^\s]+)""")
    private val builtInRuleNames = mapOf(
        "dns-not-cn" to "国外网站",
        "cn-domain" to "中国大陆域名",
        "cn-ip" to "中国大陆 IP",
        "bilibili" to "哔哩哔哩直连",
        "youtube" to "YouTube QUIC 拦截",
        "ads" to "广告拦截",
        "dns-private" to "局域网直连",
        "dns-ms-cn" to "Microsoft 国内",
        "dns-apple-cn" to "Apple 国内",
        "dns-steam-cn" to "Steam 国内",
        "dns-fake-cn" to "DNS 国内",
        "dns-fake-foreign" to "DNS 国外",
        "custom-builtinai" to "AI",
        "custom-builtinyoutube" to "YouTube",
        "custom-builtingoogle" to "Google",
        "custom-builtingithub" to "GitHub",
        "custom-builtinonedrive" to "OneDrive",
        "custom-builtinmicrosoft" to "Microsoft",
        "custom-builtinapple" to "Apple",
        "custom-builtintelegramdomain" to "Telegram 域名",
        "custom-builtinsteam" to "Steam",
        "custom-builtintelegram" to "Telegram IP",
    )

    fun nodeName(
        outbound: String,
        chain: List<String>,
        activeNodeName: String,
        profileNamesByTag: Map<String, String>,
    ): String {
        val candidates = (listOf(outbound) + chain)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        candidates.forEach { tag ->
            when {
                tag == "proxy" -> return activeNodeName.ifBlank { "当前节点" }
                tag == "direct" -> return "直连"
                tag == "block" -> return "拦截"
                tag in profileNamesByTag -> return profileNamesByTag.getValue(tag)
            }
        }
        return when {
            "direct" in candidates -> "直连"
            "proxy" in candidates -> activeNodeName.ifBlank { "当前节点" }
            else -> "当前节点"
        }
    }

    fun isDirectOutbound(outbound: String, chain: List<String>): Boolean =
        (listOf(outbound) + chain).any { it.trim() == "direct" }

    fun ruleName(
        rule: String,
        customRuleNamesByTag: Map<String, String> = emptyMap(),
    ): String {
        val raw = rule.trim()
        if (raw.isBlank() || raw.equals("final", ignoreCase = true)) return "默认路由"

        val tags = ruleSetTagPattern.findAll(raw)
            .flatMap { match ->
                val value = match.groupValues[1].ifBlank { match.groupValues[2] }
                value.split(Regex("\\s+")).asSequence()
            }
            .map { it.trim().trim('[', ']') }
            .filter { it.isNotBlank() }
            .toList()
        tags.forEach { tag ->
            customRuleNamesByTag[tag]?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        tags.forEach { tag ->
            builtInRuleNames[tag]?.let { return it }
            if (tag.startsWith("custom-")) {
                return tag.removePrefix("custom-").ifBlank { "自定义规则" }
            }
            if (tag.isNotBlank()) return tag
        }

        return when {
            raw.contains("protocol=dns") || raw.contains("port=53") -> "DNS 劫持"
            raw.contains("protocol=quic") || raw.contains("port=853") -> "QUIC 拦截"
            raw.contains("ip_is_private=true") -> "局域网直连"
            raw.contains("8.218.1.244") -> "DNS 直连"
            raw.contains("network=icmp") -> "ICMP"
            raw.contains("inbound=mixed-in") -> "本机代理"
            raw.contains("bilibili.com") ||
                raw.contains("hdslb.com") ||
                raw.contains("szbdyd.com") ||
                raw.contains("b23.tv") -> "哔哩哔哩直连"
            raw.contains("browserleaks.com") ||
                raw.contains("github.com") ||
                raw.contains("githubusercontent.com") -> "强制代理"
            raw.contains("googleapis.com") ||
                raw.contains("play.google.com") -> "Google Play"
            raw.contains("domain_suffix=") -> when {
                raw.contains("localhost") ||
                    raw.contains("home.arpa") ||
                    raw.contains("localdomain") -> "局域网直连"
                else -> "域名规则"
            }
            raw.contains("domain_keyword=") || raw.contains("domain=") -> "域名规则"
            raw.contains("ip_cidr=") -> "IP 规则"
            raw.contains("port=") -> "端口规则"
            raw.contains("network=") -> "网络规则"
            else -> "其他规则"
        }
    }

    fun formatBytes(bytes: Long): String {
        val value = bytes.coerceAtLeast(0)
        if (value < 1024) return "$value B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var scaled = value.toDouble()
        var unitIndex = -1
        while (scaled >= 1024 && unitIndex < units.lastIndex) {
            scaled /= 1024
            unitIndex++
        }
        return if (scaled >= 100) {
            String.format(Locale.US, "%.0f %s", scaled, units[unitIndex])
        } else {
            String.format(Locale.US, "%.1f %s", scaled, units[unitIndex])
        }
    }
}
