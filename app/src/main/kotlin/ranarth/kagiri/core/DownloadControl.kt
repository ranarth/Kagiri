package ranarth.kagiri.core

import android.content.Context
import ranarth.kagiri.data.db.DownloadQueueEntity
import ranarth.kagiri.data.db.DownloadQueueEntity.DownloadStatus
import ranarth.kagiri.data.db.KagiriDatabase
import java.io.File

enum class DownloadControlResult {
    APPLIED,
    NOT_FOUND,
    INVALID_STATE,
}

class DownloadController(
    context: Context,
    private val database: KagiriDatabase,
) {
    private val appContext = context.applicationContext

    suspend fun pause(id: Long): DownloadControlResult = transition(
        id,
        from = setOf(DownloadStatus.PENDING, DownloadStatus.DOWNLOADING),
    ) { item ->
        item.copy(status = DownloadStatus.PAUSED, errorMessage = null)
    }

    suspend fun resume(id: Long): DownloadControlResult = transition(
        id,
        from = setOf(DownloadStatus.PAUSED),
    ) { item ->
        item.copy(status = DownloadStatus.PENDING, errorMessage = null)
    }

    suspend fun retry(id: Long): DownloadControlResult = transition(
        id,
        from = setOf(
            DownloadStatus.FAILED,
            DownloadStatus.CANCELLED,
            DownloadStatus.PAUSED,
        ),
    ) { item ->
        item.copy(
            status = DownloadStatus.PENDING,
            progress = if (item.status == DownloadStatus.PAUSED) item.progress else 0,
            errorMessage = null,
            retryCount = 0,
        )
    }

    suspend fun cancel(id: Long, deleteFiles: Boolean = true): DownloadControlResult {
        val item = database.downloadControlDao().getById(id)
            ?: return DownloadControlResult.NOT_FOUND
        if (item.status == DownloadStatus.COMPLETED ||
            item.status == DownloadStatus.CANCELLED
        ) {
            return DownloadControlResult.INVALID_STATE
        }
        applyState(
            item.copy(
                status = DownloadStatus.CANCELLED,
                progress = 0,
                errorMessage = null,
            ),
        )
        if (deleteFiles) deleteDownloadFiles(item.bookId, item.chapterId)
        return DownloadControlResult.APPLIED
    }

    suspend fun pauseAll(): Int = database.downloadControlDao().transitionAll(
        listOf(DownloadStatus.PENDING, DownloadStatus.DOWNLOADING),
        DownloadStatus.PAUSED,
        System.currentTimeMillis(),
    )

    suspend fun resumeAll(): Int = database.downloadControlDao().transitionAll(
        listOf(DownloadStatus.PAUSED),
        DownloadStatus.PENDING,
        System.currentTimeMillis(),
    )

    suspend fun retryAllFailed(): Int {
        val failed = database.downloadQueueDao().getByStatus(DownloadStatus.FAILED)
        var applied = 0
        for (item in failed) {
            if (retry(item.id) == DownloadControlResult.APPLIED) applied++
        }
        return applied
    }

    suspend fun clearCancelled(): Int =
        database.downloadControlDao().clearByStatus(DownloadStatus.CANCELLED)

    suspend fun clearFailed(): Int =
        database.downloadControlDao().clearByStatus(DownloadStatus.FAILED)

    suspend fun statusOf(id: Long): String? =
        database.downloadControlDao().getById(id)?.status

    suspend fun isPausedOrCancelled(id: Long): Boolean =
        statusOf(id) in setOf(DownloadStatus.PAUSED, DownloadStatus.CANCELLED)

    private suspend fun transition(
        id: Long,
        from: Set<String>,
        change: (DownloadQueueEntity) -> DownloadQueueEntity,
    ): DownloadControlResult {
        val item = database.downloadControlDao().getById(id)
            ?: return DownloadControlResult.NOT_FOUND
        if (item.status !in from) return DownloadControlResult.INVALID_STATE
        applyState(change(item))
        return DownloadControlResult.APPLIED
    }

    private suspend fun applyState(item: DownloadQueueEntity) {
        database.downloadControlDao().updateState(
            id = item.id,
            status = item.status,
            progress = item.progress.coerceIn(0, 100),
            errorMessage = item.errorMessage,
            retryCount = item.retryCount.coerceAtLeast(0),
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun deleteDownloadFiles(bookId: Long, chapterId: Long) {
        File(appContext.filesDir, "downloads/$bookId/$chapterId").deleteRecursively()
    }
}
