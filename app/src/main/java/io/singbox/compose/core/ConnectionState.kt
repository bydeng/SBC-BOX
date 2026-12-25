package io.singbox.compose.core

import io.singbox.compose.data.TrafficSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VpnStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR,
}

data class VpnConnectionState(
    val status: VpnStatus = VpnStatus.DISCONNECTED,
    val nodeName: String = "",
    val message: String = "",
    val startedAt: Long = 0,
)

fun connectionRouteKey(
    profileId: String?,
    connection: VpnConnectionState,
): String = "${profileId.orEmpty()}|${connection.status.name}|${connection.startedAt}"

object ConnectionStateBus {
    private val mutableState = MutableStateFlow(VpnConnectionState())
    val state = mutableState.asStateFlow()
    private val mutableTraffic = MutableStateFlow(TrafficSnapshot())
    val traffic = mutableTraffic.asStateFlow()

    fun setConnecting(nodeName: String) {
        mutableTraffic.value = TrafficSnapshot()
        mutableState.value = VpnConnectionState(
            status = VpnStatus.CONNECTING,
            nodeName = nodeName,
        )
    }

    fun setConnected(nodeName: String) {
        val previous = mutableState.value
        mutableState.value = previous.copy(
            status = VpnStatus.CONNECTED,
            nodeName = nodeName,
            message = "",
            startedAt = previous.startedAt.takeIf {
                previous.status == VpnStatus.CONNECTED
            } ?: System.currentTimeMillis(),
        )
    }

    fun setDisconnected(message: String = "") {
        mutableTraffic.value = TrafficSnapshot()
        mutableState.value = VpnConnectionState(
            status = VpnStatus.DISCONNECTED,
            message = message,
        )
    }

    fun setError(message: String) {
        mutableState.value = mutableState.value.copy(
            status = VpnStatus.ERROR,
            message = message,
        )
    }

    fun updateTraffic(value: TrafficSnapshot) {
        mutableTraffic.value = value
    }
}
