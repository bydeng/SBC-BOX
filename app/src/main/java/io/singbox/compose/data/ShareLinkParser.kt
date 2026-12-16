package io.singbox.compose.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.UUID

object ShareLinkParser {
    fun parseMany(content: String): List<ProxyProfile> {
        val trimmed = content.trim()
        if (trimmed.startsWith("{")) {
            return parseJsonMany(trimmed)
        }

        val directLines = trimmed.lineSequence()
            .map(String::trim)
            .filter { it.contains("://") }
            .filter { line ->
                val scheme = line.substringBefore("://").lowercase()
                scheme != "http" && scheme != "https" || isHttpProxyLink(line)
            }
            .toList()
        if (directLines.isNotEmpty()) {
            return parseLines(directLines)
        }

        val decoded = runCatching {
            String(decodeBase64(trimmed), StandardCharsets.UTF_8)
        }.getOrElse {
            throw IllegalArgumentException("没有识别到节点链接")
        }
        val subscriptionLines = decoded.lineSequence()
            .map(String::trim)
            .filter { it.contains("://") }
            .toList()
        require(subscriptionLines.isNotEmpty()) { "订阅内容中没有可用节点" }
        return parseLines(subscriptionLines)
    }

    private fun parseLines(lines: List<String>): List<ProxyProfile> {
        val parsed = mutableListOf<ProxyProfile>()
        var firstError: Throwable? = null
        lines.forEach { line ->
            runCatching { parse(line) }
                .onSuccess { parsed.add(it) }
                .onFailure { if (firstError == null) firstError = it }
        }
        if (parsed.isEmpty()) {
            throw IllegalArgumentException(
                firstError?.message ?: "订阅内容中没有可用节点",
                firstError,
            )
        }
        return parsed
    }

    fun parse(content: String): ProxyProfile {
        val link = content.trim()
        require(link.contains("://")) { "节点链接格式不正确" }
        val scheme = link.substringBefore("://").lowercase()
        return when (scheme) {
            "vless" -> parseVless(link)
            "vmess" -> parseVmess(link)
            "trojan" -> parseTrojan(link)
            "ss" -> parseShadowsocks(link)
            "socks", "socks5" -> parseSocks(link)
            "http", "https" -> parseHttp(link)
            "hysteria2", "hy2" -> parseHysteria2(link)
            "tuic" -> parseTuic(link)
            else -> throw IllegalArgumentException("暂不支持 $scheme 节点")
        }
    }

    fun isHttpsProxyLink(content: String): Boolean {
        val link = content.trim()
        if (link.isEmpty() || link.contains('\n') || link.contains('\r')) return false
        val uri = runCatching { URI(link) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) && isHttpProxyLink(uri)
    }

    private fun parseVless(link: String): ProxyProfile {
        val uri = URI(link)
        val uuid = uri.rawUserInfo?.decode().orEmpty()
        val host = uri.host ?: throw IllegalArgumentException("VLESS 缺少服务器地址")
        val port = uri.port.takeIf { it in 1..65535 }
            ?: throw IllegalArgumentException("VLESS 端口无效")
        val query = uri.queryParameters()
        val security = query["security"].orEmpty()
        val transport = query["type"].orEmpty().ifBlank { "tcp" }
        val outbound = JSONObject()
            .put("type", "vless")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("uuid", uuid)
        query["flow"]?.takeIf(String::isNotBlank)?.let { outbound.put("flow", it) }
        applyTls(outbound, security, query)
        applyTransport(outbound, transport, query)
        return profile(
            name = uri.rawFragment?.decode().orEmpty().ifBlank { "$host · VLESS" },
            type = ProxyType.VLESS,
            host = host,
            port = port,
            outbound = outbound,
            sourceUri = link,
        )
    }

    private fun parseVmess(link: String): ProxyProfile {
        val encoded = link.substringAfter("vmess://").substringBefore("#").trim()
        val payload = String(decodeBase64(encoded), StandardCharsets.UTF_8)
        val json = JSONObject(payload)
        val host = json.optString("add")
        val port = json.optInt("port")
        require(host.isNotBlank() && port in 1..65535) { "VMess 服务器或端口无效" }
        val query = mapOf(
            "host" to json.optString("host"),
            "path" to json.optString("path"),
            "serviceName" to json.optString("path"),
            "sni" to json.optString("sni").ifBlank { json.optString("host") },
            "fp" to json.optString("fp"),
            "alpn" to json.optString("alpn"),
        )
        val outbound = JSONObject()
            .put("type", "vmess")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("uuid", json.optString("id"))
            .put("security", json.optString("scy").ifBlank { "auto" })
            .put("alter_id", json.optInt("aid", 0))
        val tls = json.optString("tls")
        applyTls(outbound, if (tls == "tls") "tls" else "none", query)
        applyTransport(
            outbound,
            json.optString("net").ifBlank { "tcp" },
            query,
        )
        return profile(
            name = json.optString("ps").ifBlank { "$host · VMess" },
            type = ProxyType.VMESS,
            host = host,
            port = port,
            outbound = outbound,
            sourceUri = link,
        )
    }

