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
    val bookId: String?, // null = Global, non-null = This book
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

val InitialSampleBooks = listOf(
    SampleBookUi(
        id = "bk-1",
        title = "Chronicles of the Glass Sea",
        author = "R. Sato",
        source = "Komiku",
        status = "Ongoing",
        isCompleted = false,
        isLightNovel = false,
        genres = listOf("Fantasy", "Adventure", "Mystery"),
        description = "A navigator maps drifting archipelagos beneath an endless indigo sky where every tide carries echoes of older worlds.",
        chapters = listOf(
            SampleChapterUi("Ch. 14", "Lanterns Over Harbor Nine", "2026-12-28", false),
            SampleChapterUi("Ch. 13", "Salt and Ink", "2026-12-20", true),
            SampleChapterUi("Ch. 12", "The Second Horizon", "2026-12-11", true),
            SampleChapterUi("Ch. 11", "Quiet Meridians", "2026-12-02", true),
        ),
    ),
    SampleBookUi(
        id = "bk-2",
        title = "Notes from a Rainy Observatory",
        author = "K. Tanaka",
        source = "Royal Road",
        status = "Completed",
        isCompleted = true,
        isLightNovel = true,
        genres = listOf("Slice of Life", "Sci-Fi"),
        description = "Two night-shift archivists keep an abandoned mountain dome running while translating fragments of a forgotten radio log.",
        chapters = listOf(
            SampleChapterUi("Ch. 08", "Epilogue: Clear Dawn", "2026-11-30", true),
            SampleChapterUi("Ch. 07", "Signal on Band Four", "2026-11-22", true),
            SampleChapterUi("Ch. 06", "Winter Calibration", "2026-11-15", true),
        ),
    ),
    SampleBookUi(
        id = "bk-3",
        title = "Midnight Courier",
        author = "A. Pratama",
        source = "AsuraScans",
        status = "Ongoing",
        isCompleted = false,
        isLightNovel = false,
        genres = listOf("Action", "Urban"),
        description = "Delivering sealed parcels across a rain-slicked metropolis after midnight pays well—if you never read the labels.",
        chapters = listOf(
            SampleChapterUi("Ch. 22", "Dead Drop at Station West", "2026-12-29", false),
            SampleChapterUi("Ch. 21", "Amber Traffic", "2026-12-19", false),
            SampleChapterUi("Ch. 20", "Wrong Floor", "2026-12-09", true),
        ),
    ),
)

val InitialSampleGlossary = listOf(
    GlossaryItemUi(1L, null, "先輩", "Senpai", "JA → ID", "Honorific", "Biarkan tetap Senpai."),
    GlossaryItemUi(2L, null, "結界", "Penghalang", "JA → ID", "Term", "Istilah sihir pelindung."),
    GlossaryItemUi(3L, "bk-1", "潮見", "Shiomi", "JA → ID", "Place", "Nama pelabuhan utara."),
)

val InitialSampleDownloads = listOf(
    DownloadItemUi(1L, "Chronicles of the Glass Sea", "Ch. 14 — Lanterns Over Harbor Nine", "DOWNLOADING", 62),
    DownloadItemUi(2L, "Midnight Courier", "Ch. 22 — Dead Drop at Station West", "PENDING", 0),
    DownloadItemUi(3L, "Notes from a Rainy Observatory", "Ch. 08 — Epilogue: Clear Dawn", "COMPLETED", 100),
)
