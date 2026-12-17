package io.singbox.compose.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

data class LatencyTestState(
    val runId: Long = 0,
    val expectedProfileIds: Set<String> = emptySet(),
    val results: Map<String, Int> = emptyMap(),
    val errors: Map<String, String> = emptyMap(),
    val running: Boolean = false,
    val error: String = "",
) {
    val totalCount: Int
        get() = expectedProfileIds.size

    val completedCount: Int
        get() = expectedProfileIds.count { it in results || it in errors }

    val successCount: Int
        get() = results.size

    val failedCount: Int
        get() = errors.size

    val progress: Float
        get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount
}

object LatencyTestBus {
    private val mutableState = MutableStateFlow(LatencyTestState())
    val state = mutableState.asStateFlow()
    private val nextRunId = AtomicLong(0)

    fun start(profileIds: Collection<String>): Long {
        val runId = nextRunId.incrementAndGet()
        mutableState.value = LatencyTestState(
            runId = runId,
            expectedProfileIds = profileIds.toSet(),
            running = true,
        )
        return runId
    }

    fun update(runId: Long, profileId: String, delay: Int) {
        if (delay <= 0) return
        mutableState.update { current ->
            if (!current.accepts(runId, profileId)) return@update current
            val results = current.results + (profileId to delay)
            val errors = current.errors - profileId
            current.copy(
                results = results,
                errors = errors,
                running = !isComplete(current, results, errors),
            )
        }
    }

    fun failNode(runId: Long, profileId: String, message: String) {
        mutableState.update { current ->
            if (!current.accepts(runId, profileId)) return@update current
            val errors = current.errors + (profileId to friendlyError(message))
            current.copy(
                errors = errors,
                running = !isComplete(current, current.results, errors),
            )
        }
    }

    fun updateBatch(
        runId: Long,
        results: Map<String, Int>,
        errors: Map<String, String>,
    ) {
        if (results.isEmpty() && errors.isEmpty()) return
        mutableState.update { current ->
            if (!current.running || current.runId != runId) return@update current
            val acceptedResults = results
                .filter { (profileId, delay) ->
                    delay > 0 && profileId in current.expectedProfileIds
                }
            val acceptedErrors = errors
                .filterKeys { profileId -> profileId in current.expectedProfileIds }
                .mapValues { (_, message) -> friendlyError(message) }
            if (acceptedResults.isEmpty() && acceptedErrors.isEmpty()) {
                return@update current
            }
            val mergedResults = current.results + acceptedResults
            val mergedErrors = (current.errors - acceptedResults.keys) + acceptedErrors
            current.copy(
                results = mergedResults,
                errors = mergedErrors,
                running = !isComplete(current, mergedResults, mergedErrors),
            )
        }
    }

    fun finish(runId: Long) {
        mutableState.update { current ->
            if (current.runId == runId) current.copy(running = false) else current
        }
    }

    fun fail(message: String) {
        mutableState.update { it.copy(running = false, error = message) }
    }

    private fun LatencyTestState.accepts(runId: Long, profileId: String): Boolean =
        running && this.runId == runId && profileId in expectedProfileIds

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