    private fun parseTrojan(link: String): ProxyProfile {
        val uri = URI(link)
        val host = uri.host ?: throw IllegalArgumentException("Trojan 缺少服务器地址")
        val port = uri.port.takeIf { it in 1..65535 }
            ?: throw IllegalArgumentException("Trojan 端口无效")
        val query = uri.queryParameters()
        val outbound = JSONObject()
            .put("type", "trojan")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("password", uri.rawUserInfo?.decode().orEmpty())
        applyTls(outbound, query["security"].orEmpty().ifBlank { "tls" }, query)
        applyTransport(outbound, query["type"].orEmpty().ifBlank { "tcp" }, query)
        return profile(
            name = uri.rawFragment?.decode().orEmpty().ifBlank { "$host · Trojan" },
            type = ProxyType.TROJAN,
            host = host,
            port = port,
            outbound = outbound,
            sourceUri = link,
        )
    }

    private fun parseShadowsocks(link: String): ProxyProfile {
        val fragment = link.substringAfter("#", "").decode()
        val body = link.substringAfter("ss://").substringBefore("#")
        val atIndex = body.lastIndexOf('@')
        require(atIndex > 0) { "Shadowsocks 链接格式不正确" }
        val credentialText = body.substring(0, atIndex)
        val serverPart = body.substring(atIndex + 1).substringBefore("?")
        val hostPort = parseHostPort(serverPart)
        val credentials = if (credentialText.contains(':')) {
            credentialText.decode()
        } else {
            String(decodeBase64(credentialText), StandardCharsets.UTF_8)
        }
        val method = credentials.substringBefore(':')
        val password = credentials.substringAfter(':', "")
        val outbound = JSONObject()
            .put("type", "shadowsocks")
            .put("tag", "proxy")
            .put("server", hostPort.first)
            .put("server_port", hostPort.second)
            .put("method", method)
            .put("password", password)
        return profile(
            name = fragment.ifBlank { "${hostPort.first} · Shadowsocks" },
            type = ProxyType.SHADOWSOCKS,
            host = hostPort.first,
            port = hostPort.second,
            outbound = outbound,
            sourceUri = link,
        )
    }

    private fun parseSocks(link: String): ProxyProfile {
        val uri = URI(link)
        val host = uri.host ?: throw IllegalArgumentException("SOCKS 缺少服务器地址")
        val port = uri.port.takeIf { it in 1..65535 } ?: throw IllegalArgumentException("SOCKS 端口无效")
        val userInfo = uri.rawUserInfo?.decode().orEmpty()
        val outbound = JSONObject()
            .put("type", "socks")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("version", "5")
        if (userInfo.contains(':')) {
            outbound.put("username", userInfo.substringBefore(':'))
            outbound.put("password", userInfo.substringAfter(':'))
        }
        return profile(
            name = uri.rawFragment?.decode().orEmpty().ifBlank { "$host · SOCKS" },
            type = ProxyType.SOCKS,
            host = host,
            port = port,
            outbound = outbound,
            sourceUri = link,
        )
    }

    private fun parseHttp(link: String): ProxyProfile {
        val uri = URI(link)
        val host = uri.host ?: throw IllegalArgumentException("HTTP 缺少服务器地址")
        val port = when {
            uri.port in 1..65535 -> uri.port
            uri.port == -1 && uri.scheme.equals("https", ignoreCase = true) -> 443
            uri.port == -1 -> 80
            else -> throw IllegalArgumentException("HTTP 端口无效")
        }
        val userInfo = uri.rawUserInfo?.decode().orEmpty()
        val outbound = JSONObject()
            .put("type", "http")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
        if (userInfo.contains(':')) {
            outbound.put("username", userInfo.substringBefore(':'))
            outbound.put("password", userInfo.substringAfter(':'))
        }
        if (uri.scheme.equals("https", true)) {
            outbound.put("tls", JSONObject().put("enabled", true).put("server_name", host))
        }
        return profile(
            name = uri.rawFragment?.decode().orEmpty().ifBlank { "$host · HTTP" },
            type = ProxyType.HTTP,
            host = host,
            port = port,
            outbound = outbound,
            sourceUri = link,
        )
    }

