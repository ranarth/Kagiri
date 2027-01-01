package ranarth.kagiri.sourceapi

/**
 * Media format provided by a Kagiri external source.
 */
enum class MediaType {
    MANGA,
    LIGHT_NOVEL,
}

/**
 * Metadata describing a registered source plugin.
 */
data class SourceInfo(
    val id: String,
    val name: String,
    val lang: String,
    val baseUrl: String,
    val fallbackBaseUrls: List<String> = emptyList(),
    val version: String,
    val mediaTypes: Set<MediaType> = setOf(MediaType.MANGA),
)

/**
 * Publication status normalized across external sources.
 */
enum class PublicationStatus {
    UNKNOWN,
    ONGOING,
    COMPLETED,
    HIATUS,
    CANCELLED,
}

/**
 * Book summary returned by search, popular, latest, or detail endpoints.
 */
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
)

/**
 * Chapter entry returned by a source, including optional release date and author.
 */
data class SourceChapter(
    val id: String,
    val title: String,
    val url: String,
    val number: Double? = null,
    val volume: String? = null,
    val releaseDate: Long? = null,
    val author: String? = null,
)

/**
 * Single image page inside a manga/comic chapter.
 */
data class SourcePage(
    val index: Int,
    val imageUrl: String,
    val headers: Map<String, String> = emptyMap(),
)

/**
 * Content payload for a chapter.
 */
sealed interface ChapterContent {
    data class MangaPages(val pages: List<SourcePage>) : ChapterContent
    data class NovelHtml(val html: String) : ChapterContent
}

/**
 * Paginated list wrapper for catalog and search responses.
 */
data class PagedResult<T>(
    val items: List<T>,
    val hasNextPage: Boolean,
)

/**
 * Descriptor for a Lua plugin catalog entry (per-language index.yaml format).
 */
data class SourcePluginDescriptor(
    val id: String,
    val name: String,
    val lang: String,
    val version: String,
    val scriptUrl: String,
    val sha256: String? = null,
    val mediaTypes: Set<MediaType> = setOf(MediaType.MANGA),
)
