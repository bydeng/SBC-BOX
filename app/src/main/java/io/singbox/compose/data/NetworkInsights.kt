package io.singbox.compose.data

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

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

enum class UnlockStatus {
    UNLOCKED,
    LOCKED,
    ERROR,
}

data class UnlockResult(
    val key: String,
    val status: UnlockStatus,
    val error: String? = null,
)

data class UnlockState(
    val routeKey: String = "",
    val running: Boolean = false,
    val results: List<UnlockResult> = emptyList(),
    val testedAt: Long? = null,
    val error: String? = null,
) {
    fun statusOf(key: String): UnlockStatus? = results.firstOrNull { it.key == key }?.status
    val unlockedCount: Int get() = results.count { it.status == UnlockStatus.UNLOCKED }
    val lockedCount: Int get() = results.count { it.status == UnlockStatus.LOCKED }
    val failedCount: Int get() = results.count { it.status == UnlockStatus.ERROR }
}

data class UnlockServiceSpec(
    val key: String,
    val url: String,
    val lockedMarkers: List<String>,
)

object NetworkInsights {
    const val EXIT_IP_URL = "https://ipwho.is/"
    const val TEST_TIMEOUT_MS = 10_000L

    val services: List<UnlockServiceSpec> = listOf(
        UnlockServiceSpec(
            "netflix",
            "https://www.netflix.com/title/81280792",
            listOf("not available in your country", "isn't available on netflix"),
        ),
        UnlockServiceSpec(
            "youtube",
            "https://www.youtube.com/premium",
            listOf("not available in your country", "premium is not available"),
        ),
        UnlockServiceSpec(
            "disney_plus",
            "https://www.disneyplus.com/",
            listOf("not available in your", "unavailable in your"),
        ),
        UnlockServiceSpec(
            "prime_video",
            "https://www.primevideo.com/",
            listOf("not available in your country", "not available in your location", "unavailable in your"),
        ),
        UnlockServiceSpec(
            "hbo_max",
            "https://www.max.com/",
            listOf("not available in your", "unavailable in your"),
        ),
        UnlockServiceSpec(
            "apple_tv_plus",
            "https://tv.apple.com/",
            listOf("not available in your", "unavailable in your"),
        ),
        UnlockServiceSpec(
            "spotify",
            "https://www.spotify.com/",
            listOf("not available in your country", "isn't available in your"),
        ),
        UnlockServiceSpec(
            "tiktok",
            "https://www.tiktok.com/",
            listOf("not available in your", "unavailable in your"),
        ),
        UnlockServiceSpec(
            "hulu",
            "https://www.hulu.com/",
            listOf("not available in your", "unavailable in your"),
        ),
        UnlockServiceSpec(
            "viu",
            "https://www.viu.com/",
            listOf("not available in your", "unavailable in your"),
        ),
        UnlockServiceSpec(
            "dazn",
            "https://www.dazn.com/",
            listOf("not available in your", "unavailable in your"),
        ),
        UnlockServiceSpec(
            "bilibili",
            "https://www.bilibili.com/",
            listOf("not available in your", "unavailable in your"),
        ),
        UnlockServiceSpec(
            "iqiyi",
            "https://www.iq.com/",
            listOf("not available in your", "unavailable in your"),
        ),
    )

    private val client: NetworkClient = HttpFetcher.create()
    private val ipGeneration = AtomicLong(0)
    private val unlockInFlight = AtomicBoolean(false)

    private val mutableIpState = MutableStateFlow<IpLookupState>(IpLookupState.Idle)
    val ipState: StateFlow<IpLookupState> = mutableIpState.asStateFlow()

    private val mutableUnlockState = MutableStateFlow(UnlockState())
    val unlockState: StateFlow<UnlockState> = mutableUnlockState.asStateFlow()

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

    suspend fun runUnlockTests(routeKey: String) {
        if (!unlockInFlight.compareAndSet(false, true)) return
        mutableUnlockState.value = UnlockState(routeKey = routeKey, running = true)
        try {
            val results = coroutineScope {
                services.map { service ->
                    async(Dispatchers.IO) {
                        UnlockProbe.probe(service, client)
                    }
                }.awaitAll()
            }
            mutableUnlockState.value = UnlockState(
                routeKey = routeKey,
                running = false,
                results = results,
                testedAt = System.currentTimeMillis(),
            )
        } catch (cancelled: CancellationException) {
            mutableUnlockState.value = mutableUnlockState.value.copy(
                running = false,
                error = "测试已取消",
            )
            throw cancelled
        } finally {
            unlockInFlight.set(false)
        }
    }
}

internal object UnlockProbe {
    suspend fun probe(
        service: UnlockServiceSpec,
        client: NetworkClient,
        timeoutMs: Long = NetworkInsights.TEST_TIMEOUT_MS,
    ): UnlockResult {
        val result = withTimeoutOrNull(timeoutMs) {
            try {
                val bytes = client.readPrefix(
                    HttpRequestSpec(
                        url = service.url,
                        connectTimeoutMs = 8_000,
                        readTimeoutMs = 8_000,
                        maxResponseBytes = 512 * 1024,
                        maxRedirects = 4,
                        accept = "text/html,application/xhtml+xml",
                    ),
                    maxBytes = 48 * 1024,
                )
                if (bytes.isEmpty()) {
                    return@withTimeoutOrNull UnlockResult(
                        key = service.key,
                        status = UnlockStatus.ERROR,
                        error = "响应为空",
                    )
                }
                val body = bytes.toString(Charsets.UTF_8).lowercase()
                UnlockResult(
                    key = service.key,
                    status = if (service.lockedMarkers.any(body::contains)) {
                        UnlockStatus.LOCKED
                    } else {
                        UnlockStatus.UNLOCKED
                    },
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                UnlockResult(
                    key = service.key,
                    status = UnlockStatus.ERROR,
                    error = error.message?.takeIf(String::isNotBlank) ?: "检测失败",
                )
            }
        }
        return result ?: UnlockResult(
            key = service.key,
            status = UnlockStatus.ERROR,
            error = "测试超时",
        )
    }
}
