package io.singbox.compose.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import io.singbox.compose.MainActivity
import io.singbox.compose.R
import io.singbox.compose.data.TrafficSnapshot
import java.util.Locale

object VpnNotification {
    const val CHANNEL_ID = "singbox_vpn"
    const val NOTIFICATION_ID = 4102

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.vpn_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.vpn_channel_description)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun build(
        context: Context,
        nodeName: String,
        traffic: TrafficSnapshot,
        connected: Boolean,
    ): Notification {
        createChannel(context)
        val openIntent = PendingIntent.getActivity(
            context,
            1,
            ServiceController.openAppIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            context,
            2,
            android.content.Intent(context, SingBoxVpnService::class.java)
                .setAction(ServiceController.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (connected) {
            context.getString(R.string.vpn_notification_title)
        } else {
            context.getString(R.string.vpn_notification_stopped)
        }
        val trafficText = if (connected) {
            "↑ ${formatRate(traffic.uplink)}   ↓ ${formatRate(traffic.downlink)}"
        } else {
            "正在整理连接"
        }
        val remoteViews = RemoteViews(context.packageName, R.layout.notification_surface).apply {
            setTextViewText(R.id.notification_title, title)
            setTextViewText(R.id.notification_node, nodeName.ifBlank { "未选择节点" })
            setTextViewText(R.id.notification_traffic, trafficText)
        }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF8FA99A.toInt())
            .setContentTitle(title)
            .setContentText(nodeName.ifBlank { trafficText })
            .setCustomContentView(remoteViews)
            .setCustomBigContentView(remoteViews)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "断开", stopIntent)
            .build()
    }

    fun update(context: Context, nodeName: String, traffic: TrafficSnapshot, connected: Boolean) {
        context.getSystemService(NotificationManager::class.java).notify(
            NOTIFICATION_ID,
            build(context, nodeName, traffic, connected),
        )
    }

    private fun formatRate(value: Long): String {
        if (value < 1024) return "$value B/s"
        val kb = value / 1024.0
        if (kb < 1024) return String.format(Locale.getDefault(), "%.1f KB/s", kb)
        return String.format(Locale.getDefault(), "%.1f MB/s", kb / 1024.0)
    }
}
