package ranarth.kagiri.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

@Immutable
class KagiriStrings(private val values: Map<String, String>, val languageCode: String = "en") {
    val isIndonesian: Boolean get() = languageCode == "id"
    val home: String get() = values.getValue("home")
    val library: String get() = values.getValue("library")
    val finder: String get() = values.getValue("finder")
    val settings: String get() = values.getValue("settings")
    val readingActivity: String get() = values.getValue("readingActivity")
    val continueReading: String get() = values.getValue("continueReading")
    val recentHistory: String get() = values.getValue("recentHistory")
    val updates: String get() = values.getValue("updates")
    val noBooksYet: String get() = values.getValue("noBooksYet")
    val noBooksYetHint: String get() = values.getValue("noBooksYetHint")
    val resume: String get() = values.getValue("resume")
    val searchLibrary: String get() = values.getValue("searchLibrary")
    val all: String get() = values.getValue("all")
    val reading: String get() = values.getValue("reading")
    val completed: String get() = values.getValue("completed")
    val importLocalBooks: String get() = values.getValue("importLocalBooks")
    val importLocalBooksHint: String get() = values.getValue("importLocalBooksHint")
    val chooseImportFiles: String get() = values.getValue("chooseImportFiles")
    val importFilesSubtitle: String get() = values.getValue("importFilesSubtitle")
    val libraryEmpty: String get() = values.getValue("libraryEmpty")
    val libraryEmptyHint: String get() = values.getValue("libraryEmptyHint")
    val noMatchingBooks: String get() = values.getValue("noMatchingBooks")
    val noMatchingHint: String get() = values.getValue("noMatchingHint")
    val findHint: String get() = values.getValue("findHint")
    val manga: String get() = values.getValue("manga")
    val novel: String get() = values.getValue("novel")
    val pinnedSources: String get() = values.getValue("pinnedSources")
    val spotlightPicks: String get() = values.getValue("spotlightPicks")
    val sourceDirectory: String get() = values.getValue("sourceDirectory")
    val extensions: String get() = values.getValue("extensions")
    val noSourcesInstalled: String get() = values.getValue("noSourcesInstalled")
    val noSourcesHint: String get() = values.getValue("noSourcesHint")
    val settingsSubtitle: String get() = values.getValue("settingsSubtitle")
    val appGroup: String get() = values.getValue("appGroup")
    val appGroupSubtitle: String get() = values.getValue("appGroupSubtitle")
    val readingGroup: String get() = values.getValue("readingGroup")
    val readingGroupSubtitle: String get() = values.getValue("readingGroupSubtitle")
    val systemGroup: String get() = values.getValue("systemGroup")
    val systemGroupSubtitle: String get() = values.getValue("systemGroupSubtitle")
    val appearance: String get() = values.getValue("appearance")
    val downloads: String get() = values.getValue("downloads")
    val reader: String get() = values.getValue("reader")
    val tracker: String get() = values.getValue("tracker")
    val translation: String get() = values.getValue("translation")
    val glossary: String get() = values.getValue("glossary")
    val network: String get() = values.getValue("network")
    val dataAndStorage: String get() = values.getValue("dataAndStorage")
    val about: String get() = values.getValue("about")
    val queueAndHistory: String get() = values.getValue("queueAndHistory")
    val saved: String get() = values.getValue("saved")
    val pinned: String get() = values.getValue("pinned")
    val browse: String get() = values.getValue("browse")
    val search: String get() = values.getValue("search")
    val loading: String get() = values.getValue("loading")
    val loadMore: String get() = values.getValue("loadMore")
    val back: String get() = values.getValue("back")
    val close: String get() = values.getValue("close")
    val done: String get() = values.getValue("done")
    val retry: String get() = values.getValue("retry")
    val cancel: String get() = values.getValue("cancel")
    val remove: String get() = values.getValue("remove")
    val clear: String get() = values.getValue("clear")
    val add: String get() = values.getValue("add")
    val edit: String get() = values.getValue("edit")
    val delete: String get() = values.getValue("delete")
    val selected: String get() = values.getValue("selected")
    val source: String get() = values.getValue("source")
    val genres: String get() = values.getValue("genres")
    val sort: String get() = values.getValue("sort")
    val sortRecent: String get() = values.getValue("sortRecent")
    val sortTitle: String get() = values.getValue("sortTitle")
    val sortUnread: String get() = values.getValue("sortUnread")
    val allSources: String get() = values.getValue("allSources")
    val allGenres: String get() = values.getValue("allGenres")
    val nothingToFilter: String get() = values.getValue("nothingToFilter")
    val reset: String get() = values.getValue("reset")
    val genresTags: String get() = values.getValue("genresTags")
    val sortOrder: String get() = values.getValue("sortOrder")
    val sourceFilterHint: String get() = values.getValue("sourceFilterHint")
    val genreFilterHint: String get() = values.getValue("genreFilterHint")
    val sortHint: String get() = values.getValue("sortHint")
    val percentComplete: String get() = values.getValue("percentComplete")
    val booksAppearHere: String get() = values.getValue("booksAppearHere")
    val noSourceInstalled: String get() = values.getValue("noSourceInstalled")
    val noUpdatesYet: String get() = values.getValue("noUpdatesYet")
    val todayLabel: String get() = values.getValue("todayLabel")
    val readingGoalToggle: String get() = values.getValue("readingGoalToggle")
    val turnOffGoal: String get() = values.getValue("turnOffGoal")
    val newChaptersAppearHere: String get() = values.getValue("newChaptersAppearHere")
    val checkForUpdates: String get() = values.getValue("checkForUpdates")
    val noUpdatesFromSources: String get() = values.getValue("noUpdatesFromSources")
    val noUpdatesSomeFailed: String get() = values.getValue("noUpdatesSomeFailed")
    val updatesCheckFailed: String get() = values.getValue("updatesCheckFailed")
    val noLibrarySourcesToCheck: String get() = values.getValue("noLibrarySourcesToCheck")
    val newLabel: String get() = values.getValue("newLabel")
    val today: String get() = values.getValue("today")
    val yesterday: String get() = values.getValue("yesterday")
    val justNow: String get() = values.getValue("justNow")
    val dailyReadingGoal: String get() = values.getValue("dailyReadingGoal")
    val dailyGoalHint: String get() = values.getValue("dailyGoalHint")
    val perDay: String get() = values.getValue("perDay")
    val perWeek: String get() = values.getValue("perWeek")
    val quickPresets: String get() = values.getValue("quickPresets")
    val dailyReminder: String get() = values.getValue("dailyReminder")
    val eveningNudge: String get() = values.getValue("eveningNudge")
    val saveGoal: String get() = values.getValue("saveGoal")
    val decreaseGoal: String get() = values.getValue("decreaseGoal")
    val increaseGoal: String get() = values.getValue("increaseGoal")
    val goalLabel: String get() = values.getValue("goalLabel")
    val targetLabel: String get() = values.getValue("targetLabel")
    val vsYesterday: String get() = values.getValue("vsYesterday")
    val sameAsYesterday: String get() = values.getValue("sameAsYesterday")
    val noChaptersToday: String get() = values.getValue("noChaptersToday")
    val chapterReadToday: String get() = values.getValue("chapterReadToday")
    val chaptersReadToday: String get() = values.getValue("chaptersReadToday")
    val minShort: String get() = values.getValue("minShort")
    val pinnedHint: String get() = values.getValue("pinnedHint")
    val manageExtensions: String get() = values.getValue("manageExtensions")
    val more: String get() = values.getValue("more")
    val less: String get() = values.getValue("less")
    val showingPinnedOnly: String get() = values.getValue("showingPinnedOnly")
    val noSourcesMatch: String get() = values.getValue("noSourcesMatch")
    val repositoryAndPlugins: String get() = values.getValue("repositoryAndPlugins")
    val searchExtensions: String get() = values.getValue("searchExtensions")
    val filters: String get() = values.getValue("filters")
    val typeLabel: String get() = values.getValue("typeLabel")
    val languageLabel: String get() = values.getValue("languageLabel")
    val statusLabel: String get() = values.getValue("statusLabel")
    val installed: String get() = values.getValue("installed")
    val notInstalled: String get() = values.getValue("notInstalled")
    val install: String get() = values.getValue("install")
    val working: String get() = values.getValue("working")
    val loadingExtensions: String get() = values.getValue("loadingExtensions")
    val couldNotLoadExtensions: String get() = values.getValue("couldNotLoadExtensions")
    val noExtensionsAvailable: String get() = values.getValue("noExtensionsAvailable")
    val noExtensionsMatch: String get() = values.getValue("noExtensionsMatch")
    val repository: String get() = values.getValue("repository")
    val globalSearch: String get() = values.getValue("globalSearch")
    val searchAllSources: String get() = values.getValue("searchAllSources")
    val searchingSources: String get() = values.getValue("searchingSources")
    val noGlobalResults: String get() = values.getValue("noGlobalResults")
    val globalSearchHint: String get() = values.getValue("globalSearchHint")
    val clearSearch: String get() = values.getValue("clearSearch")
    val results: String get() = values.getValue("results")
    val options: String get() = values.getValue("options")
    val synopsis: String get() = values.getValue("synopsis")
    val readMore: String get() = values.getValue("readMore")
    val inLibrary: String get() = values.getValue("inLibrary")
    val addToLibrary: String get() = values.getValue("addToLibrary")
    val searchChapters: String get() = values.getValue("searchChapters")
    val continueVerb: String get() = values.getValue("continueVerb")
    val readAgainVerb: String get() = values.getValue("readAgainVerb")
    val bookTools: String get() = values.getValue("bookTools")
    val glossaryForThisBook: String get() = values.getValue("glossaryForThisBook")
    val markAllRead: String get() = values.getValue("markAllRead")
    val markAllUnread: String get() = values.getValue("markAllUnread")
    val downloadUnread: String get() = values.getValue("downloadUnread")
    val removeFromLibrary: String get() = values.getValue("removeFromLibrary")
    val mangaTranslator: String get() = values.getValue("mangaTranslator")
    val languagePairing: String get() = values.getValue("languagePairing")
    val exportToCbz: String get() = values.getValue("exportToCbz")
    val exportToEpub: String get() = values.getValue("exportToEpub")
    val noDownloadsYet: String get() = values.getValue("noDownloadsYet")
    val downloadedChapters: String get() = values.getValue("downloadedChapters")
    val localChapters: String get() = values.getValue("localChapters")
    val titleOnlyRules: String get() = values.getValue("titleOnlyRules")
    val migrateBook: String get() = values.getValue("migrateBook")
    val switchSource: String get() = values.getValue("switchSource")
    val thisTitleOnly: String get() = values.getValue("thisTitleOnly")
    val chapters: String get() = values.getValue("chapters")
    val noChaptersYet: String get() = values.getValue("noChaptersYet")
    val readVerb: String get() = values.getValue("readVerb")
    val select: String get() = values.getValue("select")
    val newest: String get() = values.getValue("newest")
    val unread: String get() = values.getValue("unread")
    val readStatus: String get() = values.getValue("readStatus")
    val markRead: String get() = values.getValue("markRead")
    val markUnread: String get() = values.getValue("markUnread")
    val download: String get() = values.getValue("download")
    val downloadChapter: String get() = values.getValue("downloadChapter")
    val translatedChapter: String get() = values.getValue("translatedChapter")
    val downloadedChapter: String get() = values.getValue("downloadedChapter")
    val currentChapter: String get() = values.getValue("currentChapter")
    val downloadQueued: String get() = values.getValue("downloadQueued")
    val downloadingChapter: String get() = values.getValue("downloadingChapter")
    val downloadPaused: String get() = values.getValue("downloadPaused")
    val downloadFailed: String get() = values.getValue("downloadFailed")
    val rating: String get() = values.getValue("rating")
    val statsRead: String get() = values.getValue("statsRead")
    val statsProgress: String get() = values.getValue("statsProgress")
    val statsLatest: String get() = values.getValue("statsLatest")
    val ratingsCount: String get() = values.getValue("ratingsCount")
    val readerSettings: String get() = values.getValue("readerSettings")
    val brightness: String get() = values.getValue("brightness")
    val chapterProgress: String get() = values.getValue("chapterProgress")
    val kagiriVisionTranslation: String get() = values.getValue("kagiriVisionTranslation")
    val provider: String get() = values.getValue("provider")
    val pagesAhead: String get() = values.getValue("pagesAhead")
    val previousChapter: String get() = values.getValue("previousChapter")
    val nextChapter: String get() = values.getValue("nextChapter")
    val page: String get() = values.getValue("page")
    val fontSize: String get() = values.getValue("fontSize")
    val lineHeight: String get() = values.getValue("lineHeight")
    val readingMode: String get() = values.getValue("readingMode")
    val pageCounter: String get() = values.getValue("pageCounter")
    val fullscreen: String get() = values.getValue("fullscreen")
    val floatingNavigation: String get() = values.getValue("floatingNavigation")
    val doubleTap: String get() = values.getValue("doubleTap")
    val glassBlur: String get() = values.getValue("glassBlur")
    val appLanguage: String get() = values.getValue("appLanguage")
    val theme: String get() = values.getValue("theme")
    val columns: String get() = values.getValue("columns")
    val defaultSort: String get() = values.getValue("defaultSort")
    val availableTrackers: String get() = values.getValue("availableTrackers")
    val notConnected: String get() = values.getValue("notConnected")
    val syncBehavior: String get() = values.getValue("syncBehavior")
    val sourceLanguage: String get() = values.getValue("sourceLanguage")
    val targetLanguage: String get() = values.getValue("targetLanguage")
    val autoDetect: String get() = values.getValue("autoDetect")
    val apiKeys: String get() = values.getValue("apiKeys")
    val fallbackProvider: String get() = values.getValue("fallbackProvider")
    val perBookGlossary: String get() = values.getValue("perBookGlossary")
    val saveTerm: String get() = values.getValue("saveTerm")
    val term: String get() = values.getValue("term")
    val keepAsIs: String get() = values.getValue("keepAsIs")
    val caseSensitive: String get() = values.getValue("caseSensitive")
    val nothingDownloaded: String get() = values.getValue("nothingDownloaded")
    val downloadsAppearHere: String get() = values.getValue("downloadsAppearHere")
    val deviceStorage: String get() = values.getValue("deviceStorage")
    val noTitlesReturned: String get() = values.getValue("noTitlesReturned")
    val couldNotLoad: String get() = values.getValue("couldNotLoad")
    val selectChapters: String get() = values.getValue("selectChapters")
    val selectChaptersHint: String get() = values.getValue("selectChaptersHint")
    val fromChapterNo: String get() = values.getValue("fromChapterNo")
    val toChapterNo: String get() = values.getValue("toChapterNo")
    val action: String get() = values.getValue("action")
    val translate: String get() = values.getValue("translate")
    val deleteTranslations: String get() = values.getValue("deleteTranslations")
    val deleteDownloads: String get() = values.getValue("deleteDownloads")
    val apply: String get() = values.getValue("apply")
    val invalidChapterRange: String get() = values.getValue("invalidChapterRange")
    val noChaptersInRange: String get() = values.getValue("noChaptersInRange")
    val chapterSelected: String get() = values.getValue("chapterSelected")
    val chaptersSelected: String get() = values.getValue("chaptersSelected")
    val selectAll: String get() = values.getValue("selectAll")
    val aboutSubtitle: String get() = values.getValue("aboutSubtitle")
    val version: String get() = values.getValue("version")
    val githubRepository: String get() = values.getValue("githubRepository")
    val reportIssue: String get() = values.getValue("reportIssue")
    val reportIssueHint: String get() = values.getValue("reportIssueHint")
    val support: String get() = values.getValue("support")
    val supportHint: String get() = values.getValue("supportHint")
    val exportLogs: String get() = values.getValue("exportLogs")
    val exportLogsHint: String get() = values.getValue("exportLogsHint")
    val checkingUpdates: String get() = values.getValue("checkingUpdates")
    val updateAvailableTitle: String get() = values.getValue("updateAvailableTitle")
    val updateAvailableMessage: String get() = values.getValue("updateAvailableMessage")
    val whatsNew: String get() = values.getValue("whatsNew")
    val updateAction: String get() = values.getValue("updateAction")
    val upToDate: String get() = values.getValue("upToDate")
    val noReleaseYet: String get() = values.getValue("noReleaseYet")
    val updateCheckFailed: String get() = values.getValue("updateCheckFailed")
    val kagiriUpdateNotification: String get() = values.getValue("kagiriUpdateNotification")
    val kagiriUpdateNotificationSubtitle: String get() = values.getValue("kagiriUpdateNotificationSubtitle")
    val updateNotification: String get() = values.getValue("updateNotification")
    val updateNotificationHint: String get() = values.getValue("updateNotificationHint")
    val updateInformation: String get() = values.getValue("updateInformation")
    val updateInformationHint: String get() = values.getValue("updateInformationHint")
    val noLogsYet: String get() = values.getValue("noLogsYet")
    val exportLogsFailed: String get() = values.getValue("exportLogsFailed")
    val openLinkFailed: String get() = values.getValue("openLinkFailed")
}

