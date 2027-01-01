package ranarth.kagiri.sourceapi

/**
 * Clean-room contract implemented by every Kagiri source plugin (including Lua-backed plugins).
 */
interface KagiriSource {
    val info: SourceInfo

    suspend fun search(query: String, page: Int = 1): PagedResult<SourceBook>

    suspend fun popular(page: Int = 1): PagedResult<SourceBook>

    suspend fun latest(page: Int = 1): PagedResult<SourceBook>

    suspend fun getBookDetail(bookUrl: String): SourceBook

    suspend fun getChapters(bookUrl: String): List<SourceChapter>

    suspend fun getChapterContent(chapterUrl: String): ChapterContent
}

/**
 * Loader contract for discovering and instantiating external Lua source plugins.
 */
interface SourcePluginLoader {
    suspend fun loadDescriptors(lang: String): List<SourcePluginDescriptor>

    suspend fun loadSource(descriptor: SourcePluginDescriptor): KagiriSource
}
