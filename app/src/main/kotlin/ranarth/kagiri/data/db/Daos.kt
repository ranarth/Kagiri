package ranarth.kagiri.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BookEntity?

    @Query("SELECT * FROM books WHERE sourceId = :sourceId AND externalId = :externalId LIMIT 1")
    suspend fun getBySourceKey(sourceId: String, externalId: String): BookEntity?

    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE sourceId = 'local'")
    suspend fun getLocalBooks(): List<BookEntity>

    @Upsert
    suspend fun upsert(book: BookEntity): Long

    @Update
    suspend fun update(book: BookEntity)

    @Delete
    suspend fun delete(book: BookEntity)
}

@Dao
interface ChapterDao {
    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY chapterNumber DESC, id DESC")
    fun observeByBook(bookId: Long): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters ORDER BY bookId ASC, chapterNumber ASC, id ASC")
    fun observeAll(): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY chapterNumber ASC, id ASC")
    suspend fun getByBookId(bookId: Long): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ChapterEntity?

    @Upsert
    suspend fun upsertAll(chapters: List<ChapterEntity>)

    @Update
    suspend fun update(chapter: ChapterEntity)

    @Query(
        "UPDATE chapters SET isRead = :isRead, " +
            "isReadManually = CASE WHEN :isRead = 0 THEN 0 " +
            "WHEN isReadManually = 1 THEN 1 ELSE :isReadManually END, " +
            "lastPageRead = CASE WHEN :isRead THEN " +
            "CASE WHEN totalPages > 0 THEN totalPages ELSE lastPageRead END " +
            "ELSE 0 END, updatedAt = :updatedAt WHERE id = :chapterId",
    )
    suspend fun markRead(
        chapterId: Long,
        isRead: Boolean,
        isReadManually: Boolean,
        updatedAt: Long,
    )

    @Query(
        "UPDATE chapters SET isRead = :isRead, " +
            "isReadManually = CASE WHEN :isRead THEN 1 ELSE 0 END, " +
            "lastPageRead = CASE WHEN :isRead THEN " +
            "CASE WHEN totalPages > 0 THEN totalPages ELSE lastPageRead END " +
            "ELSE 0 END, updatedAt = :updatedAt WHERE bookId IN (:bookIds)",
    )
    suspend fun markBooksRead(bookIds: List<Long>, isRead: Boolean, updatedAt: Long)

    @Query(
        "UPDATE chapters SET lastPageRead = :lastPageRead, totalPages = :totalPages, " +
            "isRead = :isRead, isReadManually = :isReadManually, " +
            "updatedAt = :updatedAt WHERE id = :chapterId",
    )
    suspend fun updateReadingProgress(
        chapterId: Long,
        lastPageRead: Int,
        totalPages: Int,
        isRead: Boolean,
        isReadManually: Boolean,
        updatedAt: Long,
    )

    @Query("UPDATE chapters SET isDownloaded = :isDownloaded, updatedAt = :updatedAt WHERE id = :chapterId")
    suspend fun markDownloaded(chapterId: Long, isDownloaded: Boolean, updatedAt: Long)

    @Query(
        "UPDATE chapters SET isDownloaded = 0, updatedAt = :updatedAt " +
            "WHERE bookId IN (SELECT id FROM books WHERE mediaType = 'MANGA')",
    )
    suspend fun markMangaChaptersNotDownloaded(updatedAt: Long)

    @Delete
    suspend fun delete(chapter: ChapterEntity)
}

@Dao
interface LibraryDao {
    @Query("SELECT * FROM library_entries ORDER BY lastOpenedAt DESC, addedAt DESC")
    fun observeAll(): Flow<List<LibraryEntryEntity>>

    @Query("SELECT * FROM library_entries WHERE bookId = :bookId LIMIT 1")
    suspend fun getByBookId(bookId: Long): LibraryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: LibraryEntryEntity)

    @Query("UPDATE library_entries SET category = :category WHERE bookId IN (:bookIds)")
    suspend fun moveToShelf(bookIds: List<Long>, category: String)

    @Query("SELECT DISTINCT category FROM library_entries ORDER BY category ASC")
    fun observeShelves(): Flow<List<String>>

    @Query("DELETE FROM library_entries WHERE bookId = :bookId")
    suspend fun remove(bookId: Long)
}