val EnglishStrings = KagiriStrings(mapOf(
    "home" to "Home",
    "library" to "Library",
    "finder" to "Finder",
    "settings" to "Settings",
    "readingActivity" to "Reading Activity",
    "continueReading" to "Continue Reading",
    "recentHistory" to "Recent History",
    "updates" to "Updates",
    "noBooksYet" to "No books yet",
    "noBooksYetHint" to "Find a title in Finder or import local books from Library.",
    "resume" to "Resume",
    "searchLibrary" to "Search books, authors, sources...",
    "all" to "All",
    "reading" to "Reading",
    "completed" to "Completed",
    "importLocalBooks" to "Import local books",
    "importLocalBooksHint" to "Add EPUB, FB2, TXT or PDF books to the local library. Book files remain on this device; single or batch.",
    "chooseImportFiles" to "Choose EPUB, FB2, TXT or PDF files",
    "importFilesSubtitle" to "Single or multiple files \u00b7 stays on this device",
    "libraryEmpty" to "Your library is empty",
    "libraryEmptyHint" to "Add a title from Finder or import local books to start reading.",
    "noMatchingBooks" to "No matching books",
    "noMatchingHint" to "Try a different search or filter.",
    "findHint" to "Find manga, novels, or sources...",
    "manga" to "Manga",
    "novel" to "Novel",
    "pinnedSources" to "Pinned Sources",
    "spotlightPicks" to "Spotlight Picks",
    "sourceDirectory" to "Source Directory",
    "extensions" to "Extensions",
    "noSourcesInstalled" to "No sources installed",
    "noSourcesHint" to "Install a source from Extensions to start browsing manga and novels.",
    "settingsSubtitle" to "Reading, appearance and data",
    "appGroup" to "App",
    "appGroupSubtitle" to "Look, library and updates",
    "readingGroup" to "Reading",
    "readingGroupSubtitle" to "Reader, tracker and translation",
    "systemGroup" to "System",
    "systemGroupSubtitle" to "Network, storage and about",
    "appearance" to "Appearance",
    "downloads" to "Downloads",
    "reader" to "Reader",
    "tracker" to "Tracker",
    "translation" to "Translation",
    "glossary" to "Glossary",
    "network" to "Network",
    "dataAndStorage" to "Data and storage",
    "about" to "About",
    "queueAndHistory" to "Queue and history",
    "saved" to "saved",
    "pinned" to "Pinned",
    "browse" to "Browse",
    "search" to "Search",
    "loading" to "Loading...",
    "loadMore" to "Load more",
    "back" to "Back",
    "close" to "Close",
    "done" to "Done",
    "retry" to "Retry",
    "cancel" to "Cancel",
    "remove" to "Remove",
    "clear" to "Clear",
    "add" to "Add",
    "edit" to "Edit",
    "delete" to "Delete",
    "selected" to "selected",
    "source" to "Source",
    "genres" to "Genres",
    "sort" to "Sort",
    "sortRecent" to "Recent",
    "sortTitle" to "Title",
    "sortUnread" to "Unread",
    "allSources" to "All sources",
    "allGenres" to "All genres",
    "nothingToFilter" to "Nothing to filter yet.",
    "reset" to "Reset",
    "genresTags" to "Genres & tags",
    "sortOrder" to "Sort order",
    "sourceFilterHint" to "Show books from the picked sources, or all of them.",
    "genreFilterHint" to "Show books with any of these, in both places at once.",
    "sortHint" to "How the shelf is ordered. Tap the selected one again to flip direction.",
    "percentComplete" to "complete",
    "booksAppearHere" to "Books you open will appear here.",
    "noSourceInstalled" to "No source installed yet. Install one from Finder to see updates here.",
    "noUpdatesYet" to "No new chapters yet.",
    "todayLabel" to "today",
    "readingGoalToggle" to "Daily reading goal",
    "turnOffGoal" to "Turn off goal",
    "newChaptersAppearHere" to "New chapters from your library will appear here.",
    "checkForUpdates" to "Check for updates",
    "noUpdatesFromSources" to "No updates from the available sources",
    "noUpdatesSomeFailed" to "No updates found, but %d book(s) could not be checked",
    "updatesCheckFailed" to "Update check failed: %s",
    "noLibrarySourcesToCheck" to "No library books from installed sources to check",
    "newLabel" to "new",
    "today" to "Today",
    "yesterday" to "Yesterday",
    "justNow" to "just now",
    "dailyReadingGoal" to "DAILY READING GOAL",
    "dailyGoalHint" to "Set your daily reading target to keep your streak and progress ring on track",
    "perDay" to "per day",
    "perWeek" to "week",
    "quickPresets" to "Quick presets",
    "dailyReminder" to "Daily reminder",
    "eveningNudge" to "Evening nudge",
    "saveGoal" to "Save goal",
    "decreaseGoal" to "Decrease goal",
    "increaseGoal" to "Increase goal",
    "goalLabel" to "Goal",
    "targetLabel" to "Target",
    "vsYesterday" to "vs yesterday",
    "sameAsYesterday" to "Same as yesterday",
    "noChaptersToday" to "No chapters read today",
    "chapterReadToday" to "chapter read today",
    "chaptersReadToday" to "chapters read today",
    "minShort" to "min",
    "pinnedHint" to "Long-press a source in the directory to pin it here.",
    "manageExtensions" to "Manage extensions",
    "more" to "More",
    "less" to "Less",
    "showingPinnedOnly" to "Showing pinned source only. Tap it again to clear.",
    "noSourcesMatch" to "No installed sources match these filters.",
    "repositoryAndPlugins" to "Repository and plugins",
    "searchExtensions" to "Search extensions",
    "filters" to "Filters",
    "typeLabel" to "Type",
    "languageLabel" to "Language",
    "statusLabel" to "Status",
    "installed" to "Installed",
    "notInstalled" to "Not installed",
    "install" to "Install",
    "working" to "Working...",
    "loadingExtensions" to "Loading extensions...",
    "couldNotLoadExtensions" to "Could not load extensions",
    "noExtensionsAvailable" to "No extensions available yet.",
    "noExtensionsMatch" to "No extensions match your search.",
    "repository" to "Repository",
    "globalSearch" to "Global search",
    "searchAllSources" to "Search all installed sources",
    "searchingSources" to "Searching installed sources...",
    "noGlobalResults" to "No titles found in your installed sources.",
    "globalSearchHint" to "Search titles across every installed source at once.",
    "clearSearch" to "Clear search",
    "results" to "results",
    "options" to "Options",
    "synopsis" to "Synopsis",
    "readMore" to "Read more",
    "inLibrary" to "In library",
    "addToLibrary" to "Add to library",
    "searchChapters" to "Search chapters (number or title)...",
    "continueVerb" to "Continue",
    "readAgainVerb" to "Read again",
    "bookTools" to "Book tools",
    "glossaryForThisBook" to "Glossary for this book",
    "markAllRead" to "Mark all as read",
    "markAllUnread" to "Mark all as unread",
    "downloadUnread" to "Download unread chapters",
    "removeFromLibrary" to "Remove from library",
    "mangaTranslator" to "Manga translator",
    "languagePairing" to "Language pairing",
    "exportToCbz" to "Export to CBZ",
    "exportToEpub" to "Export to EPUB",
    "noDownloadsYet" to "No downloads yet",
    "downloadedChapters" to "Downloaded chapters",
    "localChapters" to "Local chapters",
    "titleOnlyRules" to "Title-only rules",
    "migrateBook" to "Migrate book",
    "switchSource" to "Switch source",
    "thisTitleOnly" to "This title only",
    "chapters" to "Chapters",
    "noChaptersYet" to "No chapters yet",
    "readVerb" to "Read",
    "select" to "Select",
    "newest" to "Newest",
    "unread" to "Unread",
    "readStatus" to "Read",
    "markRead" to "Mark read",
    "markUnread" to "Mark unread",
    "download" to "Download",
    "downloadChapter" to "Download chapter",
    "translatedChapter" to "Translation available",
    "downloadedChapter" to "Downloaded",
    "currentChapter" to "Current chapter",
    "downloadQueued" to "Queued",
    "downloadingChapter" to "Downloading",
    "downloadPaused" to "Download paused",
    "downloadFailed" to "Download failed",
    "rating" to "Rating",
    "statsRead" to "Read",
    "statsProgress" to "Progress",
    "statsLatest" to "Latest",
    "ratingsCount" to "ratings",
    "readerSettings" to "Reader Settings",
    "brightness" to "Brightness",
    "chapterProgress" to "Chapter progress",
    "kagiriVisionTranslation" to "Kagiri Vision Translation",
    "provider" to "Provider",
    "pagesAhead" to "Pages ahead",
    "previousChapter" to "Previous chapter",
    "nextChapter" to "Next chapter",
    "page" to "Page",
    "fontSize" to "Font size",
    "lineHeight" to "Line height",
    "readingMode" to "Reading mode",
    "pageCounter" to "Page counter",
    "fullscreen" to "Fullscreen",
    "floatingNavigation" to "Floating Navigation",
    "doubleTap" to "Double tap",
    "glassBlur" to "Glass blur",
    "appLanguage" to "App language",
    "theme" to "Theme",
    "columns" to "Columns",
    "defaultSort" to "Default sort",
    "availableTrackers" to "Available trackers",
    "notConnected" to "Not connected",
    "syncBehavior" to "Sync behavior",
    "sourceLanguage" to "Source language",
    "targetLanguage" to "Target language",
    "autoDetect" to "Auto detect",
    "apiKeys" to "API keys",
    "fallbackProvider" to "Fallback provider",
    "perBookGlossary" to "Per-book Glossary",
    "saveTerm" to "Save term",
    "term" to "Term",
    "keepAsIs" to "Keep as is",
    "caseSensitive" to "Case-sensitive",
    "nothingDownloaded" to "Nothing downloaded yet.",
    "downloadsAppearHere" to "Chapters you download will appear here.",
    "deviceStorage" to "Device storage",
    "noTitlesReturned" to "No titles returned by",
    "couldNotLoad" to "Could not load",
    "selectChapters" to "Select chapters",
    "selectChaptersHint" to "Set a chapter range and one action \u2014 no need to tap chapters one by one",
    "fromChapterNo" to "From chapter \u2116",
    "toChapterNo" to "To chapter \u2116",
    "action" to "Action",
    "translate" to "Translate",
    "deleteTranslations" to "Delete translations",
    "deleteDownloads" to "Delete downloads",
    "apply" to "Apply",
    "invalidChapterRange" to "Enter a valid range, with From not after To.",
    "noChaptersInRange" to "No chapters fall in that range.",
    "chapterSelected" to "chapter selected",
    "chaptersSelected" to "chapters selected",
    "selectAll" to "Select all",
    "aboutSubtitle" to "Version, source code and support",
    "version" to "Version",
    "githubRepository" to "GitHub repository",
    "reportIssue" to "Report an issue",
    "reportIssueHint" to "Create a bug report on GitHub",
    "support" to "Support",
    "supportHint" to "Help us find a problem",
    "exportLogs" to "Export logs",
    "exportLogsHint" to "Share the log file for troubleshooting",
    "checkingUpdates" to "Checking for updates\u2026",
    "updateAvailableTitle" to "Update available",
    "updateAvailableMessage" to "Kagiri %1\$s is available. You are on v%2\$s.",
    "whatsNew" to "WHAT'S NEW",
    "updateAction" to "Update",
    "upToDate" to "You are on the latest version (v%1\$s).",
    "noReleaseYet" to "No release published yet. You are on v%1\$s.",
    "updateCheckFailed" to "Update check failed: %1\$s",
    "kagiriUpdateNotification" to "Kagiri Update Notification",
    "kagiriUpdateNotificationSubtitle" to "New Kagiri versions",
    "updateNotification" to "Update Notification",
    "updateNotificationHint" to "Send a notification when a new Kagiri version is available",
    "updateInformation" to "Update Information",
    "updateInformationHint" to "Show update information when a new version is available",
    "noLogsYet" to "No logs recorded yet.",
    "exportLogsFailed" to "Could not export logs",
    "openLinkFailed" to "Could not open link",
))

