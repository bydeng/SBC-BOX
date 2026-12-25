package io.singbox.compose.data

import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

data class ExitIpInfo(
    val ip: String,
    val countryCode: String,
    val countryName: String,
    val asn: String,
    val isp: String,
) {
    val maskedIp: String
        get() {
            val v4 = ip.split('.')
            if (v4.size == 4) return "${v4[0]}.${v4[1]}.${v4[2]}.•"
            val v6 = ip.split(':')
            if (v6.size >= 4) return "${v6.take(4).joinToString(":")}:•"
            return if (ip.length > 4) "${ip.take(ip.length / 2)}•" else "•"
        }
}

sealed interface IpLookupState {
    val routeKey: String?

    data object Idle : IpLookupState {
        override val routeKey: String? = null
    }

    data class Loading(override val routeKey: String) : IpLookupState

    data class Ready(
        val info: ExitIpInfo,
        override val routeKey: String = "",
    ) : IpLookupState

    data class Failed(
        val message: String,
        override val routeKey: String = "",
    ) : IpLookupState

    fun forRoute(currentRouteKey: String): IpLookupState = when (this) {
        Idle -> this
        is Loading -> if (routeKey == currentRouteKey) this else Idle
        is Ready -> if (routeKey == currentRouteKey) this else Idle
        is Failed -> if (routeKey == currentRouteKey) this else Idle
    }
}

private data class ExitIpProvider(
    val url: String,
    val parse: (JSONObject) -> ExitIpInfo,
)

object NetworkInsights {
    const val EXIT_IP_URL = "https://ipwho.is/"
    const val IPINFO_URL = "https://ipinfo.io/json"
    const val GEOJS_URL = "https://get.geojs.io/v1/ip/geo.json"

    private val client: NetworkClient = HttpFetcher.create()
    private val ipGeneration = AtomicLong(0)
    private val providers = listOf(
        ExitIpProvider(EXIT_IP_URL, ::parseIpWhoIsResponse),
        ExitIpProvider(IPINFO_URL, ::parseIpInfoIoResponse),
        ExitIpProvider(GEOJS_URL, ::parseGeoJsResponse),
    )

    private val mutableIpState = MutableStateFlow<IpLookupState>(IpLookupState.Idle)
    val ipState: StateFlow<IpLookupState> = mutableIpState.asStateFlow()

    fun clearExitIp() {
        ipGeneration.incrementAndGet()
        mutableIpState.value = IpLookupState.Idle
    }

    suspend fun refreshExitIp(routeKey: String, force: Boolean = false) {
        val current = mutableIpState.value
        if (!force) {
            if (current is IpLookupState.Ready && current.routeKey == routeKey) return
            if (current is IpLookupState.Loading && current.routeKey == routeKey) return
        }
        val generation = ipGeneration.incrementAndGet()
        mutableIpState.value = IpLookupState.Loading(routeKey)
        try {
            val startedAt = System.nanoTime()
            for (round in 0 until 2) {
                var lastError: Exception? = null
                for (provider in providers) {
                    if (ipGeneration.get() != generation) return
                    try {
                        val json = client.getJson(
                            HttpRequestSpec(
                                url = provider.url,
                                connectTimeoutMs = 6_000,
                                readTimeoutMs = 6_000,
                                maxResponseBytes = 128 * 1024,
                                maxRedirects = 2,
                                accept = "application/json",
                            ),
                        )
                        val info = provider.parse(json)
                        if (ipGeneration.get() == generation) {
                            mutableIpState.value = IpLookupState.Ready(info, routeKey = routeKey)
                        }
                        return
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        lastError = error
                    }
                }
                val fastFailure = System.nanoTime() - startedAt < 3_000_000_000L
                if (round == 0 && fastFailure) {
                    if (ipGeneration.get() != generation) return
                    delay(800)
                } else {
                    if (ipGeneration.get() == generation) {
                        mutableIpState.value = IpLookupState.Failed(
                            lastError?.message?.takeIf(String::isNotBlank) ?: "出口 IP 查询失败",
                            routeKey = routeKey,
                        )
                    }
                    return
                }
            }
        } catch (cancelled: CancellationException) {
            if (ipGeneration.get() == generation) {
                mutableIpState.value = IpLookupState.Idle
            }
            throw cancelled
        }
    }
}

