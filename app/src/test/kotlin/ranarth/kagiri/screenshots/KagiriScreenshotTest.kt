package ranarth.kagiri.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import ranarth.kagiri.ui.EnglishStrings
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.components.KagiriAmbientBackdrop
import ranarth.kagiri.ui.components.KagiriContentHazeSource
import ranarth.kagiri.ui.components.KagiriOverlayHost
import ranarth.kagiri.ui.components.KagiriOverlayHostState
import ranarth.kagiri.ui.components.LocalKagiriOverlayHost
import ranarth.kagiri.ui.navigation.KagiriBottomNav
import ranarth.kagiri.ui.navigation.KagiriTab
import ranarth.kagiri.ui.screens.BookDetailScreen
import ranarth.kagiri.ui.screens.DashboardScreen
import ranarth.kagiri.ui.screens.FinderScreen
import ranarth.kagiri.data.SourceCatalogEntry
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.screens.FilterPill
import ranarth.kagiri.ui.screens.LibraryScreen
import ranarth.kagiri.ui.screens.ManageExtensionsScreen
import ranarth.kagiri.ui.screens.MangaReaderScreen
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.screens.NovelReaderScreen
import ranarth.kagiri.ui.screens.scrollLazyListToExactBottom
import ranarth.kagiri.CiFailureAnnotationRule
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.ui.screens.SettingsScreen
import ranarth.kagiri.ui.screens.TranslationPromptOverlay
import ranarth.kagiri.ui.screens.TrackerSettingsScreen
import ranarth.kagiri.ui.screens.TranslationSettingsScreen
import ranarth.kagiri.ui.theme.GlassBlurMode
import ranarth.kagiri.ui.theme.KagiriTheme
import ranarth.kagiri.ui.theme.KagiriThemeMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi", sdk = [35])
class KagiriScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val ciFailureRule = CiFailureAnnotationRule()

    private fun capture(
        name: String,
        themeMode: KagiriThemeMode,
        showNav: Boolean = false,
        activeTab: KagiriTab = KagiriTab.DASHBOARD,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            KagiriTheme(themeMode = themeMode, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(LocalKagiriStrings provides EnglishStrings) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            content()
                        }
                        if (showNav) {
                            KagiriBottomNav(
                                activeTab = activeTab,
                                onSelectTab = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    @Composable
    private fun Home(books: Boolean) {
        DashboardScreen(
            books = if (books) ScreenshotFixtures.books else emptyList(),
            stats = if (books) ScreenshotFixtures.activeStats else ScreenshotFixtures.emptyStats,
            goalReminderEnabled = true,
            goalReminderHour = 20,
            goalReminderMinute = 0,
            onSaveGoal = { _, _ -> },
            onOpenBook = {},
            onContinueBook = {},
        )
    }

    @Composable
    private fun Library(
        books: Boolean,
        viewMode: String = "grid",
        onViewModeChange: (String) -> Unit = {},
    ) {
        LibraryScreen(
            books = if (books) ScreenshotFixtures.books else emptyList(),
            viewMode = viewMode,
            onViewModeChange = onViewModeChange,
            onOpenBook = {},
            onImportBooks = {},
        )
    }

    @Composable
    private fun Finder(sources: Boolean) {
        FinderScreen(
            installedCatalog = if (sources) ScreenshotFixtures.sources else emptyList(),
            savedCounts = if (sources) ScreenshotFixtures.savedCounts else emptyMap(),
            spotlightBooks = if (sources) ScreenshotFixtures.books else emptyList(),
            pinnedSourceIds = if (sources) setOf("komiku") else emptySet(),
            onTogglePin = {},
            onOpenExtensions = {},
            onOpenBook = {},
        )
    }

    @Composable
    private fun Settings() {
        SettingsScreen(
            appearanceSubtitle = "iOS Liquid Glass Dark · 100%",
            librarySubtitle = "Grid · 3 columns",
            updatesSubtitle = "Every 12 hours",
            readerSubtitle = "Webtoon · 18sp",
            trackerSubtitle = "Not connected",
            translationSubtitle = "Google Translate · Auto → Indonesian",
            glossarySubtitle = "0 terms",
            networkSubtitle = "DNS over HTTPS · Cloudflare",
            storageSubtitle = "0 B",
            backupSubtitle = "Auto backup is off",
            aboutSubtitle = "Version 0.1.0",
            onOpenAppearance = {},
            onOpenLibrarySettings = {},
            onOpenUpdates = {},
            onOpenDownloads = {},
            onOpenReader = {},
            onOpenTracker = {},
            onOpenTranslation = {},
            onOpenGlossary = {},
            onOpenNetwork = {},
            onOpenDataStorage = {},
            onOpenBackup = {},
            onOpenAbout = {},
        )
    }

    @Composable
    private fun BookDetail() {
        BookDetailScreen(
            book = ScreenshotFixtures.books.first(),
            onBack = {},
            onReadChapter = {},
            onDownloadChapter = {},
        )
    }

    @Test
    fun homeEmptyDark() = capture("home_empty_dark", KagiriThemeMode.FROSTED_DARK, showNav = true) { Home(false) }

    @Test
    fun homeEmptyLight() = capture("home_empty_light", KagiriThemeMode.FROSTED_LIGHT, showNav = true) { Home(false) }

    @Test
    fun homeFixtureDark() = capture("home_fixture_dark", KagiriThemeMode.FROSTED_DARK, showNav = true) { Home(true) }

    @Test
    fun homeFixtureLight() = capture("home_fixture_light", KagiriThemeMode.FROSTED_LIGHT, showNav = true) { Home(true) }

    @Test
    fun libraryEmptyDark() =
        capture("library_empty_dark", KagiriThemeMode.FROSTED_DARK, showNav = true, activeTab = KagiriTab.LIBRARY) { Library(false) }

    @Test
    fun libraryGridDark() =
        capture("library_grid_dark", KagiriThemeMode.FROSTED_DARK, showNav = true, activeTab = KagiriTab.LIBRARY) { Library(true) }

    @Test
    fun libraryGridLight() =
        capture("library_grid_light", KagiriThemeMode.FROSTED_LIGHT, showNav = true, activeTab = KagiriTab.LIBRARY) { Library(true) }

    @Test
    fun libraryListDark() =
        capture("library_list_dark", KagiriThemeMode.FROSTED_DARK, showNav = true, activeTab = KagiriTab.LIBRARY) {
            Library(true, viewMode = "list")
        }

    @Test
    fun libraryListLight() =
        capture("library_list_light", KagiriThemeMode.FROSTED_LIGHT, showNav = true, activeTab = KagiriTab.LIBRARY) {
            Library(true, viewMode = "list")
        }

    @Test
    fun libraryGridControlTogglesToListAndBack() {
        val persistedModes = mutableListOf<String>()
        composeRule.setContent {
            KagiriTheme(themeMode = KagiriThemeMode.FROSTED_DARK, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(LocalKagiriStrings provides EnglishStrings) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            Library(true, onViewModeChange = persistedModes::add)
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Grid view. Switch to list view").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("List").assertExists()
        composeRule.onAllNodesWithText("Komiku")[0].assertExists()
        composeRule.onNodeWithText("4.7").assertExists()
        composeRule.onNodeWithText("13").assertExists()
        composeRule.onNodeWithText("14").assertExists()
        org.junit.Assert.assertEquals(listOf("list"), persistedModes)

        composeRule.onNodeWithContentDescription("List view. Switch to grid view").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Grid").assertExists()
        org.junit.Assert.assertEquals(listOf("list", "grid"), persistedModes)
    }

    @Test
    fun finderEmptyDark() =
        capture("finder_empty_dark", KagiriThemeMode.FROSTED_DARK, showNav = true, activeTab = KagiriTab.FINDER) { Finder(false) }

    @Test
    fun finderFixtureDark() =
        capture("finder_fixture_dark", KagiriThemeMode.FROSTED_DARK, showNav = true, activeTab = KagiriTab.FINDER) { Finder(true) }

    @Test
    fun finderFixtureLight() =
        capture("finder_fixture_light", KagiriThemeMode.FROSTED_LIGHT, showNav = true, activeTab = KagiriTab.FINDER) { Finder(true) }

    @Test
    fun finderStitchLayoutHasNoGlobalSearchPill() {
        composeRule.setContent {
            KagiriTheme(themeMode = KagiriThemeMode.FROSTED_DARK, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(LocalKagiriStrings provides EnglishStrings) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            FinderScreen(
                                installedCatalog = ScreenshotFixtures.sources,
                                savedCounts = ScreenshotFixtures.savedCounts,
                                spotlightBooks = ScreenshotFixtures.books,
                                pinnedSourceIds = setOf("komiku"),
                                onTogglePin = {},
                                onOpenExtensions = {},
                                onOpenBook = {},
                                onGlobalSearch = { _, _ ->
                                    Result.success(ranarth.kagiri.sourceapi.PagedResult(emptyList(), false))
                                },
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search all installed sources").assertDoesNotExist()
        composeRule.onNodeWithText("Pinned Sources").assertExists()
        composeRule.onNodeWithText("Spotlight Picks").assertExists()
        composeRule.onNodeWithText("Source Directory").assertExists()
        composeRule.onNodeWithText("JP").assertDoesNotExist()
        composeRule.onNodeWithText("More \u25be").assertDoesNotExist()
    }

    @Test
    fun settingsDark() =
        capture("settings_dark", KagiriThemeMode.FROSTED_DARK, showNav = true, activeTab = KagiriTab.SETTINGS) { Settings() }

    @Test
    fun settingsLight() =
        capture("settings_light", KagiriThemeMode.FROSTED_LIGHT, showNav = true, activeTab = KagiriTab.SETTINGS) { Settings() }

    @Test
    fun bottomNavDark() = capture("bottom_nav_dark", KagiriThemeMode.FROSTED_DARK, showNav = true) { Home(true) }

    @Test
    fun bottomNavLight() = capture("bottom_nav_light", KagiriThemeMode.FROSTED_LIGHT, showNav = true) { Home(true) }

    @Test
    fun bookDetailDark() = capture("book_detail_dark", KagiriThemeMode.FROSTED_DARK) { BookDetail() }

    @Test
    fun bookDetailStatsValuesAlign() {
        composeRule.setContent {
            KagiriTheme(themeMode = KagiriThemeMode.FROSTED_DARK, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(LocalKagiriStrings provides EnglishStrings) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            BookDetail()
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val ratingTop = composeRule.onNodeWithText("4.7").fetchSemanticsNode().boundsInRoot.top
        val progressTop = composeRule.onNodeWithText("13 / 14").fetchSemanticsNode().boundsInRoot.top
        val chaptersTop = composeRule.onAllNodesWithText("14")[0].fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue(kotlin.math.abs(ratingTop - progressTop) <= 1f)
        org.junit.Assert.assertTrue(kotlin.math.abs(progressTop - chaptersTop) <= 1f)
    }


    @Test
    fun bookDetailOptionsOpenDark() {
        composeRule.setContent {
            val overlayHostState = androidx.compose.runtime.remember {
                KagiriOverlayHostState()
            }
            KagiriTheme(
                themeMode = KagiriThemeMode.FROSTED_DARK,
                glassBlurMode = GlassBlurMode.ON,
            ) {
                CompositionLocalProvider(
                    LocalKagiriStrings provides EnglishStrings,
                    LocalKagiriOverlayHost provides overlayHostState,
                ) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            BookDetail()
                        }
                        KagiriOverlayHost(overlayHostState)
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Options").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Manga translator").assertExists()
        composeRule.onNodeWithText("Export to CBZ").assertExists()
        composeRule.onNodeWithText("Export to EPUB").assertDoesNotExist()
        composeRule.onNodeWithText("Download unread").assertDoesNotExist()
        composeRule.onNodeWithText("Mark all as read").assertDoesNotExist()
        composeRule.onNodeWithText("Mark all as unread").assertDoesNotExist()
        composeRule.onNodeWithText("Glossary").assertExists()
        composeRule.onNodeWithText("Migrate book").assertExists()
        captureScreenRoboImage("book_detail_options_open_dark.png")
    }

    @Test
    fun bookDetailLight() = capture("book_detail_light", KagiriThemeMode.FROSTED_LIGHT) { BookDetail() }


    @Composable
    private fun TranslationProvider() {
        val store = androidx.compose.runtime.remember {
            KagiriSettingsStore(RuntimeEnvironment.getApplication()).apply {
                translationEnabled = true
                translationProvider = "openai_compatible"
                translationFallbackProvider = "off"
                translationSourceLang = "en"
                translationTargetLang = "id"
                translationEndpoint = ""
                translationModel = ""
                translationFallbackModels = ""
                translationResponsePath = ""
                deepThinkingLevel = "off"
                translationTuningJson = ""
                setTranslationApiKeysFor("openai_compatible", "")
            }
        }
        TranslationSettingsScreen(
            settingsStore = store,
            onTestTranslate = { Result.success("Halo, apa kabar?") },
            onBack = {},
        )
    }

    @Test
    fun translationProviderDark() =
        capture("translation_provider_dark", KagiriThemeMode.FROSTED_DARK) { TranslationProvider() }

    @Test
    fun translationProviderLight() =
        capture("translation_provider_light", KagiriThemeMode.FROSTED_LIGHT) { TranslationProvider() }

    @Composable
    private fun Tracker() {
        val store = androidx.compose.runtime.remember {
            KagiriSettingsStore(RuntimeEnvironment.getApplication()).apply {
                trackerSyncMode = "always"
            }
        }
        androidx.compose.runtime.remember {
            ranarth.kagiri.auth.TrackerAuthStore(RuntimeEnvironment.getApplication()).apply {
                ranarth.kagiri.auth.TrackerId.entries.forEach { clearSession(it) }
                saveSession(
                    ranarth.kagiri.auth.TrackerSession(
                        tracker = ranarth.kagiri.auth.TrackerId.MYANIMELIST,
                        accessToken = "fixture-token",
                        username = "Ranarth",
                    ),
                )
            }
        }
        TrackerSettingsScreen(settingsStore = store, onBack = {})
    }

    @Test
    fun trackerDark() =
        capture("tracker_dark", KagiriThemeMode.FROSTED_DARK) { Tracker() }

    @Test
    fun trackerLight() =
        capture("tracker_light", KagiriThemeMode.FROSTED_LIGHT) { Tracker() }

    @Composable
    private fun TranslationPrompt() {
        val store = androidx.compose.runtime.remember {
            KagiriSettingsStore(RuntimeEnvironment.getApplication()).apply {
                translationPrompt = "Translate from {source_language} to " +
                    "{target_language} in a natural, formal tone."
                promptEnglishNames = true
                translationPromptPresets = listOf(
                    ranarth.kagiri.core.TranslationPromptPreset(
                        id = "formal",
                        name = "Formal",
                        prompt = "Translate from {source_language} to " +
                            "{target_language} in a natural, formal tone.",
                        englishNames = true,
                    ),
                )
                selectedTranslationPromptPresetId = "formal"
            }
        }
        TranslationPromptOverlay(
            settingsStore = store,
            onClose = {},
            onApplied = {},
        )
    }

    @Test
    fun translationPromptOverlayDark() {
        composeRule.setContent {
            KagiriTheme(
                themeMode = KagiriThemeMode.FROSTED_DARK,
                glassBlurMode = GlassBlurMode.ON,
            ) {
                KagiriAmbientBackdrop {
                    KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                        TranslationPrompt()
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Translation Prompt").assertExists()
        composeRule.onNodeWithText("Saved presets").assertExists()
        composeRule.onRoot().captureRoboImage("translation_prompt_overlay_dark.png")
    }

    @Test
    fun selectChaptersOverlayDark() {
        composeRule.setContent {
            val overlayHostState = androidx.compose.runtime.remember {
                KagiriOverlayHostState()
            }
            KagiriTheme(
                themeMode = KagiriThemeMode.FROSTED_DARK,
                glassBlurMode = GlassBlurMode.ON,
            ) {
                CompositionLocalProvider(
                    LocalKagiriStrings provides EnglishStrings,
                    LocalKagiriOverlayHost provides overlayHostState,
                ) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            BookDetail()
                        }
                        KagiriOverlayHost(overlayHostState)
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add to library").assertExists()
        composeRule.onNodeWithText("Select").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Apply").assertIsNotEnabled()
        composeRule.onNodeWithText("Mark read").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Apply").assertIsEnabled()
        captureScreenRoboImage("select_chapters_overlay_dark.png")
    }

    @Test
    fun chapterSelectedOverlayDark() {
        composeRule.setContent {
            val overlayHostState = androidx.compose.runtime.remember {
                KagiriOverlayHostState()
            }
            KagiriTheme(
                themeMode = KagiriThemeMode.FROSTED_DARK,
                glassBlurMode = GlassBlurMode.ON,
            ) {
                CompositionLocalProvider(
                    LocalKagiriStrings provides EnglishStrings,
                    LocalKagiriOverlayHost provides overlayHostState,
                ) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            BookDetail()
                        }
                        KagiriOverlayHost(overlayHostState)
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Chapter 14")
            .performScrollTo()
            .performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1 chapter selected").assertExists()
        captureScreenRoboImage("book_detail_chapter_selected_dark.png")
    }

    @Test
    fun libraryImportOverlayDark() = importOverlay("library_import_overlay_dark", KagiriThemeMode.FROSTED_DARK)

    @Test
    fun libraryImportOverlayLight() = importOverlay("library_import_overlay_light", KagiriThemeMode.FROSTED_LIGHT)

    private fun importOverlay(name: String, themeMode: KagiriThemeMode) {
        composeRule.setContent {
            val overlayHostState = androidx.compose.runtime.remember { KagiriOverlayHostState() }
            KagiriTheme(themeMode = themeMode, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(
                    LocalKagiriStrings provides EnglishStrings,
                    LocalKagiriOverlayHost provides overlayHostState,
                ) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            Library(true)
                        }
                        KagiriOverlayHost(overlayHostState)
                        KagiriBottomNav(
                            activeTab = KagiriTab.LIBRARY,
                            onSelectTab = {},
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Import local books").performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage("$name.png")
    }

    @Test
    fun libraryBadgeAlignmentDark() {
        capture("library_badge_alignment_dark", KagiriThemeMode.FROSTED_DARK, showNav = true, activeTab = KagiriTab.LIBRARY) { Library(true) }
        val source = composeRule.onAllNodesWithText("Komiku", useUnmergedTree = true)
            .fetchSemanticsNodes().first().boundsInRoot
        val total = composeRule.onAllNodesWithText("14", useUnmergedTree = true)
            .fetchSemanticsNodes().first().boundsInRoot
        assert(source.left in 30f..34f) {
            "source should align with the first cover left edge: source=$source"
        }
        assert(total.left > source.left + 120f) {
            "chapter badge should sit at the card right edge: source=$source total=$total"
        }
        assert(total.right in 230f..260f) {
            "chapter badge right edge should align with the first cover: total=$total"
        }
    }

    @Test
    fun readingGoalOverlayDark() {
        composeRule.setContent {
            val overlayHostState = androidx.compose.runtime.remember { KagiriOverlayHostState() }
            KagiriTheme(themeMode = KagiriThemeMode.FROSTED_DARK, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(
                    LocalKagiriStrings provides EnglishStrings,
                    LocalKagiriOverlayHost provides overlayHostState,
                ) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            Home(true)
                        }
                        KagiriOverlayHost(overlayHostState)
                        KagiriBottomNav(
                            activeTab = KagiriTab.DASHBOARD,
                            onSelectTab = {},
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Target: 45m").performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save goal").assertExists()
        composeRule.onNodeWithText("Close").assertExists()
        val save = composeRule.onNodeWithText("Save goal").fetchSemanticsNode().boundsInRoot
        assert(save.bottom < 844f * 2f - 32f) {
            "save button should clear the bottom inset: save=$save"
        }
        captureScreenRoboImage("reading_goal_overlay_dark.png")
    }


    @Test
    fun chipContentIsVerticallyCenteredDark() {
        capture("chip_alignment_dark", KagiriThemeMode.FROSTED_DARK) {
            Box(Modifier.fillMaxSize().padding(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill(
                        label = "Reading",
                        selected = true,
                        icon = KagiriIcons.BookOpen,
                        trailingIcon = KagiriIcons.ChevronDown,
                        height = 36.dp,
                        testTag = "readingChip",
                    ) {}
                    FilterPill(
                        label = "Tracker",
                        selected = false,
                        icon = KagiriIcons.Bookmark,
                        height = 36.dp,
                        testTag = "trackerChip",
                    ) {}
                    FilterPill(
                        label = "Newest",
                        selected = false,
                        trailingIcon = KagiriIcons.ChevronDown,
                        height = 36.dp,
                        testTag = "newestChip",
                    ) {}
                }
            }
        }
        listOf("readingChip" to "Reading", "trackerChip" to "Tracker", "newestChip" to "Newest")
            .forEach { (tag, label) ->
                val pill = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                val text = composeRule.onNodeWithText(label, useUnmergedTree = true)
                    .fetchSemanticsNode().boundsInRoot
                assert(kotlin.math.abs(pill.center.y - text.center.y) <= 4f) {
                    "$label should be vertically centered: pill=$pill text=$text"
                }
            }
    }

    @Test
    fun manageExtensionsDark() = manageExtensions(
        "manage_extensions_dark",
        KagiriThemeMode.FROSTED_DARK,
        openFilters = false,
    )

    @Test
    fun manageExtensionsLight() = manageExtensions(
        "manage_extensions_light",
        KagiriThemeMode.FROSTED_LIGHT,
        openFilters = false,
    )

    @Test
    fun manageExtensionsFiltersDark() = manageExtensions(
        "manage_extensions_filters_dark",
        KagiriThemeMode.FROSTED_DARK,
        openFilters = true,
    )

    private fun manageExtensions(
        name: String,
        themeMode: KagiriThemeMode,
        openFilters: Boolean,
    ) {
        val catalog = listOf(
            SourceCatalogEntry("komiku", "Komiku", "id", "1.2.0", "", "", "manga"),
            SourceCatalogEntry("novelbin", "NovelBin", "en", "1.0.0", "", "", "novel"),
            SourceCatalogEntry("asurascans", "AsuraScans", "en", "1.0.0", "", "", "manga"),
            SourceCatalogEntry("royalroad", "Royal Road", "en", "1.0.0", "", "", "novel"),
        )
        composeRule.setContent {
            KagiriTheme(themeMode = themeMode, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(LocalKagiriStrings provides EnglishStrings) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            ManageExtensionsScreen(
                                installedSourceIds = setOf("komiku", "novelbin"),
                                onFetchCatalog = { Result.success(catalog) },
                                onInstallSource = { Result.success(Unit) },
                                onRemoveSource = { Result.success(Unit) },
                                onBack = {},
                                installedSourceVersions = mapOf(
                                    "komiku" to "1.1.0",
                                    "novelbin" to "1.0.0",
                                ),
                                disabledSourceIds = setOf("novelbin"),
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Installed (2)").assertExists()
        composeRule.onNodeWithText("Repository (2)").assertExists()
        if (openFilters) {
            composeRule.onNodeWithContentDescription("Filters").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Apply").assertExists()
        }
        captureScreenRoboImage("$name.png")
    }

    @Test
    fun novelReaderDockHasNoTocDark() {
        composeRule.setContent {
            KagiriTheme(themeMode = KagiriThemeMode.FROSTED_DARK, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(LocalKagiriStrings provides EnglishStrings) {
                    KagiriAmbientBackdrop {
                        NovelReaderScreen(
                            chapterTitle = "Ch. 2 · Chapter 1: Maomao",
                            bookTitle = "Fixture Novel",
                            paragraphs = listOf(
                                "Chapter 1: Maomao",
                                "The story starts here.",
                            ),
                            tocEntries = listOf("Chapter 1: Maomao", "Chapter 2: The Fall"),
                            onTocEntry = {},
                            onBack = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("TOC").assertDoesNotExist()
        composeRule.onNodeWithText("TTS").assertExists()
        composeRule.onNodeWithText("Translation").assertExists()
        composeRule.onNodeWithText("Style").assertExists()
        composeRule.onNodeWithText("More").assertExists()
        composeRule.onNodeWithContentDescription("Chapter list")
            .performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Chapters").assertExists()
        captureScreenRoboImage("novel_reader_no_toc_dark.png")
    }

    @Test
    fun mangaFloatingNavigationBottomRightDark() {
        composeRule.setContent {
            KagiriTheme(themeMode = KagiriThemeMode.FROSTED_DARK, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(LocalKagiriStrings provides EnglishStrings) {
                    KagiriAmbientBackdrop {
                        MangaReaderScreen(
                            chapterTitle = "Ch. 1",
                            bookTitle = "Fixture Manga",
                            pageUrls = listOf("https://example.invalid/page-1.jpg", "https://example.invalid/page-2.jpg"),
                            onBack = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val pill = composeRule.onNodeWithTag("mangaFloatingNavigation")
            .fetchSemanticsNode().boundsInRoot
        assert(pill.right > 390f * 2f - 64f) {
            "floating navigation should hug the right edge: pill=$pill"
        }
        captureScreenRoboImage("manga_floating_navigation_dark.png")
    }


    @Test
    fun novelEndOverscrollAdvancesChapter() {
        var selected = -1
        composeRule.setContent {
            KagiriTheme(themeMode = KagiriThemeMode.FROSTED_DARK, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(LocalKagiriStrings provides EnglishStrings) {
                    KagiriAmbientBackdrop {
                        NovelReaderScreen(
                            chapterTitle = "Chapter 1",
                            bookTitle = "Fixture Novel",
                            paragraphs = listOf("Short chapter."),
                            tocEntries = listOf("Chapter 1", "Chapter 2"),
                            onTocEntry = { selected = it },
                            onBack = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("novelReaderList").performTouchInput {
            swipeUp(durationMillis = 400)
        }
        composeRule.waitForIdle()
        // Deliberate second pull starting at the exact bottom.
        composeRule.onNodeWithTag("novelReaderList").performTouchInput {
            swipeUp(durationMillis = 400)
        }
        composeRule.waitForIdle()
        assert(selected == 1) { "end overscroll should open next chapter, selected=$selected" }
    }

    @Test
    fun mangaWebtoonEndOverscrollAdvancesChapter() {
        var selected = -1
        val chapters = listOf(
            SampleChapterUi(number = "Ch. 1", title = "Chapter 1", releaseDate = "", dbId = 1L),
            SampleChapterUi(number = "Ch. 2", title = "Chapter 2", releaseDate = "", dbId = 2L),
        )
        composeRule.setContent {
            KagiriTheme(themeMode = KagiriThemeMode.FROSTED_DARK, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(LocalKagiriStrings provides EnglishStrings) {
                    KagiriAmbientBackdrop {
                        MangaReaderScreen(
                            chapterTitle = "Chapter 1",
                            bookTitle = "Fixture Manga",
                            pageUrls = listOf("https://example.invalid/page-1.jpg"),
                            chapterId = 1L,
                            chapters = chapters,
                            onSelectChapter = { selected = it },
                            onBack = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mangaWebtoonReaderList").performTouchInput {
            swipeUp(durationMillis = 400)
        }
        composeRule.waitForIdle()
        // Deliberate second pull starting at the exact bottom.
        composeRule.onNodeWithTag("mangaWebtoonReaderList").performTouchInput {
            swipeUp(durationMillis = 400)
        }
        composeRule.waitForIdle()
        assert(selected == 1) { "webtoon end overscroll should open next chapter, selected=$selected" }
    }

    @Test
    fun floatingDownHelperReachesExactBottomInOneCall() {
        composeRule.setContent {
            val state = androidx.compose.foundation.lazy.rememberLazyListState()
            androidx.compose.runtime.LaunchedEffect(Unit) {
                scrollLazyListToExactBottom(state, 39)
            }
            KagiriTheme(themeMode = KagiriThemeMode.FROSTED_DARK, glassBlurMode = GlassBlurMode.ON) {
                androidx.compose.foundation.lazy.LazyColumn(
                    state = state,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(40) { index ->
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                        ) {
                            androidx.compose.material3.Text("Item $index")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Item 39").assertExists()
    }

    @Test
    fun librarySortOverlayDark() = sortOverlay("library_sort_overlay_dark", KagiriThemeMode.FROSTED_DARK)

    @Test
    fun librarySortOverlayLight() = sortOverlay("library_sort_overlay_light", KagiriThemeMode.FROSTED_LIGHT)

    private fun sortOverlay(name: String, themeMode: KagiriThemeMode) {
        composeRule.setContent {
            KagiriTheme(themeMode = themeMode, glassBlurMode = GlassBlurMode.ON) {
                CompositionLocalProvider(LocalKagiriStrings provides EnglishStrings) {
                    KagiriAmbientBackdrop {
                        KagiriContentHazeSource(modifier = Modifier.fillMaxSize()) {
                            Library(true)
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sort").performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage("$name.png")
    }
}
