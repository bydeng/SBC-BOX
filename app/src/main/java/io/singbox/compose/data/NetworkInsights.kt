package io.singbox.compose.data

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

object NetworkInsights {
    const val EXIT_IP_URL = "https://ipwho.is/"

    private val client: NetworkClient = HttpFetcher.create()
    private val ipGeneration = AtomicLong(0)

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
            val json = client.getJson(
                HttpRequestSpec(
                    url = EXIT_IP_URL,
                    connectTimeoutMs = 8_000,
                    readTimeoutMs = 8_000,
                    maxResponseBytes = 128 * 1024,
                    maxRedirects = 2,
                    accept = "application/json",
                ),
            )
            if (!json.optBoolean("success", true)) {
                throw NetworkConnectionException(
                    json.optString("message").ifBlank { "出口 IP 查询失败" },
                )
            }
            val ip = json.optString("ip").trim()
            if (ip.isBlank()) throw NetworkConnectionException("未获取到出口 IP")
            val connection = json.optJSONObject("connection")
            val asnNumber = connection?.optInt("asn", 0) ?: 0
            if (ipGeneration.get() == generation) {
                mutableIpState.value = IpLookupState.Ready(
                    ExitIpInfo(
                        ip = ip,
                        countryCode = json.optString("country_code").uppercase(),
                        countryName = json.optString("country").ifBlank { "未知地区" },
                        asn = if (asnNumber > 0) "AS$asnNumber" else "",
                        isp = connection?.optString("isp").orEmpty()
                            .ifBlank { connection?.optString("org").orEmpty() },
                    ),
                    routeKey = routeKey,
                )
            }
        } catch (cancelled: CancellationException) {
            if (ipGeneration.get() == generation) {
                mutableIpState.value = IpLookupState.Idle
            }
            throw cancelled
        } catch (error: Exception) {
            if (ipGeneration.get() == generation) {
                mutableIpState.value = IpLookupState.Failed(
                    error.message?.takeIf(String::isNotBlank) ?: "出口 IP 查询失败",
                    routeKey = routeKey,
                )
            }
        }
    }
}
