package com.knowra.core.common.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KnowraNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val CHANNEL_BRIEFING_ID = "channel_daily_briefing"
        const val CHANNEL_DEVELOPMENTS_ID = "channel_breaking_developments"
        private const val BRIEFING_NOTIFICATION_ID = 1001
        private const val DEVELOPMENT_NOTIFICATION_ID = 1002
    }

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val briefingChannel = NotificationChannel(
                CHANNEL_BRIEFING_ID,
                "Daily Research Briefings",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily personalized digest of research across followed subjects"
            }

            val developmentsChannel = NotificationChannel(
                CHANNEL_DEVELOPMENTS_ID,
                "Breaking Research Developments",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time updates on high-impact peer-reviewed breakthroughs"
            }

            notificationManager.createNotificationChannel(briefingChannel)
            notificationManager.createNotificationChannel(developmentsChannel)
        }
    }

    fun showBriefingNotification(title: String, summary: String) {
        if (!hasNotificationPermission()) return

        val notification = NotificationCompat.Builder(context, CHANNEL_BRIEFING_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(BRIEFING_NOTIFICATION_ID, notification)
    }

    fun showDevelopmentNotification(topicName: String, title: String) {
        if (!hasNotificationPermission()) return

        val notification = NotificationCompat.Builder(context, CHANNEL_DEVELOPMENTS_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("New in $topicName")
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(title))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(DEVELOPMENT_NOTIFICATION_ID, notification)
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
