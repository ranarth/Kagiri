package ranarth.kagiri

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.StartupState
import ranarth.kagiri.data.KagiriRepository
import ranarth.kagiri.data.LibraryBook
import ranarth.kagiri.data.ReadingStats
import ranarth.kagiri.data.SourceCatalogEntry
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.db.GlossaryEntryEntity
import ranarth.kagiri.ui.DownloadItemUi
import ranarth.kagiri.ui.GlossaryItemUi
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.components.KagiriAmbientBackdrop
import ranarth.kagiri.ui.navigation.KagiriBottomNav
import ranarth.kagiri.ui.navigation.KagiriRoute
import ranarth.kagiri.ui.navigation.KagiriTab
import ranarth.kagiri.ui.screens.BookDetailScreen
import ranarth.kagiri.ui.screens.DashboardScreen
import ranarth.kagiri.ui.screens.DownloadsScreen
import ranarth.kagiri.ui.screens.FinderScreen
import ranarth.kagiri.ui.screens.GlossarySettingsScreen
import ranarth.kagiri.ui.screens.LibraryScreen
import ranarth.kagiri.ui.screens.ManageExtensionsScreen
import ranarth.kagiri.ui.screens.MangaReaderScreen
import ranarth.kagiri.ui.screens.NetworkSettingsScreen
import ranarth.kagiri.ui.screens.NovelReaderScreen
import ranarth.kagiri.ui.screens.SettingsScreen
import ranarth.kagiri.ui.screens.TrackerSettingsScreen
import ranarth.kagiri.ui.screens.TranslationSettingsScreen
import ranarth.kagiri.ui.theme.GlassBlurMode
import ranarth.kagiri.ui.theme.KagiriBackgroundMode
import ranarth.kagiri.ui.theme.KagiriTheme
import ranarth.kagiri.ui.theme.KagiriThemeMode
import ranarth.kagiri.ui.theme.LocalKagiriColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as KagiriApplication

        setContent {
            val startupState by app.bootstrap.state.collectAsState()
            val settingsStore = remember { KagiriSettingsStore(this) }
            var themeMode by remember { mutableStateOf(settingsStore.themeMode) }
            var backgroundMode by remember { mutableStateOf(settingsStore.backgroundMode) }
            var glassBlurMode by remember { mutableStateOf(settingsStore.glassBlurMode) }

            KagiriTheme(themeMode = themeMode, glassBlurMode = glassBlurMode) {
                KagiriAmbientBackdrop(backgroundMode = backgroundMode) {
                    when (val state = startupState) {
                        is StartupState.Loading -> StartupGate()
                        is StartupState.Failed -> StartupError(state.cause.message ?: "Startup failed")
                        is StartupState.Ready -> {
                            val repository = remember {
                                KagiriRepository(this@MainActivity, settingsStore, app.database!!)
                            }
                            KagiriAppHost(
                                settingsStore = settingsStore,
                                repository = repository,
                                themeMode = themeMode,
                                backgroundMode = backgroundMode,
                                glassBlurMode = glassBlurMode,
                                onThemeModeChange = { themeMode = it; settingsStore.themeMode = it },
                                onBackgroundModeChange = { backgroundMode = it; settingsStore.backgroundMode = it },
                                onGlassBlurModeChange = { glassBlurMode = it; settingsStore.glassBlurMode = it },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StartupGate() {
    val colors = LocalKagiriColors.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = colors.cyan)
    }
}

@Composable
private fun StartupError(message: String) {
    val colors = LocalKagiriColors.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = message, color = colors.danger)
    }
}

@Composable
private fun KagiriAppHost(
    settingsStore: KagiriSettingsStore,
    repository: KagiriRepository,
    themeMode: KagiriThemeMode,
    backgroundMode: KagiriBackgroundMode,
    glassBlurMode: GlassBlurMode,
    onThemeModeChange: (KagiriThemeMode) -> Unit,
    onBackgroundModeChange: (KagiriBackgroundMode) -> Unit,
    onGlassBlurModeChange: (GlassBlurMode) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var importMessage by remember { mutableStateOf<String?>(null) }

    val library by repository.library.collectAsState(initial = emptyList())
    val readingStats by repository.readingStats.collectAsState(
        initial = ReadingStats(
            todayMinutes = 0,
            goalMinutes = settingsStore.readingGoalMinutes,
            yesterdayMinutes = 0,
            weekMinutes = List(7) { 0 },
            chaptersReadToday = 0,
        ),
    )
    val glossaryEntities by repository.glossaryGlobal.collectAsState(initial = emptyList())
    val downloadEntities by repository.downloads.collectAsState(initial = emptyList())
    val installedSourceIds by repository.installedSourceIds.collectAsState()

    var sourceCatalog by remember { mutableStateOf<List<SourceCatalogEntry>>(emptyList()) }
    LaunchedEffect(installedSourceIds) {
        if (sourceCatalog.isEmpty()) {
            repository.fetchSourceCatalog().onSuccess { sourceCatalog = it }
        }
    }
    val installedCatalog = remember(sourceCatalog, installedSourceIds) {
        sourceCatalog.filter { it.id in installedSourceIds }
    }

    val books = remember(library, sourceCatalog) {
        library.map { it.toUi(sourceCatalog) }
    }
    val glossary = remember(glossaryEntities) {
        glossaryEntities.map { it.toUi() }
    }
    val downloads = remember(downloadEntities, books) {
        downloadEntities.map { entity ->
            val book = books.firstOrNull { it.dbId == entity.bookId }
            val chapter = book?.chapters?.firstOrNull { it.dbId == entity.chapterId }
            DownloadItemUi(
                id = entity.id,
                bookTitle = book?.title ?: "Unknown book",
                chapterTitle = chapter?.let { chapterDisplayTitle(it) } ?: "Unknown chapter",
                status = entity.status,
                progressPercent = when {
                    entity.status == "COMPLETED" -> 100
                    entity.totalItems > 0 && entity.progress in 0..entity.totalItems ->
                        entity.progress * 100 / entity.totalItems
                    else -> entity.progress.coerceIn(0, 100)
                },
            )
        }
    }

    var currentRoute by remember { mutableStateOf<KagiriRoute>(KagiriRoute.Tab(KagiriTab.DASHBOARD)) }

    LaunchedEffect(importMessage) {
        val message = importMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        importMessage = null
    }

    fun openReader(book: SampleBookUi, chapter: SampleChapterUi?) {
        if (chapter == null) {
            currentRoute = KagiriRoute.BookDetail(book.id)
            return
        }
        if (book.dbId != 0L && chapter.dbId != 0L) {
            scope.launch { repository.recordChapterOpened(book.dbId, chapter.dbId) }
        }
        val chapterTitle = chapterDisplayTitle(chapter)
        currentRoute = if (book.isLightNovel) {
            KagiriRoute.NovelReader(book.id, chapterTitle)
        } else {
            KagiriRoute.MangaReader(book.id, chapterTitle)
        }
    }

    fun importBooks(uris: List<Uri>) {
        scope.launch {
            var imported = 0
            var firstError: String? = null
            uris.forEach { uri ->
                repository.importLocalBook(uri)
                    .onSuccess { imported++ }
                    .onFailure { error ->
                        if (firstError == null) firstError = error.message
                    }
            }
            val failed = uris.size - imported
            importMessage = when {
                failed == 0 && imported == 1 -> "Imported 1 book"
                failed == 0 -> "Imported $imported books"
                imported == 0 -> firstError ?: "Could not import the selected files"
                else -> "Imported $imported, failed $failed" +
                    (firstError?.let { ": $it" } ?: "")
            }
        }
    }

    BackHandler(enabled = currentRoute !is KagiriRoute.Tab) {
        currentRoute = when (currentRoute) {
            is KagiriRoute.SettingsNetwork,
            is KagiriRoute.SettingsGlossary,
            is KagiriRoute.SettingsTranslation,
            is KagiriRoute.SettingsTracker,
            is KagiriRoute.Downloads,
            -> KagiriRoute.Tab(KagiriTab.SETTINGS)
            is KagiriRoute.ManageExtensions -> KagiriRoute.Tab(KagiriTab.FINDER)
            is KagiriRoute.MangaReader -> KagiriRoute.BookDetail((currentRoute as KagiriRoute.MangaReader).bookId)
            is KagiriRoute.NovelReader -> KagiriRoute.BookDetail((currentRoute as KagiriRoute.NovelReader).bookId)
            else -> KagiriRoute.Tab(KagiriTab.LIBRARY)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val route = currentRoute) {
            is KagiriRoute.Tab -> when (route.tab) {
                KagiriTab.DASHBOARD -> DashboardScreen(
                    books = books,
                    stats = readingStats,
                    onOpenBook = { currentRoute = KagiriRoute.BookDetail(it) },
                    onContinueBook = { book ->
                        val chapter = book.chapters.firstOrNull { it.dbId != 0L && it.dbId == book.lastChapterId }
                            ?: book.chapters.firstOrNull { !it.isRead }
                            ?: book.chapters.lastOrNull()
                        openReader(book, chapter)
                    },
                )
                KagiriTab.LIBRARY -> LibraryScreen(
                    books = books,
                    onOpenBook = { currentRoute = KagiriRoute.BookDetail(it) },
                    onImportBooks = { importBooks(it) },
                )
                KagiriTab.FINDER -> FinderScreen(
                    installedCatalog = installedCatalog,
                    onOpenExtensions = { currentRoute = KagiriRoute.ManageExtensions },
                )
                KagiriTab.SETTINGS -> SettingsScreen(
                    themeMode = themeMode,
                    backgroundMode = backgroundMode,
                    glassBlurMode = glassBlurMode,
                    onThemeModeChange = onThemeModeChange,
                    onBackgroundModeChange = onBackgroundModeChange,
                    onGlassBlurModeChange = onGlassBlurModeChange,
                    onOpenNetwork = { currentRoute = KagiriRoute.SettingsNetwork },
                    onOpenGlossary = { currentRoute = KagiriRoute.SettingsGlossary },
                    onOpenTranslation = { currentRoute = KagiriRoute.SettingsTranslation },
                    onOpenTracker = { currentRoute = KagiriRoute.SettingsTracker },
                    onOpenDownloads = { currentRoute = KagiriRoute.Downloads },
                )
            }
            is KagiriRoute.BookDetail -> {
                val book = books.firstOrNull { it.id == route.bookId }
                if (book == null) {
                    LibraryScreen(
                        books = books,
                        onOpenBook = { currentRoute = KagiriRoute.BookDetail(it) },
                        onImportBooks = { importBooks(it) },
                    )
                } else {
                    BookDetailScreen(
                        book = book,
                        onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.LIBRARY) },
                        onReadChapter = { chapter -> openReader(book, chapter) },
                        onDownloadChapter = { chapter ->
                            if (book.dbId != 0L && chapter.dbId != 0L) {
                                scope.launch { repository.enqueueDownload(book.dbId, chapter.dbId) }
                            }
                        },
                    )
                }
            }
            is KagiriRoute.MangaReader -> MangaReaderScreen(
                chapterTitle = route.chapterTitle,
                onBack = { currentRoute = KagiriRoute.BookDetail(route.bookId) },
                onSessionEnd = { minutes ->
                    scope.launch { repository.addReadingMinutes(minutes) }
                },
            )
            is KagiriRoute.NovelReader -> NovelReaderScreen(
                chapterTitle = route.chapterTitle,
                onBack = { currentRoute = KagiriRoute.BookDetail(route.bookId) },
                onSessionEnd = { minutes ->
                    scope.launch { repository.addReadingMinutes(minutes) }
                },
            )
            is KagiriRoute.SettingsNetwork -> NetworkSettingsScreen(
                settingsStore = settingsStore,
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsGlossary -> GlossarySettingsScreen(
                items = glossary,
                onAddTerm = { item ->
                    scope.launch {
                        repository.upsertGlossary(
                            GlossaryEntryEntity(
                                id = item.id,
                                bookId = item.bookId,
                                sourceTerm = item.sourceTerm,
                                targetTerm = item.targetTerm,
                                sourceLang = settingsStore.translationSourceLang,
                                targetLang = settingsStore.translationTargetLang.ifBlank { "id" },
                                type = item.type.uppercase(),
                                note = item.note.ifBlank { null },
                            ),
                        )
                    }
                },
                onDeleteTerm = { id ->
                    glossaryEntities.firstOrNull { it.id == id }?.let { entity ->
                        scope.launch { repository.deleteGlossary(entity) }
                    }
                },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsTranslation -> TranslationSettingsScreen(
                settingsStore = settingsStore,
                onTestTranslate = { text -> repository.translate(text) },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsTracker -> TrackerSettingsScreen(
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.ManageExtensions -> ManageExtensionsScreen(
                installedSourceIds = installedSourceIds,
                onFetchCatalog = { repository.fetchSourceCatalog() },
                onInstallSource = { entry -> repository.installSource(entry) },
                onRemoveSource = { id -> runCatching { repository.removeSource(id) } },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.FINDER) },
            )
            is KagiriRoute.Downloads -> DownloadsScreen(
                items = downloads,
                onRemoveDownload = { id ->
                    scope.launch { repository.removeDownload(id) }
                },
                onClearCompleted = {
                    scope.launch { repository.clearCompletedDownloads() }
                },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
        }

        if (currentRoute is KagiriRoute.Tab) {
            KagiriBottomNav(
                activeTab = (currentRoute as KagiriRoute.Tab).tab,
                onSelectTab = { currentRoute = KagiriRoute.Tab(it) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 110.dp),
        )
    }
}

private fun LibraryBook.toUi(catalog: List<SourceCatalogEntry>): SampleBookUi {
    val chapterUis = chapters.map { it.toUi() }
    val lastChapter = chapterUis.firstOrNull { it.dbId != 0L && it.dbId == lastChapterId }
    val progressPercent = lastChapter?.progressPercent?.takeIf { it > 0 }
        ?: if (chapterUis.isEmpty()) {
            0
        } else {
            chapterUis.count { it.isRead } * 100 / chapterUis.size
        }
    return SampleBookUi(
        id = book.id.toString(),
        title = book.title,
        author = book.author.orEmpty(),
        source = catalog.firstOrNull { it.id == book.sourceId }?.name
            ?: if (book.sourceId.equals("local", ignoreCase = true)) "Local" else book.sourceId,
        status = statusLabel(book.status),
        isCompleted = book.status.contains("COMPLET", ignoreCase = true),
        isLightNovel = book.mediaType.contains("NOVEL", ignoreCase = true),
        genres = book.genres.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        description = book.description.orEmpty(),
        chapters = chapterUis,
        dbId = book.id,
        lastReadAt = lastReadAt,
        lastChapterId = lastChapterId,
        progressPercent = progressPercent,
        coverUrl = book.coverUrl,
    )
}

private fun ChapterEntity.toUi(): SampleChapterUi {
    val numberLabel = chapterNumber?.let { "Ch. ${formatChapterNumber(it)}" } ?: "Chapter"
    return SampleChapterUi(
        number = numberLabel,
        title = title.ifBlank { numberLabel },
        releaseDate = releaseDate?.let {
            SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(it))
        } ?: "",
        isRead = isRead,
        dbId = id,
        releaseDateMillis = releaseDate,
        progressPercent = when {
            isRead -> 100
            totalPages > 0 -> (lastPageRead * 100 / totalPages).coerceIn(0, 100)
            else -> 0
        },
    )
}

private fun GlossaryEntryEntity.toUi(): GlossaryItemUi = GlossaryItemUi(
    id = id,
    bookId = bookId,
    sourceTerm = sourceTerm,
    targetTerm = targetTerm,
    pairLabel = "${languageLabel(sourceLang)} → ${languageLabel(targetLang)}",
    type = type.lowercase().replaceFirstChar { it.uppercase() },
    note = note.orEmpty(),
    sourceLang = sourceLang,
    targetLang = targetLang,
)

private fun chapterDisplayTitle(chapter: SampleChapterUi): String =
    if (chapter.title == chapter.number) chapter.number else "${chapter.number} · ${chapter.title}"

private fun formatChapterNumber(number: Double): String =
    BigDecimal.valueOf(number).stripTrailingZeros().toPlainString()

private fun statusLabel(status: String): String {
    val normalized = status.trim().uppercase()
    return when {
        normalized.isBlank() || normalized == "UNKNOWN" -> "Unknown"
        normalized.contains("COMPLET") -> "Completed"
        normalized.contains("ONGOING") -> "Ongoing"
        normalized.contains("HIATUS") -> "Hiatus"
        normalized.contains("CANCEL") -> "Cancelled"
        else -> status.trim().lowercase().replaceFirstChar { it.uppercase() }
    }
}

private fun languageLabel(language: String): String =
    if (language.equals("auto", ignoreCase = true)) "Auto" else language.uppercase()
