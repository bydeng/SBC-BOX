package io.singbox.compose.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LatencyTestState(
    val expectedProfileIds: Set<String> = emptySet(),
    val results: Map<String, Int> = emptyMap(),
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
        mutableState.value = current.copy(results = current.results + (profileId to delay))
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
}