    private fun parseHysteria2(link: String): ProxyProfile {
        val uri = URI(link)
        val host = uri.host ?: throw IllegalArgumentException("Hysteria2 缺少服务器地址")
        val port = uri.port.takeIf { it in 1..65535 }
            ?: throw IllegalArgumentException("Hysteria2 端口无效")
        val query = uri.queryParameters()
        val outbound = JSONObject()
            .put("type", "hysteria2")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("password", uri.rawUserInfo?.decode().orEmpty())
        val tls = JSONObject()
            .put("enabled", true)
            .put("server_name", query["sni"].orEmpty().ifBlank { host })
            .put("insecure", query["insecure"].isTrue())
        if (query["alpn"].isNullOrBlank().not()) {
            tls.put("alpn", JSONArray(query["alpn"]!!.split(',')))
        }
        outbound.put("tls", tls)
        if (query["obfs"].isNullOrBlank().not()) {
            outbound.put("obfs", JSONObject().put("type", query["obfs"]))
            query["obfs-password"]?.let { outbound.getJSONObject("obfs").put("password", it) }
        }
        return profile(
            name = uri.rawFragment?.decode().orEmpty().ifBlank { "$host · Hysteria2" },
            type = ProxyType.HYSTERIA2,
            host = host,
            port = port,
            outbound = outbound,
            sourceUri = link,
        )
    }

    private fun parseTuic(link: String): ProxyProfile {
        val uri = URI(link)
        val host = uri.host ?: throw IllegalArgumentException("TUIC 缺少服务器地址")
        val port = uri.port.takeIf { it in 1..65535 } ?: throw IllegalArgumentException("TUIC 端口无效")
        val userInfo = uri.rawUserInfo?.decode().orEmpty()
        val query = uri.queryParameters()
        val outbound = JSONObject()
            .put("type", "tuic")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("uuid", userInfo.substringBefore(':'))
            .put("password", userInfo.substringAfter(':', ""))
            .put("congestion_control", query["congestion_control"].orEmpty().ifBlank { "bbr" })
            .put("udp_relay_mode", query["udp_relay_mode"].orEmpty().ifBlank { "native" })
            .put(
                "tls",
                JSONObject()
                    .put("enabled", true)
                    .put("server_name", query["sni"].orEmpty().ifBlank { host })
                    .put("insecure", query["allow_insecure"].isTrue() || query["insecure"].isTrue())
                    .put("alpn", JSONArray(listOf("h3"))),
            )
        return profile(
            name = uri.rawFragment?.decode().orEmpty().ifBlank { "$host · TUIC" },
            type = ProxyType.TUIC,
            host = host,
            port = port,
            outbound = outbound,
            sourceUri = link,
        )
    }

    private fun parseJsonMany(content: String): List<ProxyProfile> {
        val root = JSONObject(content)
        if (root.has("outbounds")) {
            val array = root.getJSONArray("outbounds")
            val profiles = buildList {
                for (index in 0 until array.length()) {
                    val outbound = array.optJSONObject(index) ?: continue
                    val sanitized = runCatching {
                        OutboundSanitizer.sanitize(outbound)
                    }.getOrNull() ?: continue
                    add(jsonOutboundProfile(outbound, sanitized))
                }
            }
            require(profiles.isNotEmpty()) { "配置中没有可用的出站节点" }
            return profiles
        }
        if (root.has("server")) {
            val sanitized = runCatching { OutboundSanitizer.sanitize(root) }.getOrNull()
                ?: error("配置中的出站节点类型不受支持或字段无效")
            return listOf(jsonOutboundProfile(root, sanitized))
        }
        error("配置中没有可用的出站节点")
    }

    private fun jsonOutboundProfile(
        source: JSONObject,
        sanitized: SanitizedOutbound,
    ): ProxyProfile {
        return profile(
            name = source.optString("tag").ifBlank {
                "${sanitized.host} · ${sanitized.type.label}"
            },
            type = sanitized.type,
            host = sanitized.host,
            port = sanitized.port,
            outbound = sanitized.outbound.put("tag", "proxy"),
            sourceUri = null,
        )
    }

