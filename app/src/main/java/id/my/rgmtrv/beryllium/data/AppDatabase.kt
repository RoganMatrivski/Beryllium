package id.my.rgmtrv.beryllium.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * The single Room database: lists every table and hands out one DAO per table.
 * Create it once via getInstance() and share it.
 */
@Database(
    entities = [BookEntity::class, BookmarkEntity::class, ReadingProgressEntity::class, StorageProfileEntity::class],
    version = 2,
    exportSchema = false // flip to true (and set a schema dir) once you write migrations
)
@TypeConverters(BookSourceConverter::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun bookDao(): BookDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun readingProgressDao(): ReadingProgressDao
    abstract fun storageProfileDao(): StorageProfileDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "beryllium.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build().also { instance = it }
            }
        }
    }
}
