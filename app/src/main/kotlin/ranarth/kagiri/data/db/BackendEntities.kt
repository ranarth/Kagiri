package ranarth.kagiri.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "translation_logs",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["bookId"]),
        Index(value = ["success"]),
    ],
)
data class TranslationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val provider: String,
    val sourceLang: String,
    val targetLang: String,
    val bookId: Long? = null,
    val chapterId: Long? = null,
    val sourcePreview: String = "",
    val translatedPreview: String = "",
    val sourceChars: Int = 0,
    val translatedChars: Int = 0,
    val durationMs: Long = 0L,
    val success: Boolean = true,
    val fromCache: Boolean = false,
    val errorMessage: String? = null,
    val createdAt: Long = 0L,
)

@Entity(
    tableName = "translation_partial_cache",
    indices = [
        Index(value = ["cacheKey"], unique = true),
        Index(value = ["expiresAt"]),
        Index(value = ["bookId", "chapterId"]),
    ],
)
data class TranslationPartialCacheEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cacheKey: String,
    val bookId: Long? = null,
    val chapterId: Long? = null,
    val unitKey: String = "",
    val chunkIndex: Int = 0,
    val chunkCount: Int = 0,
    val provider: String,
    val sourceLang: String,
    val targetLang: String,
    val sourceHash: String,
    val translatedText: String,
    val createdAt: Long = 0L,
    val expiresAt: Long = 0L,
)

@Entity(
    tableName = "translation_final_cache",
    indices = [
        Index(value = ["cacheKey"], unique = true),
        Index(value = ["bookId", "chapterId"]),
    ],
)
data class TranslationFinalCacheEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cacheKey: String,
    val bookId: Long? = null,
    val chapterId: Long? = null,
    val unitKey: String = "",
    val provider: String,
    val sourceLang: String,
    val targetLang: String,
    val sourceHash: String,
    val translatedText: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "chapter_updates",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["bookId", "chapterExternalId"], unique = true),
        Index(value = ["discoveredAt"]),
        Index(value = ["isSeen"]),
    ],
)
data class ChapterUpdateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val chapterExternalId: String,
    val chapterTitle: String,
    val chapterNumber: Double? = null,
    val discoveredAt: Long = 0L,
    val isSeen: Boolean = false,
)