    private fun applyTls(
        outbound: JSONObject,
        security: String,
        query: Map<String, String>,
    ) {
        if (security.isBlank() || security == "none") return
        val tls = JSONObject()
            .put("enabled", true)
            .put("server_name", query["sni"].orEmpty().ifBlank {
                query["host"].orEmpty().ifBlank { outbound.optString("server") }
            })
            .put("insecure", query["allowInsecure"].isTrue() || query["insecure"].isTrue())
        query["alpn"]?.takeIf { it.isNotBlank() }?.let {
            tls.put("alpn", JSONArray(it.split(',')))
        }
        query["fp"]?.takeIf { it.isNotBlank() }?.let {
            tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", it))
        }
        if (security == "reality") {
            val reality = JSONObject()
                .put("enabled", true)
                .put("public_key", query["pbk"].orEmpty())
            query["sid"]?.let { reality.put("short_id", it) }
            tls.put("reality", reality)
        }
        outbound.put("tls", tls)
    }

    private fun applyTransport(
        outbound: JSONObject,
        transport: String,
        query: Map<String, String>,
    ) {
        val normalized = transport.lowercase()
        if (normalized == "tcp" || normalized == "none" || normalized.isBlank()) return
        val result = JSONObject().put(
            "type",
            when (normalized) {
                "httpupgrade" -> "httpupgrade"
                "http" -> "http"
                else -> normalized
            },
        )
        when (normalized) {
            "ws", "httpupgrade" -> {
                query["path"]?.takeIf { it.isNotBlank() }?.let { result.put("path", it) }
                val host = query["host"].orEmpty()
                if (host.isNotBlank()) {
                    result.put("headers", JSONObject().put("Host", host))
                }
            }
            "grpc" -> {
                result.put(
                    "service_name",
                    query["serviceName"].orEmpty().ifBlank { query["path"].orEmpty() },
                )
            }
            "http" -> {
                query["host"]?.takeIf { it.isNotBlank() }?.let {
                    result.put("host", JSONArray(it.split(',')))
                }
                query["path"]?.takeIf { it.isNotBlank() }?.let { result.put("path", it) }
            }
        }
        outbound.put("transport", result)
    }

    private fun profile(
        name: String,
        type: ProxyType,
        host: String,
        port: Int,
        outbound: JSONObject,
        sourceUri: String?,
    ): ProxyProfile = ProxyProfile(
        id = UUID.randomUUID().toString(),
        name = name,
        type = type,
        host = host,
        port = port,
        outbound = outbound.toString(),
        sourceUri = sourceUri,
    )

    private fun parseHostPort(value: String): Pair<String, Int> {
        val cleaned = value.substringBefore('/')
        val portText = cleaned.substringAfterLast(':', "")
        val port = portText.toIntOrNull()?.takeIf { it in 1..65535 }
            ?: throw IllegalArgumentException("服务器端口无效")
        val host = cleaned.substringBeforeLast(':').removePrefix("[").removeSuffix("]")
        require(host.isNotBlank()) { "服务器地址为空" }
        return host to port
    }

    private fun isHttpProxyLink(line: String): Boolean {
        val uri = runCatching { URI(line.trim()) }.getOrNull() ?: return false
        return isHttpProxyLink(uri)
    }

    private fun isHttpProxyLink(uri: URI): Boolean {
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false
        if (uri.host.isNullOrBlank()) return false
        val explicitPort = uri.port in 1..65535
        if (uri.port != -1 && !explicitPort) return false
        val hasPath = !uri.rawPath.isNullOrBlank() && uri.rawPath != "/"
        if (hasPath) return false
        return explicitPort || uri.rawUserInfo != null
    }

    private fun URI.queryParameters(): Map<String, String> {
        val query = rawQuery ?: return emptyMap()
        return query.split('&').mapNotNull { item ->
            if (item.isBlank() || item.contains('=').not()) return@mapNotNull null
            item.substringBefore('=').decode() to item.substringAfter('=').decode()
        }.toMap()
    }

    private fun String.decode(): String =
        runCatching {
            // URI components use percent encoding; a literal '+' must not be
            // converted to a space or credentials containing '+' break.
            URLDecoder.decode(replace("+", "%2B"), StandardCharsets.UTF_8.name())
        }.getOrDefault(this)

    private fun String?.isTrue(): Boolean =
        this == "1" || this.equals("true", ignoreCase = true)

    private fun decodeBase64(value: String): ByteArray {
        val normalized = value
            .replace('-', '+')
            .replace('_', '/')
            .replace("\n", "")
            .replace("\r", "")
            .trim()
        val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
        return runCatching { Base64.getDecoder().decode(padded) }
            .getOrElse { Base64.getMimeDecoder().decode(padded) }
    }
}
