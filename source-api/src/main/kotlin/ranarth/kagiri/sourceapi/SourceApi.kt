package ranarth.kagiri.sourceapi

interface KagiriSource {
    val info: SourceInfo

    suspend fun search(query: String, page: Int = 1): PagedResult<SourceBook>

    suspend fun popular(page: Int = 1): PagedResult<SourceBook>

    suspend fun catalogFilters(): SourceCatalogFilters = SourceCatalogFilters()

    suspend fun search(
        query: String,
        page: Int,
        filters: SourceFilterSelection,
    ): PagedResult<SourceBook> = search(query, page)

    suspend fun popular(
        page: Int,
        filters: SourceFilterSelection,
    ): PagedResult<SourceBook> = popular(page)

    suspend fun latest(page: Int = 1): PagedResult<SourceBook>

    suspend fun getBookDetail(bookUrl: String): SourceBook

    suspend fun getChapters(bookUrl: String): List<SourceChapter>

    suspend fun getChapterContent(chapterUrl: String): ChapterContent
}

interface SourcePluginLoader {
    suspend fun loadDescriptors(lang: String): List<SourcePluginDescriptor>

    suspend fun loadSource(descriptor: SourcePluginDescriptor): KagiriSource
}
