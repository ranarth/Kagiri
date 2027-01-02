package ranarth.kagiri

import android.content.Intent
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import ranarth.kagiri.auth.TrackerId
import androidx.core.content.FileProvider
import ranarth.kagiri.core.BookExportFormat
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.scheduleReadingGoalReminder
import ranarth.kagiri.core.NovelBlock
import ranarth.kagiri.core.htmlToNovelBlocks
import ranarth.kagiri.core.translationProviderLabel
import ranarth.kagiri.core.StartupState
import ranarth.kagiri.data.KagiriRepository
import ranarth.kagiri.data.LibraryBook
import ranarth.kagiri.data.MigrationCandidate
import ranarth.kagiri.data.ReadingStats
import ranarth.kagiri.data.SourceCatalogEntry
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.db.GlossaryEntryEntity
import ranarth.kagiri.sourceapi.ChapterContent
import ranarth.kagiri.sourceapi.SourceBook
import ranarth.kagiri.ui.BookExportFormatUi
import ranarth.kagiri.ui.BookReadStatsUi
import ranarth.kagiri.ui.MigrationCandidateUi
import ranarth.kagiri.ui.MigrationPreviewUi
import ranarth.kagiri.ui.MigrationSearchUi
import ranarth.kagiri.ui.DownloadItemUi
import ranarth.kagiri.ui.TrackerLinkUi
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.kagiriStringsFor
import ranarth.kagiri.ui.GlossaryItemUi
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.components.KagiriAmbientBackdrop
import ranarth.kagiri.ui.components.KagiriContentHazeSource
import ranarth.kagiri.ui.components.KagiriOverlayHost
import ranarth.kagiri.ui.components.KagiriOverlayHostState
import ranarth.kagiri.ui.components.LocalKagiriOverlayHost
import ranarth.kagiri.ui.navigation.KagiriBottomNav
import ranarth.kagiri.ui.navigation.KagiriRoute
import ranarth.kagiri.ui.navigation.KagiriTab
import ranarth.kagiri.ui.screens.AboutSettingsScreen
import ranarth.kagiri.ui.screens.AppearanceSettingsScreen
import ranarth.kagiri.ui.screens.BookDetailScreen
import ranarth.kagiri.ui.screens.ChapterRangeAction
import ranarth.kagiri.ui.screens.BackupSettingsScreen
import ranarth.kagiri.ui.screens.DataStorageSettingsScreen
import ranarth.kagiri.ui.screens.LibrarySettingsScreen
import ranarth.kagiri.ui.screens.ReaderSettingsScreen
import ranarth.kagiri.ui.screens.UpdatesSettingsScreen
import ranarth.kagiri.ui.screens.formatStorageSize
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
import ranarth.kagiri.ui.screens.SourceBrowseScreen
import ranarth.kagiri.ui.screens.TrackerSettingsScreen
import ranarth.kagiri.ui.screens.TranslationSettingsScreen
import ranarth.kagiri.ui.theme.GlassBlurMode
import ranarth.kagiri.ui.theme.KagiriBackgroundMode
import ranarth.kagiri.ui.theme.KagiriTheme
import ranarth.kagiri.ui.theme.KagiriThemeMode
import ranarth.kagiri.ui.theme.LocalKagiriColors
import ranarth.kagiri.visionapp.VisionPageTranslator
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ranarth.kagiri.data.AutoBackupScheduler.apply(this)

        val app = application as KagiriApplication

        setContent {
            val startupState by app.bootstrap.state.collectAsState()
            val settingsStore = remember { KagiriSettingsStore(this) }
            var themeMode by remember { mutableStateOf(settingsStore.themeMode) }
            var backgroundMode by remember { mutableStateOf(settingsStore.backgroundMode) }
            var glassBlurMode by remember { mutableStateOf(settingsStore.glassBlurMode) }
            var customBackgroundPath by remember { mutableStateOf(settingsStore.customBackgroundPath) }
            var scaleTick by remember { mutableStateOf(0) }
            var appLanguage by remember { mutableStateOf(settingsStore.appLanguage) }
            val baseDensity = LocalDensity.current
            val scaledDensity = remember(baseDensity, scaleTick) {
                Density(
                    density = baseDensity.density * settingsStore.uiScalePercent / 100f,
                    fontScale = baseDensity.fontScale * settingsStore.textScalePercent / 100f,
                )
            }

            KagiriTheme(themeMode = themeMode, glassBlurMode = glassBlurMode) {
              CompositionLocalProvider(
                LocalDensity provides scaledDensity,
                LocalKagiriStrings provides kagiriStringsFor(appLanguage),
              ) {
                KagiriAmbientBackdrop(
                    backgroundMode = backgroundMode,
                    customBackgroundPath = customBackgroundPath,
                ) {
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
                                onScaleChange = { scaleTick++ },
                                onLanguageChange = { appLanguage = it },
                                onCustomBackgroundChange = { customBackgroundPath = it },
                            )
                        }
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
    onScaleChange: () -> Unit,
    onCustomBackgroundChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val overlayHostState = remember { KagiriOverlayHostState() }
    val snackbarHostState = remember { SnackbarHostState() }
    var importMessage by remember { mutableStateOf<String?>(null) }

    val cachedBooks by repository.books.collectAsState(initial = emptyList())
    val readingStats by repository.readingStats.collectAsState(
        initial = ReadingStats(
            todayMinutes = 0,
            goalMinutes = settingsStore.readingGoalMinutes,
            yesterdayMinutes = 0,
            weekMinutes = List(7) { 0 },
            chaptersReadToday = 0,
        ),
    )
    val glossaryEntities by repository.glossaryAll.collectAsState(initial = emptyList())
    val trackerLinkEntities by repository.trackerLinks.collectAsState(initial = emptyList())
    val shelves by repository.observeShelves().collectAsState(initial = emptyList())
    val bookReadingStatsEntities by repository.bookReadingStats
        .collectAsState(initial = emptyList())
    val downloadEntities by repository.downloads.collectAsState(initial = emptyList())
    val installedSourceIds by repository.installedSourceIds.collectAsState()
    val disabledSourceIds by repository.disabledSourceIds.collectAsState()

    var sourceCatalog by remember { mutableStateOf<List<SourceCatalogEntry>>(emptyList()) }
    var pinnedSourceIds by remember { mutableStateOf(settingsStore.pinnedSources) }
    var goalMinutes by remember { mutableStateOf(settingsStore.readingGoalMinutes) }
    var goalReminderEnabled by remember { mutableStateOf(settingsStore.readingGoalReminderEnabled) }
    var settingsTick by remember { mutableStateOf(0) }
    var libraryViewMode by remember(settingsTick) {
        mutableStateOf(settingsStore.libraryViewMode)
    }
    LaunchedEffect(installedSourceIds) {
        if (sourceCatalog.isEmpty()) {
            repository.fetchSourceCatalog().onSuccess { sourceCatalog = it }
        }
    }
    val installedCatalog = remember(sourceCatalog, installedSourceIds, disabledSourceIds) {
        sourceCatalog.filter { it.id in installedSourceIds && it.id !in disabledSourceIds }
    }

    val books = remember(cachedBooks, sourceCatalog) {
        cachedBooks.map { it.toUi(sourceCatalog) }
    }
    val libraryBooks = remember(books) { books.filter { it.isInLibrary } }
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
    var translationSettingsSection by remember { mutableStateOf("provider") }
    var activeChapter by remember { mutableStateOf<SampleChapterUi?>(null) }
    var chapterContent by remember { mutableStateOf<ChapterContent?>(null) }
    var chapterLoading by remember { mutableStateOf(false) }
    var chapterError by remember { mutableStateOf<String?>(null) }
    var pendingBook by remember { mutableStateOf<SampleBookUi?>(null) }
    var detailRefreshingKey by remember { mutableStateOf<String?>(null) }
    var detailRefreshError by remember { mutableStateOf<Pair<String, String>?>(null) }
    var migrationCandidates by remember {
        mutableStateOf<Map<String, MigrationCandidate>>(emptyMap())
    }

    fun detailKey(sourceId: String, url: String) = "$sourceId|$url"

    fun refreshBookDetail(entry: SourceCatalogEntry, book: SourceBook) {
        val key = detailKey(entry.id, book.url)
        if (detailRefreshingKey == key) return
        detailRefreshingKey = key
        detailRefreshError = null
        scope.launch {
            repository.refreshSourceBook(entry, book)
                .onFailure { failure ->
                    if (detailRefreshingKey == key) {
                        detailRefreshError = key to (failure.message
                            ?: "Could not load chapters from ${entry.name}")
                    }
                }
            if (detailRefreshingKey == key) detailRefreshingKey = null
        }
    }

    fun openSourceBook(entry: SourceCatalogEntry, book: SourceBook) {
        val cached = books.firstOrNull { it.sourceId == entry.id && it.url == book.url }
        val optimistic = cached ?: SampleBookUi(
            id = "pending:${entry.id}:${book.url}",
            title = book.title,
            author = book.author.orEmpty(),
            source = entry.name,
            status = statusLabel(book.status.name),
            isCompleted = book.status.name.contains("COMPLET", ignoreCase = true),
            isLightNovel = book.mediaType.name == "LIGHT_NOVEL" ||
                entry.contentType.contains("novel", ignoreCase = true),
            genres = book.genres,
            description = book.description.orEmpty(),
            chapters = emptyList(),
            coverUrl = book.coverUrl,
            sourceId = entry.id,
            url = book.url,
            rating = book.rating,
            ratingCount = book.ratingCount,
            isInLibrary = cached?.isInLibrary ?: false,
        )
        pendingBook = optimistic
        currentRoute = KagiriRoute.BookDetail(optimistic.id)
        scope.launch {
            repository.seedSourceBook(entry, book).onSuccess { bookId ->
                val pending = pendingBook
                if (pending != null && pending.sourceId == entry.id &&
                    pending.url == book.url && pending.dbId == 0L
                ) {
                    pendingBook = pending.copy(id = bookId.toString(), dbId = bookId)
                    if (currentRoute is KagiriRoute.BookDetail) {
                        currentRoute = KagiriRoute.BookDetail(bookId.toString())
                    }
                }
            }
        }
        refreshBookDetail(entry, book)
    }

    LaunchedEffect(Unit) {
        scheduleReadingGoalReminder(settingsStore.appContext)
        repository.repairLocalBooks()
    }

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
        activeChapter = chapter
        chapterContent = null
        chapterError = null
        val entry = sourceCatalog.firstOrNull { it.id == book.sourceId }
        if (book.sourceId == "local" && book.dbId != 0L && chapter.dbId != 0L) {
            chapterLoading = true
            scope.launch {
                repository.loadLocalChapterContent(book.dbId, chapter.dbId)
                    .onSuccess { chapterContent = it }
                    .onFailure { chapterError = it.message ?: "Could not load chapter" }
                chapterLoading = false
            }
        } else if (entry != null && chapter.url.isNotBlank()) {
            chapterLoading = true
            scope.launch {
                val downloaded = if (book.isLightNovel && book.dbId != 0L &&
                    chapter.dbId != 0L
                ) {
                    repository.loadDownloadedChapterContent(book.dbId, chapter.dbId)
                } else {
                    null
                }
                (downloaded ?: repository.loadChapterContent(entry, chapter.url))
                    .onSuccess { chapterContent = it }
                    .onFailure { chapterError = it.message ?: "Could not load chapter" }
                chapterLoading = false
            }
        } else if (book.sourceId != "local") {
            chapterError = "Source is not installed, reinstall it from Extensions to read."
        }
        currentRoute = if (book.isLightNovel) {
            KagiriRoute.NovelReader(book.id, chapterTitle)
        } else {
            KagiriRoute.MangaReader(book.id, chapterTitle)
        }
    }

    fun recordReaderProgress(
        bookId: Long?,
        chapterId: Long?,
        position: Int,
        total: Int,
        completed: Boolean,
    ) {
        if (bookId == null || chapterId == null) return
        scope.launch {
            val newlyRead = repository.recordChapterProgress(
                bookId = bookId,
                chapterId = chapterId,
                position = position,
                total = total,
                completed = completed,
            )
            if (newlyRead) {
                repository.autoSyncTrackers(
                    bookId = bookId,
                    trigger = "after_reading",
                )
            }
        }
    }

    fun advanceReader(book: SampleBookUi, targetIndex: Int) {
        val target = book.chapters.getOrNull(targetIndex) ?: return
        val current = activeChapter
        if (book.dbId != 0L && current != null && current.dbId != 0L &&
            current.dbId != target.dbId
        ) {
            scope.launch {
                repository.markChapterRead(current.dbId, true)
                repository.autoSyncTrackers(
                    bookId = book.dbId,
                    trigger = "after_reading",
                )
            }
        }
        openReader(book, target)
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

    fun applyChapterRangeAction(
        book: SampleBookUi,
        action: ChapterRangeAction,
        chapters: List<SampleChapterUi>,
    ) {
        val selected = chapters.filter { it.dbId != 0L }
        if (book.dbId == 0L || selected.isEmpty()) {
            importMessage = "Those chapters are not saved in the library yet."
            return
        }
        scope.launch {
            when (action) {
                ChapterRangeAction.MARK_READ,
                ChapterRangeAction.MARK_UNREAD -> {
                    val isRead = action == ChapterRangeAction.MARK_READ
                    selected.forEach { repository.markChapterRead(it.dbId, isRead) }
                    if (isRead) {
                        repository.autoSyncTrackers(
                            bookId = book.dbId,
                            trigger = "marked_read",
                        )
                    }
                    importMessage = if (isRead) {
                        "Marked ${selected.size} chapters as read"
                    } else {
                        "Marked ${selected.size} chapters as unread"
                    }
                }
                ChapterRangeAction.DOWNLOAD -> {
                    selected.forEach { chapter ->
                        repository.enqueueDownload(book.dbId, chapter.dbId)
                    }
                    importMessage = "Queued ${selected.size} chapters for download"
                    repository.processDownloadQueue(sourceCatalog)
                }
                ChapterRangeAction.DELETE_DOWNLOADS -> {
                    val deleted = repository.deleteChapterDownloads(
                        book.dbId,
                        selected.map { it.dbId },
                    )
                    importMessage = "Deleted downloads for $deleted chapters"
                }
                ChapterRangeAction.DELETE_TRANSLATIONS -> {
                    var renderedDeleted = 0
                    var pageLoadFailures = 0
                    if (!book.isLightNovel) {
                        val entry = sourceCatalog.firstOrNull { it.id == book.sourceId }
                        selected.forEach { chapter ->
                            val content = when {
                                book.sourceId == "local" ->
                                    repository.loadLocalChapterContent(
                                        book.dbId,
                                        chapter.dbId,
                                    )
                                entry != null && chapter.url.isNotBlank() ->
                                    repository.loadChapterContent(entry, chapter.url)
                                else -> Result.failure(
                                    IllegalStateException("Source is not installed"),
                                )
                            }
                            val pages = (content.getOrNull()
                                as? ChapterContent.MangaPages)
                                ?.pages?.map { it.imageUrl }.orEmpty()
                            if (pages.isEmpty()) {
                                pageLoadFailures++
                            } else {
                                renderedDeleted += VisionPageTranslator
                                    .deleteRenderedPages(
                                        context = settingsStore.appContext,
                                        pageUrls = pages,
                                        settingsStore = settingsStore,
                                        bookId = book.dbId,
                                    )
                            }
                        }
                    }
                    val cachedDeleted = repository.deleteChapterTranslations(
                        book.dbId,
                        selected.map { it.dbId },
                    )
                    importMessage = buildString {
                        append("Deleted translations for ${selected.size} chapters")
                        append(" ($cachedDeleted cached, $renderedDeleted rendered pages)")
                        if (pageLoadFailures > 0) {
                            append("; $pageLoadFailures chapter page lists could not load")
                        }
                    }
                }
                ChapterRangeAction.TRANSLATE -> {
                    importMessage = "Translating ${selected.size} chapters..."
                    var translatedChapters = 0
                    var failedChapters = 0
                    var firstError: String? = null
                    val entry = sourceCatalog.firstOrNull { it.id == book.sourceId }
                    selected.forEach { chapter ->
                        val contentResult = when {
                            book.sourceId == "local" ->
                                repository.loadLocalChapterContent(
                                    book.dbId,
                                    chapter.dbId,
                                )
                            entry != null && chapter.url.isNotBlank() ->
                                repository.loadChapterContent(entry, chapter.url)
                            else -> Result.failure(
                                IllegalStateException(
                                    "Source is not installed, reinstall it " +
                                        "from Extensions to translate.",
                                ),
                            )
                        }
                        val content = contentResult.getOrNull()
                        if (content == null) {
                            failedChapters++
                            if (firstError == null) {
                                firstError = contentResult.exceptionOrNull()?.message
                            }
                            return@forEach
                        }
                        val chapterResult = runCatching {
                            when (content) {
                                is ChapterContent.MangaPages -> {
                                    if (content.pages.isEmpty()) {
                                        throw IllegalStateException(
                                            "No pages returned for this chapter",
                                        )
                                    }
                                    content.pages.forEach { page ->
                                        VisionPageTranslator.translateCurrentPage(
                                            context = settingsStore.appContext,
                                            pageUrl = page.imageUrl,
                                            settingsStore = settingsStore,
                                            forceRetranslate = false,
                                            bookId = book.dbId,
                                            chapterId = chapter.dbId,
                                        ).getOrThrow()
                                    }
                                }
                                is ChapterContent.NovelHtml -> {
                                    val paragraphs = htmlToParagraphs(content.html)
                                    if (paragraphs.isEmpty()) {
                                        throw IllegalStateException(
                                            "No text returned for this chapter",
                                        )
                                    }
                                    paragraphs.forEach { paragraph ->
                                        repository.translate(
                                            paragraph,
                                            bookId = book.dbId,
                                            chapterId = chapter.dbId,
                                        ).getOrThrow()
                                    }
                                }
                            }
                        }
                        chapterResult
                            .onSuccess { translatedChapters++ }
                            .onFailure { error ->
                                failedChapters++
                                if (firstError == null) firstError = error.message
                            }
                    }
                    importMessage = buildString {
                        append("Translated $translatedChapters of ")
                        append("${selected.size} chapters")
                        if (failedChapters > 0) {
                            append(", $failedChapters failed")
                            firstError?.let { append(": $it") }
                        }
                    }
                }
            }
        }
    }

    BackHandler(enabled = currentRoute !is KagiriRoute.Tab) {
        currentRoute = when (currentRoute) {
            is KagiriRoute.SettingsAppearance,
            is KagiriRoute.SettingsLibrary,
            is KagiriRoute.SettingsUpdates,
            is KagiriRoute.SettingsReader,
            is KagiriRoute.SettingsNetwork,
            is KagiriRoute.SettingsDataStorage,
            is KagiriRoute.SettingsBackup,
            is KagiriRoute.SettingsAbout,
            is KagiriRoute.SettingsGlossary,
            is KagiriRoute.SettingsTranslation,
            is KagiriRoute.SettingsTracker,
            is KagiriRoute.Downloads,
            -> KagiriRoute.Tab(KagiriTab.SETTINGS)
            is KagiriRoute.ManageExtensions -> KagiriRoute.Tab(KagiriTab.FINDER)
            is KagiriRoute.SourceBrowse -> KagiriRoute.Tab(KagiriTab.FINDER)
            is KagiriRoute.MangaReader -> KagiriRoute.BookDetail((currentRoute as KagiriRoute.MangaReader).bookId)
            is KagiriRoute.NovelReader -> KagiriRoute.BookDetail((currentRoute as KagiriRoute.NovelReader).bookId)
            else -> KagiriRoute.Tab(KagiriTab.LIBRARY)
        }
    }

    CompositionLocalProvider(LocalKagiriOverlayHost provides overlayHostState) {
    Box(modifier = Modifier.fillMaxSize()) {
      KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
        when (val route = currentRoute) {
            is KagiriRoute.Tab -> when (route.tab) {
                KagiriTab.DASHBOARD -> DashboardScreen(
                    books = books,
                    stats = readingStats.copy(goalMinutes = goalMinutes),
                    goalReminderEnabled = goalReminderEnabled,
                    goalReminderHour = settingsStore.readingGoalReminderHour,
                    goalReminderMinute = settingsStore.readingGoalReminderMinute,
                    onSaveGoal = { goal, reminder ->
                        settingsStore.readingGoalMinutes = goal
                        settingsStore.readingGoalReminderEnabled = reminder
                        goalMinutes = goal
                        goalReminderEnabled = reminder
                        settingsTick++
                        scheduleReadingGoalReminder(settingsStoreContext(settingsStore))
                    },
                    onOpenBook = { currentRoute = KagiriRoute.BookDetail(it) },
                    hasInstalledSource = installedCatalog.isNotEmpty(),
                    onContinueBook = { book ->
                        val chapter = book.chapters.firstOrNull { it.dbId != 0L && it.dbId == book.lastChapterId }
                            ?: book.chapters.firstOrNull { !it.isRead }
                            ?: book.chapters.lastOrNull()
                        openReader(book, chapter)
                    },
                )
                KagiriTab.LIBRARY -> LibraryScreen(
                    books = libraryBooks,
                    columns = settingsStore.libraryColumns,
                    viewMode = libraryViewMode,
                    onViewModeChange = { mode ->
                        libraryViewMode = mode
                        settingsStore.libraryViewMode = mode
                    },
                    sortMode = settingsStore.librarySort,
                    onOpenBook = { currentRoute = KagiriRoute.BookDetail(it) },
                    onImportBooks = { importBooks(it) },
                    onRemoveBooks = { ids ->
                        scope.launch { ids.forEach { repository.removeFromLibrary(it) } }
                    },
                    shelves = shelves,
                    onMoveBooksToShelf = { ids, shelf -> scope.launch { repository.moveBooksToShelf(ids, shelf) } },
                    onMarkBooksRead = { ids, read -> scope.launch { repository.markBooksRead(ids, read) } },
                )
                KagiriTab.FINDER -> FinderScreen(
                    installedCatalog = installedCatalog,
                    savedCounts = remember(libraryBooks, installedCatalog) {
                        installedCatalog.associate { entry ->
                            entry.id to libraryBooks.count { book ->
                                book.source.equals(entry.name, ignoreCase = true)
                            }
                        }
                    },
                    spotlightBooks = books.filter { it.lastReadAt > 0L }.take(6),
                    pinnedSourceIds = pinnedSourceIds,
                    onTogglePin = { id ->
                        pinnedSourceIds = if (id in pinnedSourceIds) {
                            pinnedSourceIds - id
                        } else {
                            pinnedSourceIds + id
                        }
                        settingsStore.pinnedSources = pinnedSourceIds
                    },
                    onOpenExtensions = { currentRoute = KagiriRoute.ManageExtensions },
                    onOpenBook = { currentRoute = KagiriRoute.BookDetail(it) },
                    onBrowseSource = { entry ->
                        currentRoute = KagiriRoute.SourceBrowse(entry.id)
                    },
                    onGlobalSearch = { entry, query ->
                        repository.searchSource(entry, query)
                    },
                    onOpenSourceBook = { entry, book ->
                        openSourceBook(entry, book)
                    },
                )
                KagiriTab.SETTINGS -> {
                    val tick = settingsTick
                    SettingsScreen(
                        appearanceSubtitle = "${when (themeMode) { KagiriThemeMode.FROSTED_DARK -> "iOS Dark Glass"; KagiriThemeMode.FROSTED_LIGHT -> "iOS Frosted Glass"; KagiriThemeMode.SYSTEM -> "System" }} \u00b7 Scale ${settingsStore.uiScalePercent}%",
                        librarySubtitle = "${settingsStore.libraryColumns} columns \u00b7 ${if (libraryViewMode == "list") "List" else "Grid"}",
                        updatesSubtitle = if (settingsStore.updatesAutoCheck) {
                            "Library \u00b7 Every ${settingsStore.updatesIntervalHours} hours"
                        } else {
                            "Library \u00b7 Manual"
                        },
                        readerSubtitle = "${settingsStore.readerFontSizeSp} sp \u00b7 ${settingsStore.readerLineHeightPercent}% line height",
                        trackerSubtitle = "9 available",
                        translationSubtitle = "${translationProviderLabel(settingsStore.translationProvider)} \u00b7 Fallback ${if (settingsStore.translationFallbackProvider == "off") "off" else "on"}",
                        glossarySubtitle = "${glossary.size} of ${glossary.size} rules on",
                        networkSubtitle = "DNS Over HTTPS \u00b7 ${settingsStore.dohProvider.displayName}",
                        storageSubtitle = "Used: ${formatStorageSize(storageUsedBytes(settingsStore))}",
                        backupSubtitle = if (ranarth.kagiri.data.BackupSettingsStore(settingsStore.appContext).autoBackupEnabled) {
                            "Auto backup is on"
                        } else {
                            "Auto backup is off"
                        },
                        aboutSubtitle = "Kagiri v${ranarth.kagiri.BuildConfig.VERSION_NAME} \u00b7 Check updates",
                        onOpenAppearance = { currentRoute = KagiriRoute.SettingsAppearance },
                        onOpenLibrarySettings = { currentRoute = KagiriRoute.SettingsLibrary },
                        onOpenUpdates = { currentRoute = KagiriRoute.SettingsUpdates },
                        onOpenDownloads = { currentRoute = KagiriRoute.Downloads },
                        onOpenReader = { currentRoute = KagiriRoute.SettingsReader },
                        onOpenTracker = { currentRoute = KagiriRoute.SettingsTracker },
                        onOpenTranslation = { currentRoute = KagiriRoute.SettingsTranslation },
                        onOpenGlossary = { currentRoute = KagiriRoute.SettingsGlossary },
                        onOpenNetwork = { currentRoute = KagiriRoute.SettingsNetwork },
                        onOpenDataStorage = { currentRoute = KagiriRoute.SettingsDataStorage },
                        onOpenBackup = { currentRoute = KagiriRoute.SettingsBackup },
                        onOpenAbout = { currentRoute = KagiriRoute.SettingsAbout },
                    )
                }
            }
            is KagiriRoute.BookDetail -> {
                val book = books.firstOrNull { it.id == route.bookId }
                    ?: pendingBook?.takeIf { it.id == route.bookId }
                if (book == null) {
                    LibraryScreen(
                        books = libraryBooks,
                        columns = settingsStore.libraryColumns,
                        viewMode = libraryViewMode,
                        onViewModeChange = { mode ->
                            libraryViewMode = mode
                            settingsStore.libraryViewMode = mode
                        },
                        sortMode = settingsStore.librarySort,
                        onOpenBook = { currentRoute = KagiriRoute.BookDetail(it) },
                        onImportBooks = { importBooks(it) },
                        shelves = shelves,
                        onMoveBooksToShelf = { ids, shelf -> scope.launch { repository.moveBooksToShelf(ids, shelf) } },
                        onMarkBooksRead = { ids, read -> scope.launch { repository.markBooksRead(ids, read) } },
                    )
                } else {
                    BookDetailScreen(
                        book = book,
                        onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.LIBRARY) },
                        onReadChapter = { chapter -> openReader(book, chapter) },
                        onDownloadChapter = { chapter ->
                            if (book.dbId != 0L && chapter.dbId != 0L) {
                                scope.launch {
                                    repository.enqueueDownload(book.dbId, chapter.dbId)
                                    repository.processDownloadQueue(sourceCatalog)
                                }
                            }
                        },
                        onToggleLibrary = {
                            if (book.dbId != 0L) {
                                scope.launch {
                                    if (book.isInLibrary) {
                                        repository.removeFromLibrary(book.dbId)
                                    } else {
                                        repository.addToLibrary(book.dbId)
                                    }
                                }
                            }
                        },
                        onMarkChaptersRead = { chapters, isRead ->
                            scope.launch {
                                chapters.filter { it.dbId != 0L }.forEach {
                                    repository.markChapterRead(it.dbId, isRead)
                                }
                                if (isRead && book.dbId != 0L) {
                                    repository.autoSyncTrackers(
                                        bookId = book.dbId,
                                        trigger = "marked_read",
                                    )
                                }
                            }
                        },
                        onChapterRangeAction = { action, chapters ->
                            applyChapterRangeAction(book, action, chapters)
                        },
                        onOpenGlossary = {
                            currentRoute = KagiriRoute.SettingsGlossary
                        },
                        glossaryItems = glossary.filter { it.bookId == book.dbId },
                        globalGlossaryItems = glossary.filter { it.bookId == null },
                        onSaveGlossaryTerm = { item ->
                            scope.launch {
                                repository.upsertGlossary(
                                    GlossaryEntryEntity(
                                        id = item.id,
                                        bookId = book.dbId.takeIf { it != 0L },
                                        sourceTerm = item.sourceTerm,
                                        targetTerm = item.targetTerm,
                                        sourceLang = item.sourceLang,
                                        targetLang = item.targetLang.ifBlank { "id" },
                                        type = item.type.uppercase(),
                                        note = item.note.ifBlank { null },
                                        caseSensitive = item.caseSensitive,
                                    ),
                                )
                            }
                        },
                        onDeleteGlossaryTerm = { id ->
                            glossaryEntities.firstOrNull { it.id == id }
                                ?.let { entity ->
                                    scope.launch {
                                        repository.deleteGlossary(entity)
                                    }
                                }
                        },
                        trackerLinks = trackerLinkEntities
                            .filter { it.bookId == book.dbId }
                            .map { link ->
                                TrackerLinkUi(
                                    trackerSlug = link.tracker,
                                    remoteId = link.remoteId,
                                    remoteTitle = link.remoteTitle,
                                    remoteIdText = link.remoteIdText
                                        .ifBlank { link.remoteId.toString() },
                                    status = link.status,
                                    score = link.score,
                                    chaptersRead = link.chaptersRead,
                                    lastSyncedAt = link.lastSyncedAt,
                                )
                            },
                        trackerUsernames = TrackerId.entries.associate { tracker ->
                            tracker.slug to repository.trackerUsername(tracker)
                        },
                        onSearchTracker = { tracker, query ->
                            repository.searchTracker(tracker, query)
                        },
                        onLinkTracker = { result, chaptersRead, status, score ->
                            repository.linkTracker(
                                bookId = book.dbId,
                                result = result,
                                chaptersRead = chaptersRead,
                                status = status,
                                score = score,
                            )
                        },
                        onSyncTracker = { tracker, chaptersRead, status, score ->
                            repository.syncTrackerLink(
                                bookId = book.dbId,
                                tracker = tracker,
                                chaptersRead = chaptersRead,
                                status = status,
                                score = score,
                            )
                        },
                        onUnlinkTracker = { tracker, removeRemote ->
                            repository.unlinkTracker(
                                bookId = book.dbId,
                                tracker = tracker,
                                removeRemote = removeRemote,
                            )
                        },
                        onOpenTrackerSettings = {
                            currentRoute = KagiriRoute.SettingsTracker
                        },
                        readStats = bookReadingStatsEntities
                            .firstOrNull { it.bookId == book.dbId }
                            ?.let { stats ->
                                BookReadStatsUi(
                                    totalMinutes = stats.totalMinutes,
                                    sessions = stats.sessions,
                                    lastReadAt = stats.lastReadAt,
                                )
                            } ?: BookReadStatsUi(),
                        translationEnabled = settingsStore.translationEnabled,
                        onOpenTranslation = {
                            currentRoute = KagiriRoute.SettingsTranslation
                        },
                        onExportBook = { formatUi, destination, onProgress ->
                            val format = when (formatUi) {
                                BookExportFormatUi.CBZ -> BookExportFormat.CBZ
                                BookExportFormatUi.EPUB -> BookExportFormat.EPUB
                            }
                            if (destination != null) {
                                val output = settingsStore.appContext.contentResolver
                                    .openOutputStream(destination, "wt")
                                if (output == null) {
                                    Result.failure(
                                        IllegalStateException(
                                            "Could not open the selected destination",
                                        ),
                                    )
                                } else {
                                    output.use { stream ->
                                        repository.exportBook(
                                            bookId = book.dbId,
                                            format = format,
                                            output = stream,
                                            catalog = sourceCatalog,
                                            onProgress = onProgress,
                                        )
                                    }.map { summary ->
                                        "Exported ${summary.exportedChapters} chapter(s)" +
                                            if (summary.skippedChapters > 0) {
                                                "; skipped ${summary.skippedChapters} " +
                                                    "not downloaded/local"
                                            } else {
                                                ""
                                            }
                                    }
                                }
                            } else {
                                repository.exportBookToCache(
                                    bookId = book.dbId,
                                    format = format,
                                    catalog = sourceCatalog,
                                    onProgress = onProgress,
                                ).mapCatching { (file, summary) ->
                                    val context = settingsStore.appContext
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        file,
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = format.mimeType
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_TITLE, file.name)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(
                                            intent,
                                            "Share ${file.name}",
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                    "Exported ${summary.exportedChapters} chapter(s)" +
                                        if (summary.skippedChapters > 0) {
                                            "; skipped ${summary.skippedChapters} " +
                                                "not downloaded/local"
                                        } else {
                                            ""
                                        }
                                }
                            }
                        },
                        onSearchMigration = {
                            repository.searchMigrationCandidates(
                                bookId = book.dbId,
                                installedCatalog = installedCatalog,
                            ).map { result ->
                                val mapped = result.candidates.map { candidate ->
                                    val id = "${candidate.entry.id}|${candidate.book.url}"
                                    id to candidate
                                }
                                migrationCandidates = mapped.toMap()
                                MigrationSearchUi(
                                    candidates = mapped.map { (id, candidate) ->
                                        MigrationCandidateUi(
                                            id = id,
                                            sourceName = candidate.entry.name,
                                            title = candidate.book.title,
                                            author = candidate.book.author.orEmpty(),
                                            coverUrl = candidate.book.coverUrl,
                                        )
                                    },
                                    warnings = result.warnings,
                                )
                            }
                        },
                        onPreviewMigration = { candidateUi ->
                            val candidate = migrationCandidates[candidateUi.id]
                            if (candidate == null) {
                                Result.failure(
                                    IllegalStateException(
                                        "Search results changed. Search again.",
                                    ),
                                )
                            } else {
                                repository.previewMigration(
                                    bookId = book.dbId,
                                    candidate = candidate,
                                ).map { preview ->
                                    MigrationPreviewUi(
                                        candidate = candidateUi,
                                        targetBookId = preview.targetBookId,
                                        targetChapterCount = preview.targetChapterCount,
                                        matchedChapters = preview.matchedChapters,
                                        readChapters = preview.readChapters,
                                        historyEntries = preview.historyEntries,
                                        glossaryTerms = preview.glossaryTerms,
                                        trackerLinks = preview.trackerLinks,
                                        downloadedChapters = preview.downloadedChapters,
                                        category = preview.category,
                                        isInLibrary = preview.isInLibrary,
                                    )
                                }
                            }
                        },
                        onMigrateBook = { previewUi ->
                            val candidate = migrationCandidates[previewUi.candidate.id]
                            if (candidate == null) {
                                Result.failure(
                                    IllegalStateException(
                                        "Search results changed. Search again.",
                                    ),
                                )
                            } else {
                                repository.previewMigration(
                                    bookId = book.dbId,
                                    candidate = candidate,
                                ).fold(
                                    onSuccess = { preview ->
                                        repository.migrateBook(book.dbId, preview)
                                    },
                                    onFailure = { Result.failure(it) },
                                ).map { summary ->
                                    val message = "Migrated to " +
                                        "${previewUi.candidate.sourceName}: " +
                                        "${summary.matchedChapters} matched chapter(s), " +
                                        "${summary.copiedDownloads} download(s) copied" +
                                        if (summary.retainedConflicts > 0) {
                                            "; ${summary.retainedConflicts} conflict(s) " +
                                                "kept on the original copy"
                                        } else {
                                            ""
                                        }
                                    importMessage = message
                                    currentRoute = KagiriRoute.BookDetail(
                                        summary.targetBookId.toString(),
                                    )
                                    message
                                }
                            }
                        },
                        onRefreshChapters = sourceCatalog
                            .firstOrNull { it.id == book.sourceId }
                            ?.let { entry ->
                                {
                                    refreshBookDetail(
                                        entry,
                                        SourceBook(
                                            id = book.url,
                                            title = book.title,
                                            url = book.url,
                                            coverUrl = book.coverUrl,
                                            author = book.author.takeIf {
                                                it.isNotBlank()
                                            },
                                            rating = book.rating,
                                            ratingCount = book.ratingCount,
                                        ),
                                    )
                                }
                            },
                        isRefreshing = detailRefreshingKey ==
                            detailKey(book.sourceId, book.url),
                        refreshError = detailRefreshError
                            ?.takeIf {
                                it.first == detailKey(book.sourceId, book.url) &&
                                    detailRefreshingKey == null
                            }?.second,
                    )
                    LaunchedEffect(book.sourceId, book.url, sourceCatalog) {
                        val entry = sourceCatalog.firstOrNull { it.id == book.sourceId }
                        if (entry != null && book.url.isNotBlank() &&
                            book.sourceId != "local"
                        ) {
                            refreshBookDetail(
                                entry,
                                SourceBook(
                                    id = book.url,
                                    title = book.title,
                                    url = book.url,
                                    coverUrl = book.coverUrl,
                                    author = book.author.takeIf { it.isNotBlank() },
                                    rating = book.rating,
                                    ratingCount = book.ratingCount,
                                ),
                            )
                        }
                    }
                }
            }
            is KagiriRoute.MangaReader -> MangaReaderScreen(
                chapterTitle = route.chapterTitle,
                bookTitle = books.firstOrNull { it.id == route.bookId }?.title ?: "",
                chapters = books.firstOrNull { it.id == route.bookId }?.chapters
                    ?: emptyList(),
                onSelectChapter = { index ->
                    val book = books.firstOrNull { it.id == route.bookId }
                    val chapter = book?.chapters?.getOrNull(index)
                    if (book != null && chapter != null) openReader(book, chapter)
                },
                onAdvanceChapter = { index ->
                    val book = books.firstOrNull { it.id == route.bookId }
                    if (book != null) advanceReader(book, index)
                },
                onReadingProgress = ::recordReaderProgress,
                pageUrls = (chapterContent as? ChapterContent.MangaPages)
                    ?.pages?.map { it.imageUrl } ?: emptyList(),
                isLoading = chapterLoading,
                loadError = chapterError,
                settingsStore = settingsStore,
                bookId = books.firstOrNull { it.id == route.bookId }
                    ?.dbId?.takeIf { it != 0L },
                chapterId = activeChapter?.dbId?.takeIf { it != 0L },
                onBack = { currentRoute = KagiriRoute.BookDetail(route.bookId) },
                onOpenTranslationSettings = { section ->
                    translationSettingsSection = section
                    currentRoute = KagiriRoute.SettingsTranslation
                },
                onSessionEnd = { minutes ->
                    val bookDbId = route.bookId.toLongOrNull()
                    scope.launch {
                        repository.addReadingMinutes(minutes, bookDbId)
                        if (bookDbId != null) {
                            repository.autoSyncTrackers(
                                bookId = bookDbId,
                                trigger = "after_reading",
                            )
                        }
                    }
                },
            )
            is KagiriRoute.NovelReader -> {
                val novelBook = books.firstOrNull { it.id == route.bookId }
                NovelReaderScreen(
                    chapterTitle = route.chapterTitle,
                    bookTitle = novelBook?.title ?: "",
                    paragraphs = (chapterContent as? ChapterContent.NovelHtml)
                        ?.let { htmlToParagraphs(it.html) } ?: emptyList(),
                    blocks = (chapterContent as? ChapterContent.NovelHtml)
                        ?.let { htmlToNovelBlocks(it.html) } ?: emptyList(),
                    isLoading = chapterLoading,
                    loadError = chapterError,
                    fontSizeSp = settingsStore.readerFontSizeSp,
                    lineHeightPercent = settingsStore.readerLineHeightPercent,
                    settingsStore = settingsStore,
                    tocEntries = novelBook?.chapters?.map { chapterDisplayTitle(it) }
                        ?: emptyList(),
                    chapters = novelBook?.chapters ?: emptyList(),
                    bookId = novelBook?.dbId?.takeIf { it != 0L },
                    chapterId = activeChapter?.dbId?.takeIf { it != 0L },
                    onTocEntry = { index ->
                        val chapter = novelBook?.chapters?.getOrNull(index)
                        if (novelBook != null && chapter != null) {
                            openReader(novelBook, chapter)
                        }
                    },
                    onAdvanceChapter = { index ->
                        if (novelBook != null) advanceReader(novelBook, index)
                    },
                    onReadingProgress = ::recordReaderProgress,
                    onTranslate = { text ->
                        repository.translate(
                            text,
                            bookId = novelBook?.dbId?.takeIf { it != 0L },
                            chapterId = activeChapter?.dbId?.takeIf { it != 0L },
                        )
                    },
                    chapterUrl = activeChapter?.url.orEmpty(),
                    onDownloadChapter = {
                        val bookDbId = novelBook?.dbId?.takeIf { it != 0L }
                        val chapterDbId = activeChapter?.dbId?.takeIf { it != 0L }
                        if (bookDbId != null && chapterDbId != null) {
                            scope.launch {
                                repository.enqueueDownload(bookDbId, chapterDbId)
                                repository.processDownloadQueue(sourceCatalog)
                            }
                        }
                    },
                    glossaryItems = glossary.filter {
                        it.bookId == novelBook?.dbId?.takeIf { id -> id != 0L }
                    },
                    globalGlossaryItems = glossary.filter { it.bookId == null },
                    onSaveGlossaryTerm = { item ->
                        scope.launch {
                            repository.upsertGlossary(
                                GlossaryEntryEntity(
                                    id = item.id,
                                    bookId = novelBook?.dbId?.takeIf { it != 0L },
                                    sourceTerm = item.sourceTerm,
                                    targetTerm = item.targetTerm,
                                    sourceLang = item.sourceLang,
                                    targetLang = item.targetLang.ifBlank { "id" },
                                    type = item.type.uppercase(),
                                    note = item.note.ifBlank { null },
                                    caseSensitive = item.caseSensitive,
                                ),
                            )
                        }
                    },
                    onDeleteGlossaryTerm = { id ->
                        glossaryEntities.firstOrNull { it.id == id }
                            ?.let { entity ->
                                scope.launch { repository.deleteGlossary(entity) }
                            }
                    },
                    onOpenCentralGlossary = {
                        currentRoute = KagiriRoute.SettingsGlossary
                    },
                    onBack = { currentRoute = KagiriRoute.BookDetail(route.bookId) },
                    onOpenTranslationSettings = { section ->
                        translationSettingsSection = section
                        currentRoute = KagiriRoute.SettingsTranslation
                    },
                    onSessionEnd = { minutes ->
                        val bookDbId = route.bookId.toLongOrNull()
                        scope.launch {
                            repository.addReadingMinutes(minutes, bookDbId)
                            if (bookDbId != null) {
                                repository.autoSyncTrackers(
                                    bookId = bookDbId,
                                    trigger = "after_reading",
                                )
                            }
                        }
                    },
                )
            }
            is KagiriRoute.SourceBrowse -> {
                val entry = sourceCatalog.firstOrNull { it.id == route.sourceId }
                    ?: installedCatalog.firstOrNull { it.id == route.sourceId }
                if (entry == null) {
                    FinderScreen(
                        installedCatalog = installedCatalog,
                        savedCounts = emptyMap(),
                        spotlightBooks = emptyList(),
                        pinnedSourceIds = pinnedSourceIds,
                        onTogglePin = {},
                        onOpenExtensions = { currentRoute = KagiriRoute.ManageExtensions },
                        onOpenBook = { currentRoute = KagiriRoute.BookDetail(it) },
                        onBrowseSource = { currentRoute = KagiriRoute.SourceBrowse(it.id) },
                        onGlobalSearch = { entry, query ->
                            repository.searchSource(entry, query)
                        },
                        onOpenSourceBook = { entry, book ->
                            openSourceBook(entry, book)
                        },
                    )
                } else {
                    SourceBrowseScreen(
                        entry = entry,
                        onBrowse = { page -> repository.browseSource(entry, page) },
                        onSearch = { query, page ->
                            repository.searchSource(entry, query, page)
                        },
                        onOpenSourceBook = { book ->
                            openSourceBook(entry, book)
                        },
                        onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.FINDER) },
                    )
                }
            }
            is KagiriRoute.SettingsNetwork -> NetworkSettingsScreen(
                settingsStore = settingsStore,
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsGlossary -> GlossarySettingsScreen(
                items = glossary,
                books = books,
                pairLabel = "${languageLabel(settingsStore.translationSourceLang)} \u2192 ${languageLabel(settingsStore.translationTargetLang)}",
                onAddTerm = { item ->
                    scope.launch {
                        repository.upsertGlossary(
                            GlossaryEntryEntity(
                                id = item.id,
                                bookId = item.bookId,
                                sourceTerm = item.sourceTerm,
                                targetTerm = item.targetTerm,
                                sourceLang = item.sourceLang,
                                targetLang = item.targetLang.ifBlank { "id" },
                                type = item.type.uppercase(),
                                note = item.note.ifBlank { null },
                                caseSensitive = item.caseSensitive,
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
                initialSection = translationSettingsSection,
                onTestTranslate = { text -> repository.translate(text) },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsTracker -> TrackerSettingsScreen(
                settingsStore = settingsStore,
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.ManageExtensions -> ManageExtensionsScreen(
                installedSourceIds = installedSourceIds,
                disabledSourceIds = disabledSourceIds,
                onSetSourceEnabled = { id, enabled ->
                    repository.setSourceEnabled(id, enabled)
                },
                installedSourceVersions = repository.installedSourceVersions(),
                extensionRepositories = repository.extensionRepositories(),
                onFetchCatalog = { repository.fetchSourceCatalog() },
                onInstallSource = { entry -> repository.installSource(entry) },
                onRemoveSource = { id -> runCatching { repository.removeSource(id) } },
                onAddRepository = { url -> repository.addExtensionRepository(url) },
                onRemoveRepository = { url -> repository.removeExtensionRepository(url) },
                onSideloadSource = { uri -> repository.sideloadSource(uri) },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.FINDER) },
            )
            is KagiriRoute.SettingsAppearance -> AppearanceSettingsScreen(
                settingsStore = settingsStore,
                themeMode = themeMode,
                backgroundMode = backgroundMode,
                glassBlurMode = glassBlurMode,
                onThemeModeChange = onThemeModeChange,
                onBackgroundModeChange = onBackgroundModeChange,
                onGlassBlurModeChange = onGlassBlurModeChange,
                onScaleChange = onScaleChange,
                onCustomBackgroundChange = onCustomBackgroundChange,
                onLanguageChange = onLanguageChange,
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsLibrary -> LibrarySettingsScreen(
                settingsStore = settingsStore,
                onBack = { settingsTick++; currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsUpdates -> UpdatesSettingsScreen(
                settingsStore = settingsStore,
                onBack = { settingsTick++; currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsReader -> ReaderSettingsScreen(
                settingsStore = settingsStore,
                onBack = { settingsTick++; currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsDataStorage -> DataStorageSettingsScreen(
                onLoadStorage = {
                    runCatching { repository.storageManager.snapshot() }
                },
                onClearBucket = { bucket ->
                    runCatching { repository.storageManager.clearBucket(bucket) }
                },
                onClearOutOfLibrary = {
                    runCatching { repository.storageManager.clearOutOfLibrary() }
                },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsBackup -> BackupSettingsScreen(
                onExportBackupData = {
                    runCatching { repository.backupManager.exportJson() }
                },
                onImportBackupData = { text ->
                    runCatching {
                        val report = repository.backupManager.importJson(text)
                        "Merge complete. Books: ${report.booksImported}, " +
                            "chapters: ${report.chaptersImported}, " +
                            "glossary: ${report.glossaryImported}, " +
                            "tracker links: ${report.trackerLinksImported}."
                    }
                },
                onBack = {
                    settingsTick++
                    currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS)
                },
            )
            is KagiriRoute.SettingsAbout -> AboutSettingsScreen(
                onExportLogs = {
                    repository.translationLogs.exportText(
                        "${ranarth.kagiri.BuildConfig.VERSION_NAME} " +
                            "(${ranarth.kagiri.BuildConfig.VERSION_CODE})",
                    )
                },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.Downloads -> DownloadsScreen(
                items = downloads,
                onPauseDownload = { id ->
                    scope.launch { repository.downloadControl.pause(id) }
                },
                onResumeDownload = { id ->
                    scope.launch {
                        repository.downloadControl.resume(id)
                        repository.processDownloadQueue(sourceCatalog)
                    }
                },
                onCancelDownload = { id ->
                    scope.launch { repository.downloadControl.cancel(id) }
                },
                onRetryDownload = { id ->
                    scope.launch {
                        repository.downloadControl.retry(id)
                        repository.processDownloadQueue(sourceCatalog)
                    }
                },
                onRemoveDownload = { id ->
                    scope.launch { repository.removeDownload(id) }
                },
                onClearCompleted = {
                    scope.launch { repository.clearCompletedDownloads() }
                },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
        }
      }

        KagiriOverlayHost(overlayHostState)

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
}

private fun LibraryBook.toUi(catalog: List<SourceCatalogEntry>): SampleBookUi {
    val chapterUis = chapters.map { chapter ->
        chapter.toUi(
            isLocal = book.sourceId.equals("local", ignoreCase = true),
            isTranslated = chapter.id in translatedChapterIds,
            isCurrent = chapter.id == lastChapterId,
            downloadState = downloadStates[chapter.id],
        )
    }
    val progressPercent = if (chapterUis.isEmpty()) {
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
        sourceId = book.sourceId,
        url = book.url,
        rating = book.rating,
        ratingCount = book.ratingCount,
        isInLibrary = isInLibrary,
    )
}

private fun ChapterEntity.toUi(
    isLocal: Boolean = false,
    isTranslated: Boolean = false,
    isCurrent: Boolean = false,
    downloadState: ranarth.kagiri.data.ChapterDownloadState? = null,
): SampleChapterUi {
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
        url = url,
        sizeBytes = sizeBytes,
        isDownloaded = isDownloaded || isLocal ||
            downloadState?.status == "COMPLETED",
        isTranslated = isTranslated,
        isCurrent = isCurrent,
        downloadStatus = downloadState?.status,
        downloadProgressPercent = downloadState?.progressPercent ?: 0,
    )
}

private fun GlossaryEntryEntity.toUi(): GlossaryItemUi = GlossaryItemUi(
    id = id,
    bookId = bookId,
    sourceTerm = sourceTerm,
    targetTerm = targetTerm,
    pairLabel = "${languageLabel(sourceLang)} \u2192 ${languageLabel(targetLang)}",
    type = type.lowercase().replaceFirstChar { it.uppercase() },
    note = note.orEmpty(),
    sourceLang = sourceLang,
    targetLang = targetLang,
    caseSensitive = caseSensitive,
)

internal fun chapterDisplayTitle(chapter: SampleChapterUi): String {
    val title = chapter.title.trim()
    if (title.isBlank() || title == chapter.number) return chapter.number
    val titleHasChapterLabel = Regex(
        """(?i)^(ch\.?|chapter)\s*[0-9]+(?:\.[0-9]+)?\b.*""",
    ).matches(title)
    return if (titleHasChapterLabel) title else "${chapter.number} · $title"
}

private fun formatChapterNumber(number: Double): String =
    BigDecimal.valueOf(number).stripTrailingZeros().toPlainString()

private fun statusLabel(status: String): String {
    val normalized = status.trim().uppercase()
    return when {
        normalized.isBlank() || normalized == "UNKNOWN" -> "Unknown"
        normalized.contains("COMPLET") -> "Completed"
        normalized.contains("ONGOING") -> "Ongoing"
        normalized.contains("HIATUS") -> "Hiatus"
        normalized == "LOCAL" -> "On this device"
        normalized.contains("CANCEL") -> "Cancelled"
        else -> status.trim().lowercase().replaceFirstChar { it.uppercase() }
    }
}

private fun languageLabel(language: String): String =
    if (language.equals("auto", ignoreCase = true)) "Auto" else language.uppercase()


private fun settingsStoreContext(settingsStore: KagiriSettingsStore): android.content.Context =
    settingsStore.appContext

private fun storageUsedBytes(settingsStore: KagiriSettingsStore): Long {
    val context = settingsStore.appContext
    fun size(file: File): Long = if (!file.exists()) {
        0L
    } else if (file.isFile) {
        file.length()
    } else {
        file.listFiles()?.sumOf { size(it) } ?: 0L
    }
    return size(context.filesDir) + size(context.cacheDir)
}

private fun htmlToParagraphs(html: String): List<String> =
    htmlToNovelBlocks(html).filterIsInstance<NovelBlock.Text>().map { it.text }
