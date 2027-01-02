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
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import ranarth.kagiri.KagiriApplication
import ranarth.kagiri.data.KagiriRepository
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.db.ChapterUpdateEntity
import ranarth.kagiri.data.db.KagiriDatabase
import ranarth.kagiri.ui.KagiriLocale
import java.util.concurrent.TimeUnit

data class UpdatesCheckReport(
    val booksChecked: Int = 0,
    val booksSkipped: Int = 0,
    val booksFailed: Int = 0,
    val newChapters: Int = 0,
    val newChapterTitles: List<String> = emptyList(),
)

class UpdatesChecker(
    context: Context,
    private val settings: KagiriSettingsStore,
    private val database: KagiriDatabase,
    private val repository: KagiriRepository,
) {
    private val appContext = context.applicationContext

    suspend fun checkNow(notify: Boolean = true): Result<UpdatesCheckReport> {
        val catalog = repository.fetchSourceCatalog().getOrElse { error ->
            return Result.failure(error)
        }
        val catalogById = catalog.associateBy { it.id }
        val libraryEntries = database.libraryDao().observeAll().first()
        val booksById = database.bookDao().observeAll().first().associateBy { it.id }

        var checked = 0
        var skipped = 0
        var failed = 0
        val newTitles = mutableListOf<String>()

        for (entry in libraryEntries) {
            val book = booksById[entry.bookId]
            if (book == null || book.sourceId == "local") {
                skipped++
                continue
            }
            val source = catalogById[book.sourceId]
            if (source == null || book.sourceId !in settings.installedSources || book.sourceId in settings.disabledSources) {
                skipped++
                continue
            }
            try {
                val remoteChapters = repository.fetchSourceChapters(source, book.url)
                    .getOrThrow()
                val existing = database.chapterDao().getByBookId(book.id)
                val existingByExternalId = existing.associateBy { it.externalId }
                val now = System.currentTimeMillis()
                val genuinelyNew = if (existing.isEmpty()) {
                    emptyList()
                } else {
                    remoteChapters.filter { it.url !in existingByExternalId }
                }
                if (remoteChapters.isNotEmpty()) {
                    database.chapterDao().upsertAll(
                        remoteChapters.map { chapter ->
                            val old = existingByExternalId[chapter.url]
                            ChapterEntity(
                                id = old?.id ?: 0L,
                                bookId = book.id,
                                externalId = chapter.url,
                                title = chapter.title,
                                chapterNumber = chapter.number,
                                volume = chapter.volume,
                                releaseDate = chapter.releaseDate ?: old?.releaseDate,
                                author = chapter.author,
                                url = chapter.url,
                                isRead = old?.isRead ?: false,
                                isReadManually = old?.isReadManually ?: false,
                                lastPageRead = old?.lastPageRead ?: 0,
                                totalPages = old?.totalPages ?: 0,
                                isDownloaded = old?.isDownloaded ?: false,
                                sizeBytes = old?.sizeBytes,
                                updatedAt = now,
                            )
                        },
                    )
                }
                for (chapter in genuinelyNew) {
                    val inserted = database.chapterUpdateDao().insertIgnore(
                        ChapterUpdateEntity(
                            bookId = book.id,
                            chapterExternalId = chapter.url,
                            chapterTitle = chapter.title,
                            chapterNumber = chapter.number,
                            discoveredAt = now,
                        ),
                    )
                    if (inserted > 0L) {
                        newTitles += "${book.title} - ${chapter.title}"
                    }
                }
                checked++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed++
            }
        }

        database.chapterUpdateDao().deleteOlderThan(
            System.currentTimeMillis() - UPDATE_RETENTION_MS,
        )

        val report = UpdatesCheckReport(
            booksChecked = checked,
            booksSkipped = skipped,
            booksFailed = failed,
            newChapters = newTitles.size,
            newChapterTitles = newTitles,
        )
        if (notify && report.newChapters > 0 && settings.updatesNotify) {
            notifyNewChapters(report)
        }
        return Result.success(report)
    }

    private fun notifyNewChapters(report: UpdatesCheckReport) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager =
            appContext.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                KagiriLocale.tr("Chapter updates"),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val text = if (report.newChapters == 1) {
            report.newChapterTitles.first()
        } else {
            KagiriLocale.tr("%s new chapters in your library").format(report.newChapters)
        }
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(KagiriLocale.tr("New chapters available"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "kagiri_updates"
        private const val NOTIFICATION_ID = 4201
        private const val UPDATE_RETENTION_MS = 90L * 24L * 60L * 60L * 1000L
    }
}

class UpdatesCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val settings = KagiriSettingsStore(applicationContext)
        if (!settings.updatesAutoCheck) return Result.success()
        val database = (applicationContext as? KagiriApplication)?.database
            ?: KagiriDatabase.create(applicationContext)
        val repository = KagiriRepository(applicationContext, settings, database)
        val result = UpdatesChecker(
            applicationContext,
            settings,
            database,
            repository,
        ).checkNow()
        return if (result.isSuccess) Result.success() else Result.retry()
    }
}

fun scheduleUpdatesCheck(context: Context) {
    val settings = KagiriSettingsStore(context)
    val workManager = WorkManager.getInstance(context)
    if (!settings.updatesAutoCheck) {
        workManager.cancelUniqueWork(UPDATES_WORK_NAME)
        return
    }
    val intervalHours = settings.updatesIntervalHours.coerceIn(1, 24 * 7).toLong()
    val request = PeriodicWorkRequestBuilder<UpdatesCheckWorker>(
        intervalHours,
        TimeUnit.HOURS,
    )
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build(),
        )
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
        .build()
    workManager.enqueueUniquePeriodicWork(
        UPDATES_WORK_NAME,
        ExistingPeriodicWorkPolicy.UPDATE,
        request,
    )
}

fun runUpdatesCheckNow(context: Context) {
    val request = OneTimeWorkRequestBuilder<UpdatesCheckWorker>()
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build(),
        )
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
        .build()
    WorkManager.getInstance(context)
        .enqueueUniqueWork(UPDATES_NOW_WORK_NAME, androidx.work.ExistingWorkPolicy.KEEP, request)
}

fun cancelUpdatesCheck(context: Context) {
    val workManager = WorkManager.getInstance(context)
    workManager.cancelUniqueWork(UPDATES_WORK_NAME)
    workManager.cancelUniqueWork(UPDATES_NOW_WORK_NAME)
}

private const val UPDATES_WORK_NAME = "kagiri_updates_check"
private const val UPDATES_NOW_WORK_NAME = "kagiri_updates_check_now"
