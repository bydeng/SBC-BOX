package io.singbox.compose.core

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import io.singbox.compose.MainActivity

object ServiceController {
    const val ACTION_START = "io.singbox.compose.action.START"
    const val ACTION_RESTART = "io.singbox.compose.action.RESTART"
    const val ACTION_TEST_LATENCY = "io.singbox.compose.action.TEST_LATENCY"
    const val ACTION_TRAFFIC_FOREGROUND = "io.singbox.compose.action.TRAFFIC_FOREGROUND"
    const val ACTION_STOP = "io.singbox.compose.action.STOP"
    const val EXTRA_CONFIG = "config"
    const val EXTRA_NODE_NAME = "node_name"
    const val EXTRA_OPEN_NODES = "open_nodes"
    const val EXTRA_INTERNAL_START_TOKEN = "internal_start_token"

    fun start(context: Context, config: String, nodeName: String) {
        val intent = Intent(context, SingBoxVpnService::class.java)
            .setAction(ACTION_START)
            .putExtra(EXTRA_CONFIG, config)
            .putExtra(EXTRA_NODE_NAME, nodeName)
        ContextCompat.startForegroundService(context, intent)
    }

    fun stop(context: Context) {
        val intent = Intent(context, SingBoxVpnService::class.java)
            .setAction(ACTION_STOP)
        context.startService(intent)
    }

    fun restart(context: Context, config: String, nodeName: String) {
        val intent = Intent(context, SingBoxVpnService::class.java)
            .setAction(ACTION_RESTART)
            .putExtra(EXTRA_CONFIG, config)
            .putExtra(EXTRA_NODE_NAME, nodeName)
        ContextCompat.startForegroundService(context, intent)
    }

    fun testLatency(context: Context) {
        context.startService(
            Intent(context, SingBoxVpnService::class.java)
                .setAction(ACTION_TEST_LATENCY),
        )
    }

    fun setTrafficForeground(context: Context, foreground: Boolean) {
        AppForegroundState.isForeground = foreground
        if (ConnectionStateBus.state.value.status == VpnStatus.CONNECTED ||
            ConnectionStateBus.state.value.status == VpnStatus.CONNECTING
        ) {
            context.startService(
                Intent(context, SingBoxVpnService::class.java)
                    .setAction(ACTION_TRAFFIC_FOREGROUND)
                    .putExtra("foreground", foreground),
            )
        }
    }

    fun openAppIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
}
