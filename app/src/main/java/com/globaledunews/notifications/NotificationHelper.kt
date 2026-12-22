package com.globaledunews.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.globaledunews.MainActivity
import com.globaledunews.R
import java.util.Calendar

object NotificationHelper {
    const val CHANNEL_BREAKING = "breaking_news"
    const val CHANNEL_DIGEST = "daily_digest"
    const val CHANNEL_POLICY = "policy_alerts"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_BREAKING,
                context.getString(R.string.channel_breaking_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_breaking_desc)
            },
            NotificationChannel(
                CHANNEL_DIGEST,
                context.getString(R.string.channel_digest_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_digest_desc)
            },
            NotificationChannel(
                CHANNEL_POLICY,
                context.getString(R.string.channel_policy_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_policy_desc)
            }
        )
        channels.forEach(manager::createNotificationChannel)
    }

    fun isInQuietHours(quietStartHour: Int, quietEndHour: Int): Boolean {
        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return if (quietStartHour <= quietEndHour) {
            currentHour in quietStartHour until quietEndHour
        } else {
            currentHour >= quietStartHour || currentHour < quietEndHour
        }
    }

    fun showStoryNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        articleId: String? = null
    ) {
        val intent = if (articleId != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse("globaledunews://article/$articleId"), context, MainActivity::class.java)
        } else {
            Intent(context, MainActivity::class.java)
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }
}
