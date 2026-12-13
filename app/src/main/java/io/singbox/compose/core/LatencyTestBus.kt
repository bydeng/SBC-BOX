package io.singbox.compose.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LatencyTestState(
    val expectedProfileIds: Set<String> = emptySet(),
    val results: Map<String, Int> = emptyMap(),
    val errors: Map<String, String> = emptyMap(),
    val running: Boolean = false,
    val error: String = "",
)

object LatencyTestBus {
    private val mutableState = MutableStateFlow(LatencyTestState())
    val state = mutableState.asStateFlow()

    fun start(profileIds: Collection<String>) {
        mutableState.value = LatencyTestState(
            expectedProfileIds = profileIds.toSet(),
            running = true,
        )
    }

    fun update(profileId: String, delay: Int) {
        val current = mutableState.value
        if (!current.running || delay <= 0) return
        val results = current.results + (profileId to delay)
        mutableState.value = current.copy(
            results = results,
            errors = current.errors - profileId,
            running = !isComplete(current, results, current.errors - profileId),
        )
    }

    fun failNode(profileId: String, message: String) {
        val current = mutableState.value
        if (!current.running) return
        val errors = current.errors + (profileId to friendlyError(message))
        mutableState.value = current.copy(
            errors = errors,
            running = !isComplete(current, current.results, errors),
        )
    }

    fun finish() {
        mutableState.value = mutableState.value.copy(running = false)
    }

    fun fail(message: String) {
        mutableState.value = mutableState.value.copy(
            running = false,
            error = message,
        )
    }

    private fun isComplete(
        state: LatencyTestState,
        results: Map<String, Int>,
        errors: Map<String, String>,
    ): Boolean = (results.keys + errors.keys).containsAll(state.expectedProfileIds)

    private fun friendlyError(raw: String): String {
        val message = raw.trim().ifBlank { "连接失败" }
        val lower = message.lowercase()
        return when {
            "timeout" in lower || "deadline" in lower -> "超时"
            "refused" in lower || "closed pipe" in lower -> "拒绝连接"
            "no such host" in lower || "dns" in lower || "name not resolved" in lower ->
                "域名解析失败"
            "tls" in lower || "certificate" in lower -> "TLS 握手失败"
            "network is unreachable" in lower || "no route" in lower -> "网络不可达"
            "permission denied" in lower -> "权限不足"
            else -> message.take(48)
        }
    }
}
