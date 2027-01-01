package ranarth.kagiri

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.StartupState
import ranarth.kagiri.ui.InitialSampleBooks
import ranarth.kagiri.ui.InitialSampleDownloads
import ranarth.kagiri.ui.InitialSampleGlossary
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
                        is StartupState.Ready -> KagiriAppHost(
                            settingsStore = settingsStore,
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
    themeMode: KagiriThemeMode,
    backgroundMode: KagiriBackgroundMode,
    glassBlurMode: GlassBlurMode,
    onThemeModeChange: (KagiriThemeMode) -> Unit,
    onBackgroundModeChange: (KagiriBackgroundMode) -> Unit,
    onGlassBlurModeChange: (GlassBlurMode) -> Unit,
) {
    val books = remember { InitialSampleBooks }
    val glossary = remember { mutableStateListOf(*InitialSampleGlossary.toTypedArray()) }
    val downloads = remember { mutableStateListOf(*InitialSampleDownloads.toTypedArray()) }
    var currentRoute by remember { mutableStateOf<KagiriRoute>(KagiriRoute.Tab(KagiriTab.DASHBOARD)) }
    var installedSources by remember { mutableStateOf(settingsStore.installedSources) }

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
                    onOpenBook = { currentRoute = KagiriRoute.BookDetail(it) },
                    onContinueBook = { book ->
                        val chapterTitle = book.chapters.firstOrNull()?.let { "${it.number} · ${it.title}" } ?: "Chapter 1"
                        currentRoute = if (book.isLightNovel) {
                            KagiriRoute.NovelReader(book.id, chapterTitle)
                        } else {
                            KagiriRoute.MangaReader(book.id, chapterTitle)
                        }
                    },
                )
                KagiriTab.LIBRARY -> LibraryScreen(
                    books = books,
                    onOpenBook = { currentRoute = KagiriRoute.BookDetail(it) },
                )
                KagiriTab.FINDER -> FinderScreen(
                    installedSources = installedSources,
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
                    )
                } else {
                    BookDetailScreen(
                        book = book,
                        onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.LIBRARY) },
                        onReadChapter = { chapterTitle ->
                            currentRoute = if (book.isLightNovel) {
                                KagiriRoute.NovelReader(book.id, chapterTitle)
                            } else {
                                KagiriRoute.MangaReader(book.id, chapterTitle)
                            }
                        },
                        onDownloadChapter = { chapterTitle ->
                            downloads.add(
                                0,
                                ranarth.kagiri.ui.DownloadItemUi(
                                    id = System.currentTimeMillis(),
                                    bookTitle = book.title,
                                    chapterTitle = chapterTitle,
                                    status = "PENDING",
                                    progressPercent = 0,
                                ),
                            )
                        },
                    )
                }
            }
            is KagiriRoute.MangaReader -> MangaReaderScreen(
                chapterTitle = route.chapterTitle,
                onBack = { currentRoute = KagiriRoute.BookDetail(route.bookId) },
            )
            is KagiriRoute.NovelReader -> NovelReaderScreen(
                chapterTitle = route.chapterTitle,
                onBack = { currentRoute = KagiriRoute.BookDetail(route.bookId) },
            )
            is KagiriRoute.SettingsNetwork -> NetworkSettingsScreen(
                settingsStore = settingsStore,
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsGlossary -> GlossarySettingsScreen(
                items = glossary,
                onAddTerm = { glossary.add(0, it) },
                onDeleteTerm = { id -> glossary.removeAll { it.id == id } },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsTranslation -> TranslationSettingsScreen(
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.SettingsTracker -> TrackerSettingsScreen(
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.SETTINGS) },
            )
            is KagiriRoute.ManageExtensions -> ManageExtensionsScreen(
                installedSources = installedSources,
                onToggleInstalled = { name, install ->
                    installedSources = if (install) installedSources + name else installedSources - name
                    settingsStore.installedSources = installedSources
                },
                onBack = { currentRoute = KagiriRoute.Tab(KagiriTab.FINDER) },
            )
            is KagiriRoute.Downloads -> DownloadsScreen(
                items = downloads,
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
    }
}