internal fun parseIpWhoIsResponse(json: JSONObject): ExitIpInfo {
    if (!json.optBoolean("success", true)) {
        throw NetworkConnectionException(
            json.optString("message").ifBlank { "出口 IP 查询失败" },
        )
    }
    val ip = json.optString("ip").trim()
    if (ip.isBlank()) throw NetworkConnectionException("未获取到出口 IP")
    val countryCode = json.optString("country_code").trim().uppercase(Locale.ROOT)
    val connection = json.optJSONObject("connection")
    val asnNumber = connection?.optInt("asn", 0) ?: 0
    val isp = connection?.optString("isp").orEmpty()
        .ifBlank { connection?.optString("org").orEmpty() }
    return ExitIpInfo(
        ip = ip,
        countryCode = countryCode,
        countryName = exitIpCountryName(countryCode, json.optString("country")),
        asn = if (asnNumber > 0) "AS$asnNumber" else "",
        isp = isp,
    )
}

internal fun parseIpInfoIoResponse(json: JSONObject): ExitIpInfo {
    val ip = json.optString("ip").trim()
    if (ip.isBlank()) throw NetworkConnectionException("未获取到出口 IP")
    val countryCode = json.optString("country").trim().uppercase(Locale.ROOT)
    val (asn, isp) = splitAsnAndIsp(json.optString("org"))
    return ExitIpInfo(
        ip = ip,
        countryCode = countryCode,
        countryName = exitIpCountryName(countryCode),
        asn = asn,
        isp = isp,
    )
}

internal fun parseGeoJsResponse(json: JSONObject): ExitIpInfo {
    val ip = json.optString("ip").trim()
    if (ip.isBlank()) throw NetworkConnectionException("未获取到出口 IP")
    val countryCode = json.optString("country_code").trim().uppercase(Locale.ROOT)
    val (orgAsn, orgName) = splitAsnAndIsp(json.optString("organization"))
    val rawAsn = json.optString("asn").trim()
    val asn = orgAsn.ifBlank {
        when {
            rawAsn.isEmpty() -> ""
            rawAsn.startsWith("AS", ignoreCase = true) -> rawAsn.uppercase(Locale.ROOT)
            rawAsn.all(Char::isDigit) -> "AS$rawAsn"
            else -> ""
        }
    }
    val isp = json.optString("organization_name").trim()
        .ifBlank { json.optString("organization").trim() }
        .ifBlank { orgName }
    return ExitIpInfo(
        ip = ip,
        countryCode = countryCode,
        countryName = exitIpCountryName(countryCode),
        asn = asn,
        isp = isp,
    )
}

internal fun exitIpCountryName(countryCode: String, fallback: String = ""): String {
    val normalized = countryCode.trim().uppercase(Locale.ROOT)
    if (normalized.length == 2 && normalized.all { it in 'A'..'Z' }) {
        RegionCatalog.displayName(normalized)?.let { return it }
        val locale = Locale.Builder().setLanguage("zh").setRegion(normalized).build()
        val localized = locale.getDisplayCountry(Locale.SIMPLIFIED_CHINESE)
        if (localized.isNotBlank() && !localized.equals(normalized, ignoreCase = true)) {
            return localized
        }
    }
    return fallback.trim().ifBlank { "未知地区" }
}

private fun splitAsnAndIsp(value: String): Pair<String, String> {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return "" to ""
    val match = ASN_PREFIX.matchEntire(trimmed)
    if (match != null) {
        return match.groupValues[1].uppercase(Locale.ROOT) to match.groupValues[2].trim()
    }
    return "" to trimmed
}

private val ASN_PREFIX = Regex("""^(AS\d+)\s+(.+)$""", RegexOption.IGNORE_CASE)
