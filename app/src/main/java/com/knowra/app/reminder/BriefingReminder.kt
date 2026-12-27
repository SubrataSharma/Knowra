package com.knowra.app.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.knowra.app.MainActivity
import com.knowra.app.R
import com.knowra.core.common.model.spokenList
import com.knowra.core.datastore.PreferencesDataStore
import com.knowra.core.firebase.library.UserLibrary
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ReminderDependencies {
    fun library(): UserLibrary
    fun preferences(): PreferencesDataStore
}

private fun dependencies(context: Context): ReminderDependencies =
    EntryPointAccessors.fromApplication(context.applicationContext, ReminderDependencies::class.java)

/**
 * A morning notification that names the followed topics. Tapping it plays the briefing. The briefing itself is
 * only made then, so a reminder costs nothing.
 */
object BriefingReminder {
    const val EXTRA_PLAY_BRIEFING = "play_briefing"

    private const val WORK_NAME = "briefing_reminder"
    private const val OLD_WORK_NAME = "DailyBriefingPeriodicWork"
    private const val CHANNEL_ID = "channel_daily_briefing"
    private const val NOTIFICATION_ID = 1001
    private val TIME: LocalTime = LocalTime.of(8, 0)

    /** Turns the reminder on and off as the setting changes. Runs as long as the app does. */
    suspend fun followSetting(context: Context) {
        val preferences = dependencies(context).preferences()
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(OLD_WORK_NAME)
        preferences.userPreferences.map { it.isBriefingReminderOn }.distinctUntilChanged().collect { isOn ->
            if (isOn) workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<BriefingReminderWorker>(24, TimeUnit.HOURS)
                    .setInitialDelay(untilNext(TIME, ZonedDateTime.now()))
                    .build()
            ) else workManager.cancelUniqueWork(WORK_NAME)
        }
    }

    internal fun untilNext(time: LocalTime, now: ZonedDateTime): Duration {
        val today = now.with(time)
        return Duration.between(now, if (today.isAfter(now)) today else now.plusDays(1).with(time))
    }

    fun show(context: Context, topics: List<String>) {
        val notifications = NotificationManagerCompat.from(context)
        if (!notifications.areNotificationsEnabled()) return
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Daily briefing", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val play = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_PLAY_BRIEFING, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val text = "Tap to hear what's new in ${spokenList(topics)}."
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Your daily briefing")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(
                PendingIntent.getActivity(context, 0, play, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
            .setAutoCancel(true)
            .build()
        try {
            notifications.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // The permission was taken away just now. There is nothing to show then.
        }
    }
}

class BriefingReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val library = dependencies(applicationContext).library()
        val topics = library.topics().first().map { it.topicName }
        val isAlreadyMade = library.briefing(LocalDate.now()).first() != null
        if (topics.isNotEmpty() && !isAlreadyMade) BriefingReminder.show(applicationContext, topics)
        return Result.success()
    }
}
