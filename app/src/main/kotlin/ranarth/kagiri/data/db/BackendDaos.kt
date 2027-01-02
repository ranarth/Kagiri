package ranarth.kagiri.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TranslationLogDao {
    @Query("SELECT * FROM translation_logs ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<TranslationLogEntity>>

    @Query("SELECT * FROM translation_logs ORDER BY createdAt DESC, id DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 200): List<TranslationLogEntity>

    @Query("SELECT COUNT(*) FROM translation_logs")
    fun observeCount(): Flow<Int>

    @Insert
    suspend fun insert(entry: TranslationLogEntity): Long

    @Query("DELETE FROM translation_logs WHERE createdAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long): Int

    @Query(
        "DELETE FROM translation_logs WHERE id NOT IN " +
            "(SELECT id FROM translation_logs ORDER BY createdAt DESC, id DESC LIMIT :keep)",
    )
    suspend fun trimToLatest(keep: Int): Int

    @Query("DELETE FROM translation_logs")
    suspend fun clearAll()
}

@Dao
interface TranslationCacheDao {
    @Query("SELECT * FROM translation_partial_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getPartial(cacheKey: String): TranslationPartialCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPartial(entry: TranslationPartialCacheEntity): Long

    @Query(
        "SELECT * FROM translation_partial_cache " +
            "WHERE bookId IS :bookId AND chapterId IS :chapterId AND unitKey = :unitKey " +
            "ORDER BY chunkIndex ASC",
    )
    suspend fun getPartialsForUnit(
        bookId: Long?,
        chapterId: Long?,
        unitKey: String,
    ): List<TranslationPartialCacheEntity>

    @Query("DELETE FROM translation_partial_cache WHERE expiresAt <= :now")
    suspend fun deleteExpiredPartials(now: Long): Int

    @Query("DELETE FROM translation_partial_cache WHERE cacheKey = :cacheKey")
    suspend fun deletePartial(cacheKey: String)

    @Query(
        "DELETE FROM translation_partial_cache " +
            "WHERE bookId IS :bookId AND chapterId IS :chapterId AND unitKey = :unitKey",
    )
    suspend fun deletePartialsForUnit(bookId: Long?, chapterId: Long?, unitKey: String): Int

    @Query(
        "DELETE FROM translation_partial_cache " +
            "WHERE bookId = :bookId AND chapterId IN (:chapterIds)",
    )
    suspend fun deletePartialsForChapters(bookId: Long, chapterIds: List<Long>): Int

    @Query("DELETE FROM translation_partial_cache")
    suspend fun clearAllPartials(): Int

    @Query("SELECT COUNT(*) FROM translation_partial_cache")
    fun observePartialCount(): Flow<Int>

    @Query("SELECT * FROM translation_final_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getFinal(cacheKey: String): TranslationFinalCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFinal(entry: TranslationFinalCacheEntity): Long

    @Query("DELETE FROM translation_final_cache WHERE cacheKey = :cacheKey")
    suspend fun deleteFinal(cacheKey: String): Int

    @Query(
        "DELETE FROM translation_final_cache " +
            "WHERE bookId IS :bookId AND chapterId IS :chapterId AND unitKey = :unitKey",
    )
    suspend fun deleteFinalsForUnit(bookId: Long?, chapterId: Long?, unitKey: String): Int

    @Query("DELETE FROM translation_final_cache WHERE bookId = :bookId")
    suspend fun deleteFinalsForBook(bookId: Long): Int

    @Query(
        "DELETE FROM translation_final_cache " +
            "WHERE bookId = :bookId AND chapterId IN (:chapterIds)",
    )
    suspend fun deleteFinalsForChapters(bookId: Long, chapterIds: List<Long>): Int

    @Query("DELETE FROM translation_final_cache")
    suspend fun clearAllFinals(): Int

    @Query("SELECT * FROM translation_final_cache WHERE bookId = :bookId")
    suspend fun getFinalsForBook(bookId: Long): List<TranslationFinalCacheEntity>

    @Query("SELECT * FROM translation_partial_cache WHERE bookId = :bookId")
    suspend fun getPartialsForBook(bookId: Long): List<TranslationPartialCacheEntity>

    @Query("SELECT COUNT(*) FROM translation_final_cache")
    fun observeFinalCount(): Flow<Int>

    @Query(
        "SELECT DISTINCT chapterId FROM translation_final_cache " +
            "WHERE chapterId IS NOT NULL",
    )
    fun observeFinalChapterIds(): Flow<List<Long>>

    @Query(
        "SELECT COALESCE(SUM(LENGTH(CAST(translatedText AS BLOB))), 0) " +
            "FROM translation_final_cache " +
            "WHERE bookId IN (SELECT id FROM books WHERE mediaType = 'MANGA')",
    )
    suspend fun mangaFinalTextBytes(): Long

    @Query(
        "SELECT COALESCE(SUM(LENGTH(CAST(translatedText AS BLOB))), 0) " +
            "FROM translation_partial_cache " +
            "WHERE bookId IN (SELECT id FROM books WHERE mediaType = 'MANGA')",
    )
    suspend fun mangaPartialTextBytes(): Long

    @Query(
        "DELETE FROM translation_final_cache " +
            "WHERE bookId IN (SELECT id FROM books WHERE mediaType = 'MANGA')",
    )
    suspend fun deleteMangaFinals(): Int

    @Query(
        "DELETE FROM translation_partial_cache " +
            "WHERE bookId IN (SELECT id FROM books WHERE mediaType = 'MANGA')",
    )
    suspend fun deleteMangaPartials(): Int

    @Query(
        "SELECT COALESCE(SUM(LENGTH(CAST(translatedText AS BLOB))), 0) " +
            "FROM translation_final_cache WHERE bookId = :bookId",
    )
    suspend fun finalTextBytesForBook(bookId: Long): Long

    @Query(
        "SELECT COALESCE(SUM(LENGTH(CAST(translatedText AS BLOB))), 0) " +
            "FROM translation_partial_cache WHERE bookId = :bookId",
    )
    suspend fun partialTextBytesForBook(bookId: Long): Long

    @Query("DELETE FROM translation_partial_cache WHERE bookId = :bookId")
    suspend fun deletePartialsForBook(bookId: Long): Int
}

@Dao
interface DownloadControlDao {
    @Query("SELECT * FROM download_queue WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadQueueEntity?

    @Query("SELECT * FROM download_queue WHERE chapterId = :chapterId LIMIT 1")
    suspend fun getByChapterId(chapterId: Long): DownloadQueueEntity?

    @Query(
        "UPDATE download_queue SET status = :status, progress = :progress, " +
            "errorMessage = :errorMessage, retryCount = :retryCount, updatedAt = :updatedAt " +
            "WHERE id = :id",
    )
    suspend fun updateState(
        id: Long,
        status: String,
        progress: Int,
        errorMessage: String?,
        retryCount: Int,
        updatedAt: Long,
    )

    @Query(
        "UPDATE download_queue SET progress = :progress, updatedAt = :updatedAt " +
            "WHERE id = :id AND status = 'DOWNLOADING'",
    )
    suspend fun updateProgressIfDownloading(id: Long, progress: Int, updatedAt: Long): Int

    @Query("UPDATE download_queue SET status = :toStatus, updatedAt = :updatedAt WHERE status IN (:fromStatuses)")
    suspend fun transitionAll(fromStatuses: List<String>, toStatus: String, updatedAt: Long): Int

    @Query("DELETE FROM download_queue WHERE status = :status")
    suspend fun clearByStatus(status: String): Int

    @Query("DELETE FROM download_queue WHERE chapterId IN (:chapterIds)")
    suspend fun deleteByChapterIds(chapterIds: List<Long>): Int
}

@Dao
interface ChapterUpdateDao {
    @Query("SELECT * FROM chapter_updates ORDER BY discoveredAt DESC, id DESC")
    fun observeAll(): Flow<List<ChapterUpdateEntity>>

    @Query("SELECT * FROM chapter_updates WHERE isSeen = 0 ORDER BY discoveredAt DESC, id DESC")
    fun observeUnseen(): Flow<List<ChapterUpdateEntity>>

    @Query("SELECT COUNT(*) FROM chapter_updates WHERE isSeen = 0")
    fun observeUnseenCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entry: ChapterUpdateEntity): Long

    @Query("UPDATE chapter_updates SET isSeen = 1 WHERE id = :id")
    suspend fun markSeen(id: Long)

    @Query("UPDATE chapter_updates SET isSeen = 1")
    suspend fun markAllSeen()

    @Query("SELECT * FROM chapter_updates WHERE bookId = :bookId")
    suspend fun getByBook(bookId: Long): List<ChapterUpdateEntity>

    @Query("DELETE FROM chapter_updates WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM chapter_updates WHERE discoveredAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long): Int
}