val IndonesianStrings = KagiriStrings(mapOf(
    "home" to "Beranda",
    "library" to "Library",
    "finder" to "Finder",
    "settings" to "Pengaturan",
    "readingActivity" to "Aktivitas membaca",
    "continueReading" to "Lanjut membaca",
    "recentHistory" to "Terakhir dibaca",
    "updates" to "Update",
    "noBooksYet" to "Belum ada buku",
    "noBooksYetHint" to "Cari judul di Finder atau import buku lokal dari Library.",
    "resume" to "Lanjut",
    "searchLibrary" to "Cari buku, penulis, source...",
    "all" to "Semua",
    "reading" to "Membaca",
    "completed" to "Selesai",
    "importLocalBooks" to "Import buku lokal",
    "importLocalBooksHint" to "Tambahkan buku EPUB, FB2, TXT, atau PDF ke library lokal. Filenya tetap di HP ini, bisa satu atau banyak sekaligus.",
    "chooseImportFiles" to "Pilih file EPUB, FB2, TXT, atau PDF",
    "importFilesSubtitle" to "Satu atau banyak file \u00b7 tetap di perangkat ini",
    "libraryEmpty" to "Library kamu masih kosong",
    "libraryEmptyHint" to "Tambah judul dari Finder atau import buku lokal buat mulai baca.",
    "noMatchingBooks" to "Tidak ada buku yang cocok",
    "noMatchingHint" to "Coba pencarian atau filter lain.",
    "findHint" to "Cari manga, novel, atau sumber...",
    "manga" to "Manga",
    "novel" to "Novel",
    "pinnedSources" to "Source tersemat",
    "spotlightPicks" to "Pilihan untukmu",
    "sourceDirectory" to "Daftar source",
    "extensions" to "Extensions",
    "noSourcesInstalled" to "Belum ada source terpasang",
    "noSourcesHint" to "Install source dari Extensions buat mulai cari manga dan novel.",
    "settingsSubtitle" to "Tampilan, bacaan, dan data",
    "appGroup" to "Aplikasi",
    "appGroupSubtitle" to "Tampilan, library, dan update",
    "readingGroup" to "Membaca",
    "readingGroupSubtitle" to "Reader, tracker, dan terjemahan",
    "systemGroup" to "Sistem",
    "systemGroupSubtitle" to "Network, storage, dan info aplikasi",
    "appearance" to "Appearance",
    "downloads" to "Download",
    "reader" to "Reader",
    "tracker" to "Tracker",
    "translation" to "Translation",
    "glossary" to "Glossary",
    "network" to "Network",
    "dataAndStorage" to "Data & storage",
    "about" to "About",
    "queueAndHistory" to "Antrean & riwayat",
    "saved" to "tersimpan",
    "pinned" to "Tersemat",
    "browse" to "Lihat",
    "search" to "Cari",
    "loading" to "Memuat...",
    "loadMore" to "Muat lebih banyak",
    "back" to "Kembali",
    "close" to "Tutup",
    "done" to "Selesai",
    "retry" to "Coba lagi",
    "cancel" to "Batal",
    "remove" to "Hapus",
    "clear" to "Hapus",
    "add" to "Tambah",
    "edit" to "Ubah",
    "delete" to "Hapus",
    "selected" to "dipilih",
    "source" to "Source",
    "genres" to "Genre",
    "sort" to "Urutkan",
    "sortRecent" to "Terbaru",
    "sortTitle" to "Judul",
    "sortUnread" to "Belum dibaca",
    "allSources" to "Semua source",
    "allGenres" to "Semua genre",
    "nothingToFilter" to "Belum ada yang bisa difilter.",
    "reset" to "Reset",
    "genresTags" to "Genre & tag",
    "sortOrder" to "Urutan",
    "sourceFilterHint" to "Tampilkan buku dari source pilihan, atau semuanya.",
    "genreFilterHint" to "Tampilkan buku dengan salah satu genre ini, di kedua tempat sekaligus.",
    "sortHint" to "Urutan buku di rak. Tap pilihan yang aktif buat balik arahnya.",
    "percentComplete" to "selesai",
    "booksAppearHere" to "Buku yang kamu buka bakal muncul di sini.",
    "noSourceInstalled" to "Belum ada source terpasang. Install dari Finder buat lihat update di sini.",
    "noUpdatesYet" to "Belum ada chapter baru.",
    "todayLabel" to "hari ini",
    "readingGoalToggle" to "Target membaca harian",
    "turnOffGoal" to "Matikan target",
    "newChaptersAppearHere" to "Chapter baru dari library kamu bakal muncul di sini.",
    "checkForUpdates" to "Cek update",
    "noUpdatesFromSources" to "Tidak ada update dari sumber yang tersedia",
    "noUpdatesSomeFailed" to "Tidak ada update, tapi %d buku gagal dicek",
    "updatesCheckFailed" to "Pemeriksaan update gagal: %s",
    "noLibrarySourcesToCheck" to "Tidak ada buku di library dari source terpasang buat dicek",
    "newLabel" to "baru",
    "today" to "Hari ini",
    "yesterday" to "Kemarin",
    "justNow" to "baru saja",
    "dailyReadingGoal" to "TARGET MEMBACA HARIAN",
    "dailyGoalHint" to "Atur target harian biar streak dan ring progresmu tetap jalan",
    "perDay" to "per hari",
    "perWeek" to "minggu",
    "quickPresets" to "Preset cepat",
    "dailyReminder" to "Pengingat harian",
    "eveningNudge" to "Pengingat malam",
    "saveGoal" to "Simpan target",
    "decreaseGoal" to "Kurangi target",
    "increaseGoal" to "Tambah target",
    "goalLabel" to "Target",
    "targetLabel" to "Target",
    "vsYesterday" to "vs kemarin",
    "sameAsYesterday" to "Sama seperti kemarin",
    "noChaptersToday" to "Belum ada chapter yang dibaca hari ini",
    "chapterReadToday" to "chapter dibaca hari ini",
    "chaptersReadToday" to "chapter dibaca hari ini",
    "minShort" to "mnt",
    "pinnedHint" to "Tekan lama source di daftar buat menyematkannya di sini.",
    "manageExtensions" to "Manage Extensions",
    "more" to "Lainnya",
    "less" to "Lebih sedikit",
    "showingPinnedOnly" to "Lagi menampilkan source tersemat saja. Tap lagi buat menghapus filter.",
    "noSourcesMatch" to "Tidak ada source terpasang yang cocok dengan filter ini.",
    "repositoryAndPlugins" to "Repository & plugin",
    "searchExtensions" to "Cari extensions",
    "filters" to "Filter",
    "typeLabel" to "Tipe",
    "languageLabel" to "Bahasa",
    "statusLabel" to "Status",
    "installed" to "Terinstall",
    "notInstalled" to "Belum terinstall",
    "install" to "Install",
    "working" to "Sebentar...",
    "loadingExtensions" to "Memuat extensions...",
    "couldNotLoadExtensions" to "Gagal memuat extensions",
    "noExtensionsAvailable" to "Belum ada extensions yang tersedia.",
    "noExtensionsMatch" to "Tidak ada extensions yang cocok dengan pencarianmu.",
    "repository" to "Repository",
    "globalSearch" to "Global search",
    "searchAllSources" to "Cari di semua source terpasang",
    "searchingSources" to "Mencari di source terpasang...",
    "noGlobalResults" to "Tidak ada judul yang ketemu di source terpasang.",
    "globalSearchHint" to "Cari judul di semua source terpasang sekaligus.",
    "clearSearch" to "Hapus pencarian",
    "results" to "hasil",
    "options" to "Opsi",
    "synopsis" to "Sinopsis",
    "readMore" to "Baca selengkapnya",
    "inLibrary" to "Di library",
    "addToLibrary" to "Tambah ke library",
    "searchChapters" to "Cari chapter (nomor atau judul)...",
    "continueVerb" to "Lanjut",
    "readAgainVerb" to "Baca lagi",
    "bookTools" to "Book tools",
    "glossaryForThisBook" to "Glossary untuk buku ini",
    "markAllRead" to "Tandai semua sudah dibaca",
    "markAllUnread" to "Tandai semua belum dibaca",
    "downloadUnread" to "Download chapter yang belum dibaca",
    "removeFromLibrary" to "Hapus dari library",
    "mangaTranslator" to "Penerjemah manga",
    "languagePairing" to "Pasangan bahasa",
    "exportToCbz" to "Ekspor ke CBZ",
    "exportToEpub" to "Ekspor ke EPUB",
    "noDownloadsYet" to "Belum ada unduhan",
    "downloadedChapters" to "Chapter yang sudah didownload",
    "localChapters" to "Chapter lokal",
    "titleOnlyRules" to "Aturan khusus judul ini",
    "migrateBook" to "Migrasi buku",
    "switchSource" to "Ganti source",
    "thisTitleOnly" to "Khusus judul ini",
    "chapters" to "Chapter",
    "noChaptersYet" to "Belum ada chapter",
    "readVerb" to "Baca",
    "select" to "Pilih",
    "newest" to "Terbaru",
    "unread" to "Belum dibaca",
    "readStatus" to "Sudah dibaca",
    "markRead" to "Tandai dibaca",
    "markUnread" to "Tandai belum dibaca",
    "download" to "Download",
    "downloadChapter" to "Download chapter",
    "translatedChapter" to "Terjemahan tersedia",
    "downloadedChapter" to "Sudah didownload",
    "currentChapter" to "Chapter saat ini",
    "downloadQueued" to "Dalam antrean",
    "downloadingChapter" to "Lagi download",
    "downloadPaused" to "Download dijeda",
    "downloadFailed" to "Download gagal",
    "rating" to "Rating",
    "statsRead" to "Dibaca",
    "statsProgress" to "Progres",
    "statsLatest" to "Terakhir",
    "ratingsCount" to "rating",
    "readerSettings" to "Pengaturan reader",
    "brightness" to "Kecerahan",
    "chapterProgress" to "Progres chapter",
    "kagiriVisionTranslation" to "Kagiri Vision Translation",
    "provider" to "Provider",
    "pagesAhead" to "Pages ahead",
    "previousChapter" to "Chapter sebelumnya",
    "nextChapter" to "Chapter berikutnya",
    "page" to "Halaman",
    "fontSize" to "Ukuran font",
    "lineHeight" to "Tinggi baris",
    "readingMode" to "Mode membaca",
    "pageCounter" to "Nomor halaman",
    "fullscreen" to "Layar penuh",
    "floatingNavigation" to "Floating Navigation",
    "doubleTap" to "Double tap",
    "glassBlur" to "Glass blur",
    "appLanguage" to "Bahasa aplikasi",
    "theme" to "Tema",
    "columns" to "Kolom",
    "defaultSort" to "Urutan bawaan",
    "availableTrackers" to "Tracker yang tersedia",
    "notConnected" to "Tidak terhubung",
    "syncBehavior" to "Perilaku sinkronisasi",
    "sourceLanguage" to "Bahasa sumber",
    "targetLanguage" to "Bahasa target",
    "autoDetect" to "Deteksi otomatis",
    "apiKeys" to "API key",
    "fallbackProvider" to "Provider cadangan",
    "perBookGlossary" to "Glossary per buku",
    "saveTerm" to "Simpan term",
    "term" to "Term",
    "keepAsIs" to "Keep as is",
    "caseSensitive" to "Case-sensitive",
    "nothingDownloaded" to "Belum ada yang didownload.",
    "downloadsAppearHere" to "Chapter yang kamu download bakal muncul di sini.",
    "deviceStorage" to "Storage perangkat",
    "noTitlesReturned" to "Tidak ada judul dari",
    "couldNotLoad" to "Gagal memuat",
    "selectChapters" to "Pilih chapter",
    "selectChaptersHint" to "Atur rentang chapter dan satu aksi \u2014 nggak perlu tap chapter satu-satu",
    "fromChapterNo" to "Dari chapter \u2116",
    "toChapterNo" to "Sampai chapter \u2116",
    "action" to "Aksi",
    "translate" to "Terjemahkan",
    "deleteTranslations" to "Hapus terjemahan",
    "deleteDownloads" to "Hapus unduhan",
    "apply" to "Terapkan",
    "invalidChapterRange" to "Rentangnya nggak valid, Dari nggak boleh lewat Sampai.",
    "noChaptersInRange" to "Tidak ada chapter di rentang itu.",
    "chapterSelected" to "chapter dipilih",
    "chaptersSelected" to "chapter dipilih",
    "selectAll" to "Pilih semua",
    "aboutSubtitle" to "Versi, source code, dan bantuan",
    "version" to "Versi",
    "githubRepository" to "GitHub repository",
    "reportIssue" to "Laporkan bug",
    "reportIssueHint" to "Buat laporan bug di GitHub",
    "support" to "Support",
    "supportHint" to "Bantu kami cari masalahnya",
    "exportLogs" to "Export logs",
    "exportLogsHint" to "Bagikan file log buat bantu troubleshooting",
    "checkingUpdates" to "Lagi cek update\u2026",
    "updateAvailableTitle" to "Update tersedia",
    "updateAvailableMessage" to "Kagiri %1\$s sudah rilis. Kamu lagi pakai v%2\$s.",
    "whatsNew" to "YANG BARU",
    "updateAction" to "Update",
    "upToDate" to "Kamu sudah pakai versi terbaru (v%1\$s).",
    "noReleaseYet" to "Belum ada rilis yang diterbitkan. Kamu lagi pakai v%1\$s.",
    "updateCheckFailed" to "Cek update gagal: %1\$s",
    "kagiriUpdateNotification" to "Kagiri Update Notification",
    "kagiriUpdateNotificationSubtitle" to "Versi Kagiri baru",
    "updateNotification" to "Update Notification",
    "updateNotificationHint" to "Kirim notifikasi kalau ada versi Kagiri baru",
    "updateInformation" to "Update Information",
    "updateInformationHint" to "Tampilkan info update kalau ada versi baru",
    "noLogsYet" to "Belum ada log yang tercatat.",
    "exportLogsFailed" to "Gagal export log",
    "openLinkFailed" to "Gagal membuka link",
), languageCode = "id")

