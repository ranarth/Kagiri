package ranarth.kagiri.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BookEntity::class,
        ChapterEntity::class,
        LibraryEntryEntity::class,
        DownloadQueueEntity::class,
        HistoryEntity::class,
        GlossaryEntryEntity::class,
        ReadingActivityEntity::class,
        TranslationLogEntity::class,
        TranslationPartialCacheEntity::class,
        TranslationFinalCacheEntity::class,
        ChapterUpdateEntity::class,
        BookReadingStatsEntity::class,
        TrackerLinkEntity::class,
    ],
    version = 9,
    exportSchema = false,
)
abstract class KagiriDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun chapterDao(): ChapterDao
    abstract fun libraryDao(): LibraryDao
    abstract fun downloadQueueDao(): DownloadQueueDao
    abstract fun historyDao(): HistoryDao
    abstract fun glossaryDao(): GlossaryDao
    abstract fun readingActivityDao(): ReadingActivityDao
    abstract fun translationLogDao(): TranslationLogDao
    abstract fun translationCacheDao(): TranslationCacheDao
    abstract fun downloadControlDao(): DownloadControlDao
    abstract fun chapterUpdateDao(): ChapterUpdateDao
    abstract fun bookReadingStatsDao(): BookReadingStatsDao
    abstract fun trackerLinkDao(): TrackerLinkDao

    companion object {
        const val DATABASE_NAME = "kagiri.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reading_activity` " +
                        "(`dayEpochDay` INTEGER NOT NULL, `minutes` INTEGER NOT NULL, " +
                        "`chaptersRead` INTEGER NOT NULL, PRIMARY KEY(`dayEpochDay`))",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `glossary_entries` ADD COLUMN `caseSensitive` INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `download_queue` ADD COLUMN `retryCount` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE `download_queue` ADD COLUMN `lastAttemptAt` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `translation_logs` " +
                        "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `provider` TEXT NOT NULL, " +
                        "`sourceLang` TEXT NOT NULL, `targetLang` TEXT NOT NULL, `bookId` INTEGER, " +
                        "`chapterId` INTEGER, `sourcePreview` TEXT NOT NULL, " +
                        "`translatedPreview` TEXT NOT NULL, `sourceChars` INTEGER NOT NULL, " +
                        "`translatedChars` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL, " +
                        "`success` INTEGER NOT NULL, `fromCache` INTEGER NOT NULL, " +
                        "`errorMessage` TEXT, `createdAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_translation_logs_createdAt` " +
                        "ON `translation_logs` (`createdAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_translation_logs_bookId` " +
                        "ON `translation_logs` (`bookId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_translation_logs_success` " +
                        "ON `translation_logs` (`success`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `translation_partial_cache` " +
                        "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `cacheKey` TEXT NOT NULL, " +
                        "`bookId` INTEGER, `chapterId` INTEGER, `unitKey` TEXT NOT NULL, " +
                        "`chunkIndex` INTEGER NOT NULL, `chunkCount` INTEGER NOT NULL, " +
                        "`provider` TEXT NOT NULL, `sourceLang` TEXT NOT NULL, " +
                        "`targetLang` TEXT NOT NULL, `sourceHash` TEXT NOT NULL, " +
                        "`translatedText` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "`expiresAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_translation_partial_cache_cacheKey` " +
                        "ON `translation_partial_cache` (`cacheKey`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_translation_partial_cache_expiresAt` " +
                        "ON `translation_partial_cache` (`expiresAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_translation_partial_cache_bookId_chapterId` " +
                        "ON `translation_partial_cache` (`bookId`, `chapterId`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `translation_final_cache` " +
                        "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `cacheKey` TEXT NOT NULL, " +
                        "`bookId` INTEGER, `chapterId` INTEGER, `unitKey` TEXT NOT NULL, " +
                        "`provider` TEXT NOT NULL, `sourceLang` TEXT NOT NULL, " +
                        "`targetLang` TEXT NOT NULL, `sourceHash` TEXT NOT NULL, " +
                        "`translatedText` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_translation_final_cache_cacheKey` " +
                        "ON `translation_final_cache` (`cacheKey`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_translation_final_cache_bookId_chapterId` " +
                        "ON `translation_final_cache` (`bookId`, `chapterId`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `chapter_updates` " +
                        "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `bookId` INTEGER NOT NULL, " +
                        "`chapterExternalId` TEXT NOT NULL, `chapterTitle` TEXT NOT NULL, " +
                        "`chapterNumber` REAL, `discoveredAt` INTEGER NOT NULL, " +
                        "`isSeen` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_chapter_updates_bookId_chapterExternalId` " +
                        "ON `chapter_updates` (`bookId`, `chapterExternalId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_chapter_updates_discoveredAt` " +
                        "ON `chapter_updates` (`discoveredAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_chapter_updates_isSeen` " +
                        "ON `chapter_updates` (`isSeen`)",
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `books` ADD COLUMN `rating` REAL")
                db.execSQL("ALTER TABLE `books` ADD COLUMN `ratingCount` INTEGER")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chapters` ADD COLUMN `sizeBytes` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `book_reading_stats` " +
                        "(`bookId` INTEGER NOT NULL, `totalMinutes` INTEGER NOT NULL, " +
                        "`sessions` INTEGER NOT NULL, `lastReadAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`bookId`), " +
                        "FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tracker_links` " +
                        "(`bookId` INTEGER NOT NULL, `tracker` TEXT NOT NULL, " +
                        "`remoteId` INTEGER NOT NULL, `remoteTitle` TEXT NOT NULL, " +
                        "`status` TEXT, `score` REAL, `chaptersRead` INTEGER, " +
                        "`lastSyncedAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`bookId`, `tracker`), " +
                        "FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_tracker_links_bookId` " +
                        "ON `tracker_links` (`bookId`)",
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `tracker_links` ADD COLUMN `remoteIdText` " +
                        "TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL(
                    "UPDATE `tracker_links` SET `remoteIdText` = CAST(`remoteId` AS TEXT) " +
                        "WHERE `remoteId` <> 0",
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE `chapters` SET `isRead` = 1 " +
                        "WHERE `totalPages` > 0 AND `lastPageRead` >= `totalPages`",
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `chapters` ADD COLUMN `isReadManually` " +
                        "INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "UPDATE `chapters` SET `isRead` = 0 WHERE `isRead` = 1 AND (" +
                        "(`totalPages` > 0 AND `lastPageRead` < `totalPages`) OR " +
                        "(`totalPages` = 0 AND `lastPageRead` = 0 AND " +
                        "`id` IN (SELECT `chapterId` FROM `history`)))",
                )
            }
        }

        fun create(context: Context): KagiriDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                KagiriDatabase::class.java,
                DATABASE_NAME,
            ).addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
            ).build()
    }
}