@Dao
interface DownloadQueueDao {
    @Query("SELECT * FROM download_queue ORDER BY createdAt ASC")
    fun observeQueue(): Flow<List<DownloadQueueEntity>>

    @Query("SELECT * FROM download_queue WHERE status = :status ORDER BY createdAt ASC")
    suspend fun getByStatus(status: String): List<DownloadQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: DownloadQueueEntity): Long

    @Query("UPDATE download_queue SET status = :status, progress = :progress, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(
        id: Long,
        status: String,
        progress: Int,
        errorMessage: String?,
        updatedAt: Long,
    )

    @Query("DELETE FROM download_queue WHERE id = :id")
    suspend fun remove(id: Long)

    @Query("DELETE FROM download_queue WHERE status = :status")
    suspend fun clearByStatus(status: String)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY lastReadAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history ORDER BY lastReadAt DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: HistoryEntity): Long

    @Query("SELECT * FROM history WHERE bookId = :bookId ORDER BY lastReadAt DESC")
    suspend fun getByBook(bookId: Long): List<HistoryEntity>

    @Query("SELECT * FROM history WHERE chapterId = :chapterId LIMIT 1")
    suspend fun getByChapter(chapterId: Long): HistoryEntity?

    @Query("DELETE FROM history WHERE chapterId = :chapterId")
    suspend fun deleteByChapter(chapterId: Long)

    @Query("DELETE FROM history WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM history")
    suspend fun clearAll()
}

@Dao
interface GlossaryDao {
    @Query("SELECT * FROM glossary_entries WHERE bookId IS NULL ORDER BY sourceTerm ASC")
    fun observeGlobal(): Flow<List<GlossaryEntryEntity>>

    @Query("SELECT * FROM glossary_entries ORDER BY sourceTerm ASC")
    fun observeAll(): Flow<List<GlossaryEntryEntity>>

    @Query("SELECT * FROM glossary_entries WHERE bookId = :bookId ORDER BY sourceTerm ASC")
    fun observeForBook(bookId: Long): Flow<List<GlossaryEntryEntity>>

    @Query("SELECT * FROM glossary_entries WHERE bookId IS NULL OR bookId = :bookId ORDER BY sourceTerm ASC")
    suspend fun getEffectiveForBook(bookId: Long): List<GlossaryEntryEntity>

    @Query("SELECT COUNT(*) FROM glossary_entries WHERE bookId IS NULL")
    fun observeGlobalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM glossary_entries WHERE bookId = :bookId")
    fun observeBookCount(bookId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: GlossaryEntryEntity): Long

    @Delete
    suspend fun delete(entry: GlossaryEntryEntity)
}

@Dao
interface BookReadingStatsDao {
    @Query("SELECT * FROM book_reading_stats")
    fun observeAll(): Flow<List<BookReadingStatsEntity>>

    @Query("SELECT * FROM book_reading_stats WHERE bookId = :bookId LIMIT 1")
    suspend fun get(bookId: Long): BookReadingStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: BookReadingStatsEntity)

    @Query("DELETE FROM book_reading_stats WHERE bookId = :bookId")
    suspend fun delete(bookId: Long)
}

@Dao
interface TrackerLinkDao {
    @Query("SELECT * FROM tracker_links ORDER BY bookId ASC, tracker ASC")
    fun observeAll(): Flow<List<TrackerLinkEntity>>

    @Query("SELECT * FROM tracker_links WHERE bookId = :bookId ORDER BY tracker ASC")
    suspend fun getForBook(bookId: Long): List<TrackerLinkEntity>

    @Query(
        "SELECT * FROM tracker_links WHERE bookId = :bookId AND tracker = :tracker LIMIT 1",
    )
    suspend fun get(bookId: Long, tracker: String): TrackerLinkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(link: TrackerLinkEntity)

    @Query("DELETE FROM tracker_links WHERE bookId = :bookId AND tracker = :tracker")
    suspend fun delete(bookId: Long, tracker: String)
}

@Dao
interface ReadingActivityDao {
    @Query("SELECT * FROM reading_activity ORDER BY dayEpochDay ASC")
    fun observeAll(): Flow<List<ReadingActivityEntity>>

    @Query("SELECT * FROM reading_activity WHERE dayEpochDay = :dayEpochDay LIMIT 1")
    suspend fun get(dayEpochDay: Long): ReadingActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ReadingActivityEntity)
}
