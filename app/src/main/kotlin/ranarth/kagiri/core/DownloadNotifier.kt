package ranarth.kagiri.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ranarth.kagiri.ui.KagiriLocale

object DownloadNotifier {
    private const val CHANNEL_ID = "kagiri_downloads"

    fun notifyProgress(context: Context, title: String, percent: Int) {
        notify(context, title, KagiriLocale.tr("Downloading %s%%").format(percent), ongoing = percent < 100)
    }

    fun notifyComplete(context: Context, title: String) {
        notify(context, title, KagiriLocale.tr("Download complete"), ongoing = false)
    }

    fun notifyFailed(context: Context, title: String, reason: String) {
        notify(context, title, KagiriLocale.tr("Download failed: %s").format(reason), ongoing = false)
    }

    private fun notify(context: Context, title: String, text: String, ongoing: Boolean) {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, KagiriLocale.tr("Downloads"), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .build()
        NotificationManagerCompat.from(appContext).notify(title.hashCode(), notification)
    }

    fun notifyQueued(context: Context, title: String) {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, KagiriLocale.tr("Downloads"), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(KagiriLocale.tr("Download queued"))
            .setContentText(title)
            .setAutoCancel(true)
            .build()
        val id = (System.currentTimeMillis() and 0x7fffffffL).toInt()
        NotificationManagerCompat.from(appContext).notify(id, notification)
    }
}
