package io.singbox.compose.core

import android.content.Context
import android.content.Intent
import android.os.ResultReceiver
import androidx.core.content.ContextCompat
import io.singbox.compose.MainActivity

object ServiceController {
    const val ACTION_START = "io.singbox.compose.action.START"
    const val ACTION_RESTART = "io.singbox.compose.action.RESTART"
    const val ACTION_TEST_LATENCY = "io.singbox.compose.action.TEST_LATENCY"
    const val ACTION_TRAFFIC_FOREGROUND = "io.singbox.compose.action.TRAFFIC_FOREGROUND"
    const val ACTION_CLOSE_CONNECTIONS = "io.singbox.compose.action.CLOSE_CONNECTIONS"
    const val ACTION_CLEAR_CACHE = "io.singbox.compose.action.CLEAR_CACHE"
    const val ACTION_STOP = "io.singbox.compose.action.STOP"
    const val EXTRA_CONFIG = "config"
    const val EXTRA_NODE_NAME = "node_name"
    const val EXTRA_PROFILE_TAG_IDS = "profile_tag_ids"
    const val EXTRA_PROFILE_TAG_VALUES = "profile_tag_values"
    const val EXTRA_OPEN_NODES = "open_nodes"
    const val EXTRA_INTERNAL_START_TOKEN = "internal_start_token"
    const val EXTRA_RESULT_RECEIVER = "result_receiver"
    const val EXTRA_CACHE_FILES_REMOVED = "cache_files_removed"
    const val EXTRA_CACHE_BYTES_FREED = "cache_bytes_freed"
    const val EXTRA_CACHE_ERROR = "cache_error"
    const val EXTRA_BLOCKED_WIFI_SSIDS = "blocked_wifi_ssids"
    const val ACTION_UPDATE_WIFI_GUARD = "io.singbox.compose.action.UPDATE_WIFI_GUARD"

    private fun Intent.putProfileTags(profileTags: Map<String, String>): Intent {
        putStringArrayListExtra(EXTRA_PROFILE_TAG_IDS, ArrayList(profileTags.keys))
        putStringArrayListExtra(EXTRA_PROFILE_TAG_VALUES, ArrayList(profileTags.values))
        return this
    }

    fun readProfileTags(intent: Intent?): Map<String, String> {
        val ids = intent?.getStringArrayListExtra(EXTRA_PROFILE_TAG_IDS) ?: return emptyMap()
        val values = intent.getStringArrayListExtra(EXTRA_PROFILE_TAG_VALUES) ?: return emptyMap()
        return buildMap {
            ids.forEachIndexed { index, id ->
                val tag = values.getOrNull(index)?.takeIf(String::isNotBlank) ?: return@forEachIndexed
                put(id, tag)
            }
        }
    }

    fun start(
        context: Context,
        config: String,
        nodeName: String,
        profileTags: Map<String, String> = emptyMap(),
    ) {
        val intent = Intent(context, SingBoxVpnService::class.java)
            .setAction(ACTION_START)
            .putExtra(EXTRA_CONFIG, config)
            .putExtra(EXTRA_NODE_NAME, nodeName)
            .putProfileTags(profileTags)
        ContextCompat.startForegroundService(context, intent)
    }

    fun stop(context: Context) {
        val intent = Intent(context, SingBoxVpnService::class.java)
            .setAction(ACTION_STOP)
        context.startService(intent)
    }

    fun restart(
        context: Context,
        config: String,
        nodeName: String,
        profileTags: Map<String, String> = emptyMap(),
    ) {
        val intent = Intent(context, SingBoxVpnService::class.java)
            .setAction(ACTION_RESTART)
            .putExtra(EXTRA_CONFIG, config)
            .putExtra(EXTRA_NODE_NAME, nodeName)
            .putProfileTags(profileTags)
        ContextCompat.startForegroundService(context, intent)
    }

    fun updateWifiGuard(context: Context, blockedWifiSsids: Set<String>) {
        context.startService(
            Intent(context, SingBoxVpnService::class.java)
                .setAction(ACTION_UPDATE_WIFI_GUARD)
                .putStringArrayListExtra(EXTRA_BLOCKED_WIFI_SSIDS, ArrayList(blockedWifiSsids)),
        )
    }

    fun testLatency(context: Context) {
        context.startService(
            Intent(context, SingBoxVpnService::class.java)
                .setAction(ACTION_TEST_LATENCY),
        )
    }

    fun closeConnections(context: Context) {
        context.startService(
            Intent(context, SingBoxVpnService::class.java)
                .setAction(ACTION_CLOSE_CONNECTIONS),
        )
    }

    fun clearCache(context: Context, receiver: ResultReceiver) {
        context.startService(
            Intent(context, SingBoxVpnService::class.java)
                .setAction(ACTION_CLEAR_CACHE)
                .putExtra(EXTRA_RESULT_RECEIVER, receiver),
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
