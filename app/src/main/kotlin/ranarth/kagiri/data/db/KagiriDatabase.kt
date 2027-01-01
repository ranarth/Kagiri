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
    ],
    version = 2,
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

        fun create(context: Context): KagiriDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                KagiriDatabase::class.java,
                DATABASE_NAME,
            ).addMigrations(MIGRATION_1_2).build()
    }
}
