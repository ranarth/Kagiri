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
)

@Immutable
data class SampleChapterUi(
    val number: String,
    val title: String,
    val releaseDate: String,
    val isRead: Boolean = false,
)

@Immutable
data class GlossaryItemUi(
    val id: Long,
    val bookId: String?,
    val sourceTerm: String,
    val targetTerm: String,
    val pairLabel: String,
    val type: String,
    val note: String,
)

@Immutable
data class DownloadItemUi(
    val id: Long,
    val bookTitle: String,
    val chapterTitle: String,
    val status: String,
    val progressPercent: Int,
)

val InitialSampleBooks: List<SampleBookUi> = emptyList()

val InitialSampleGlossary: List<GlossaryItemUi> = emptyList()

val InitialSampleDownloads: List<DownloadItemUi> = emptyList()
