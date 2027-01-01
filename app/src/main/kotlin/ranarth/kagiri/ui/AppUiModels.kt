package ranarth.kagiri.ui

import androidx.compose.runtime.Immutable

@Immutable
data class SampleBookUi(
    val id: String,
    val title: String,
    val author: String,
    val source: String,
    val status: String,
    val isCompleted: Boolean,
    val isLightNovel: Boolean,
    val genres: List<String>,
    val description: String,
    val chapters: List<SampleChapterUi>,
    val dbId: Long = 0L,
    val lastReadAt: Long = 0L,
    val lastChapterId: Long? = null,
    val progressPercent: Int = 0,
    val coverUrl: String? = null,
    val sourceId: String = "",
    val url: String = "",
    val rating: Float? = null,
    val ratingCount: Int? = null,
    val isInLibrary: Boolean = false,
)

@Immutable
data class SampleChapterUi(
    val number: String,
    val title: String,
    val releaseDate: String,
    val isRead: Boolean = false,
    val dbId: Long = 0L,
    val releaseDateMillis: Long? = null,
    val progressPercent: Int = 0,
    val url: String = "",
    val sizeBytes: Long? = null,
)

@Immutable
data class TrackerLinkUi(
    val trackerSlug: String,
    val remoteId: Long,
    val remoteTitle: String,
    val status: String? = null,
    val score: Double? = null,
    val chaptersRead: Int? = null,
    val lastSyncedAt: Long = 0L,
)

@Immutable
data class BookReadStatsUi(
    val totalMinutes: Int = 0,
    val sessions: Int = 0,
    val lastReadAt: Long = 0L,
)

@Immutable
data class GlossaryItemUi(
    val id: Long,
    val bookId: Long?,
    val sourceTerm: String,
    val targetTerm: String,
    val pairLabel: String,
    val type: String,
    val note: String,
    val sourceLang: String = "auto",
    val targetLang: String = "id",
    val caseSensitive: Boolean = false,
)

@Immutable
data class DownloadItemUi(
    val id: Long,
    val bookTitle: String,
    val chapterTitle: String,
    val status: String,
    val progressPercent: Int,
)