fun kagiriStringsFor(language: String): KagiriStrings =
    if (language.startsWith("id", ignoreCase = true) ||
        language.contains("indonesia", ignoreCase = true)
    ) {
        IndonesianStrings
    } else {
        EnglishStrings
    }

val LocalKagiriStrings = staticCompositionLocalOf { EnglishStrings }

/** Natural Indonesian for strings that live outside KagiriStrings, keyed by the English source text. */
fun KagiriStrings.tr(english: String): String =
    if (!isIndonesian) english else KagiriI18nDictionary[english] ?: english

/** Locale for non-Compose surfaces (toasts, notifications, errors). Set at startup and on language change. */
object KagiriLocale {
    @Volatile var indonesian: Boolean = false
    fun setLanguage(language: String) {
        indonesian = language.startsWith("id", ignoreCase = true) ||
            language.contains("indonesia", ignoreCase = true)
    }
    fun tr(english: String): String =
        if (!indonesian) english else KagiriI18nDictionary[english] ?: english
}

val KagiriI18nDictionary: Map<String, String> by lazy {
    I18nDictSettings + I18nDictSettingsBatch3 + I18nDictReader + I18nDictMain + I18nDictCore
}

/** Shorthand for hardcoded UI text; follows the app language via KagiriLocale. */
fun tr(english: String): String = KagiriLocale.tr(english)
