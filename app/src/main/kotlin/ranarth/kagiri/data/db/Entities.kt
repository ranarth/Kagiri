package ranarth.kagiri.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "books",
    indices = [Index(value = ["sourceId", "externalId"], unique = true)],
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: String,
    val externalId: String,
    val title: String,
    val author: String? = null,
    val artist: String? = null,
    val description: String? = null,
    val coverUrl: String? = null,
    val status: String = "UNKNOWN",
    val genres: String = "",
    val mediaType: String = "MANGA",
    val rating: Float? = null,
    val ratingCount: Int? = null,
    val url: String,
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["bookId", "externalId"], unique = true),
    ],
)
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val externalId: String,
    val title: String,
    val chapterNumber: Double? = null,
    val volume: String? = null,
    val releaseDate: Long? = null,
    val author: String? = null,
    val url: String,
    val isRead: Boolean = false,
    val isReadManually: Boolean = false,
    val lastPageRead: Int = 0,
    val totalPages: Int = 0,
    val isDownloaded: Boolean = false,
    val sizeBytes: Long? = null,
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "library_entries",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class LibraryEntryEntity(
    @PrimaryKey val bookId: Long,
    val category: String = "Default",
    val isFavorite: Boolean = true,
    val addedAt: Long = 0L,
    val lastOpenedAt: Long = 0L,
)

@Entity(
    tableName = "download_queue",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ChapterEntity::class,
            parentColumns = ["id"],
            childColumns = ["chapterId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["chapterId"], unique = true),
        Index(value = ["status"]),
    ],
)
data class DownloadQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val chapterId: Long,
    val status: String = DownloadStatus.PENDING,
    val progress: Int = 0,
    val totalItems: Int = 0,
    val errorMessage: String? = null,
    val retryCount: Int = 0,
    val lastAttemptAt: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    object DownloadStatus {
        const val PENDING = "PENDING"
        const val DOWNLOADING = "DOWNLOADING"
        const val PAUSED = "PAUSED"
        const val COMPLETED = "COMPLETED"
        const val FAILED = "FAILED"
        const val CANCELLED = "CANCELLED"
    }
}

@Entity(
    tableName = "history",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ChapterEntity::class,
            parentColumns = ["id"],
            childColumns = ["chapterId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["chapterId"], unique = true),
        Index(value = ["lastReadAt"]),
    ],
)
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val chapterId: Long,
    val lastReadAt: Long = 0L,
    val pageIndex: Int = 0,
    val scrollPosition: Int = 0,
)

/**
 * Translation glossary entry.
 * `bookId == null` represents a Global term; non-null represents a Per-book term.
 */
@Entity(
    tableName = "glossary_entries",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["sourceTerm"]),
    ],
)
data class GlossaryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long? = null,
    val sourceTerm: String,
    val targetTerm: String,
    val sourceLang: String,
    val targetLang: String,
    val type: String = "TERM",
    val note: String? = null,
    val caseSensitive: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Entity(tableName = "reading_activity")
data class ReadingActivityEntity(
    @PrimaryKey val dayEpochDay: Long,
    val minutes: Int = 0,
    val chaptersRead: Int = 0,
)

@Entity(
    tableName = "book_reading_stats",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class BookReadingStatsEntity(
    @PrimaryKey val bookId: Long,
    val totalMinutes: Int = 0,
    val sessions: Int = 0,
    val lastReadAt: Long = 0L,
)

@Entity(
    tableName = "tracker_links",
    primaryKeys = ["bookId", "tracker"],
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["bookId"])],
)
data class TrackerLinkEntity(
    val bookId: Long,
    val tracker: String,
    val remoteId: Long,
    val remoteTitle: String,
    val remoteIdText: String = "",
    val status: String? = null,
    val score: Double? = null,
    val chaptersRead: Int? = null,
    val lastSyncedAt: Long = 0L,
    val updatedAt: Long = 0L,
)
