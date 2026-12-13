package io.singbox.compose.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import io.singbox.compose.MainActivity
import io.singbox.compose.R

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

    fun build(context: Context): Notification {
        createChannel(context)
        val stopIntent = PendingIntent.getService(
            context,
            2,
            android.content.Intent(context, SingBoxVpnService::class.java)
                .setAction(ServiceController.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val nodesIntent = PendingIntent.getActivity(
            context,
            3,
            android.content.Intent(context, MainActivity::class.java)
                .addFlags(
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                        android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP,
                )
                .putExtra(ServiceController.EXTRA_OPEN_NODES, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF8FA99A.toInt())
            .setContentIntent(nodesIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "停止", stopIntent)
            .addAction(0, "切换节点", nodesIntent)
            .build()
    }

    fun update(context: Context) {
        context.getSystemService(NotificationManager::class.java).notify(
            NOTIFICATION_ID,
            build(context),
        )
    }
}
