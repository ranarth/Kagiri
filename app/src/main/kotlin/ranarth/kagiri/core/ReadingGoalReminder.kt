package ranarth.kagiri.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import ranarth.kagiri.ui.KagiriLocale

class ReadingGoalReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val settings = KagiriSettingsStore(applicationContext)
        if (!settings.readingGoalReminderEnabled || settings.readingGoalMinutes <= 0) return Result.success()
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                KagiriLocale.tr("Reading goal"),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(KagiriLocale.tr("Kagiri reading goal"))
            .setContentText(KagiriLocale.tr("A few pages tonight keeps your %s minute goal on track.").format(settings.readingGoalMinutes))
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
        scheduleReadingGoalReminder(applicationContext)
        return Result.success()
    }

    companion object {
        private const val CHANNEL_ID = "reading_goal"
        private const val NOTIFICATION_ID = 4102
    }
}

fun scheduleReadingGoalReminder(context: Context) {
    val settings = KagiriSettingsStore(context)
    val workManager = WorkManager.getInstance(context)
    if (!settings.readingGoalReminderEnabled || settings.readingGoalMinutes <= 0) {
        workManager.cancelUniqueWork(WORK_NAME)
        return
    }
    val now = LocalDateTime.now()
    var next = LocalDateTime.of(
        now.toLocalDate(),
        LocalTime.of(settings.readingGoalReminderHour, settings.readingGoalReminderMinute),
    )
    if (!next.isAfter(now)) next = next.plusDays(1)
    val request = OneTimeWorkRequestBuilder<ReadingGoalReminderWorker>()
        .setInitialDelay(Duration.between(now, next))
        .build()
    workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
}

private const val WORK_NAME = "reading_goal_reminder"
