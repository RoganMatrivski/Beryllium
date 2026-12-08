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
    entities = [
        BookEntity::class, BookmarkEntity::class, ReadingProgressEntity::class, StorageProfileEntity::class,
        CategoryEntity::class, BookCategoryEntity::class
    ],
    version = 3,
    exportSchema = true // app/schemas; versions after 3 need real migrations
)
@TypeConverters(BookSourceConverter::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun bookDao(): BookDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun readingProgressDao(): ReadingProgressDao
    abstract fun storageProfileDao(): StorageProfileDao
    abstract fun categoryDao(): CategoryDao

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
                    .fallbackToDestructiveMigrationFrom(true, 1, 2) // pre-release schemas only
                    .build().also { instance = it }
            }
        }
    }
}
