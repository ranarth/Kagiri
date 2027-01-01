package ranarth.kagiri.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookEntity::class,
        ChapterEntity::class,
        LibraryEntryEntity::class,
        DownloadQueueEntity::class,
        HistoryEntity::class,
        GlossaryEntryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class KagiriDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun chapterDao(): ChapterDao
    abstract fun libraryDao(): LibraryDao
    abstract fun downloadQueueDao(): DownloadQueueDao
    abstract fun historyDao(): HistoryDao
    abstract fun glossaryDao(): GlossaryDao

    companion object {
        const val DATABASE_NAME = "kagiri.db"

        fun create(context: Context): KagiriDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                KagiriDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
