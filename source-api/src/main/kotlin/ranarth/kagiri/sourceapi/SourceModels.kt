package ranarth.kagiri.sourceapi

enum class MediaType {
    MANGA,
    LIGHT_NOVEL,
}

data class SourceInfo(
    val id: String,
    val name: String,
    val lang: String,
    val baseUrl: String,
    val fallbackBaseUrls: List<String> = emptyList(),
    val version: String,
    val mediaTypes: Set<MediaType> = setOf(MediaType.MANGA),
)

enum class PublicationStatus {
    UNKNOWN,
    ONGOING,
    COMPLETED,
    HIATUS,
    CANCELLED,
}

data class SourceBook(
    val id: String,
    val title: String,
    val url: String,
    val coverUrl: String? = null,
    val author: String? = null,
    val artist: String? = null,
    val description: String? = null,
    val genres: List<String> = emptyList(),
    val status: PublicationStatus = PublicationStatus.UNKNOWN,
    val mediaType: MediaType = MediaType.MANGA,
    val rating: Float? = null,
    val ratingCount: Int? = null,
)

data class SourceChapter(
    val id: String,
    val title: String,
    val url: String,
    val number: Double? = null,
    val volume: String? = null,
    val releaseDate: Long? = null,
    val author: String? = null,
)

data class SourcePage(
    val index: Int,
    val imageUrl: String,
    val headers: Map<String, String> = emptyMap(),
)

sealed interface ChapterContent {
    data class MangaPages(val pages: List<SourcePage>) : ChapterContent
    data class NovelHtml(val html: String) : ChapterContent
}

data class PagedResult<T>(
    val items: List<T>,
    val hasNextPage: Boolean,
)

data class SourcePluginDescriptor(
    val id: String,
    val name: String,
    val lang: String,
    val version: String,
    val scriptUrl: String,
    val sha256: String? = null,
    val mediaTypes: Set<MediaType> = setOf(MediaType.MANGA),
)

enum class SourceFilterKind {
    SINGLE,
    MULTI,
}

data class SourceFilterOption(
    val value: String,
    val label: String,
)

data class SourceFilterGroup(
    val id: String,
    val title: String,
    val kind: SourceFilterKind = SourceFilterKind.MULTI,
    val options: List<SourceFilterOption> = emptyList(),
    val defaultValue: String? = null,
    val searchable: Boolean = false,
)

data class SourceCatalogFilters(
    val siteUrl: String = "",
    val groups: List<SourceFilterGroup> = emptyList(),
)

typealias SourceFilterSelection = Map<String, List<String>>
