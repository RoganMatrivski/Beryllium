package id.my.rgmtrv.beryllium.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The single Room database: lists every table and hands out one DAO per table.
 * Create it once via getInstance() and share it.
 */
@Database(
    entities = [
        BookEntity::class, AnnotationEntity::class, ReadingProgressEntity::class, StorageProfileEntity::class,
        CategoryEntity::class, BookCategoryEntity::class
    ],
    version = 6,
    exportSchema = true // app/schemas; versions after 3 need real migrations
)
@TypeConverters(BookSourceConverter::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun bookDao(): BookDao
    abstract fun annotationDao(): AnnotationDao
    abstract fun readingProgressDao(): ReadingProgressDao
    abstract fun storageProfileDao(): StorageProfileDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        /**
         * Sync bookkeeping: annotations get a device-independent uid and tombstones
         * (rebuilt, since SQLite can't add a NOT NULL column without a default);
         * books get userUpdatedAt for finished/category changes.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE `annotations_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`bookIdentity` TEXT NOT NULL, `kind` TEXT NOT NULL, `locatorJson` TEXT NOT NULL, `text` TEXT, " +
                        "`note` TEXT, `color` TEXT, `chapter` TEXT, `progression` REAL, `createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, `uid` TEXT NOT NULL, `deletedAt` INTEGER)"
                )
                db.execSQL(
                    "INSERT INTO annotations_new SELECT id, bookIdentity, kind, locatorJson, text, note, color, chapter, " +
                        "progression, createdAt, updatedAt, lower(hex(randomblob(16))), NULL FROM annotations"
                )
                db.execSQL("DROP TABLE annotations")
                db.execSQL("ALTER TABLE annotations_new RENAME TO annotations")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_annotations_bookIdentity` ON `annotations` (`bookIdentity`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_annotations_uid` ON `annotations` (`uid`)")
                db.execSQL("ALTER TABLE books ADD COLUMN userUpdatedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Replaces the never-used bookmarks table with annotations keyed by book identity. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS bookmarks")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `annotations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`bookIdentity` TEXT NOT NULL, `kind` TEXT NOT NULL, `locatorJson` TEXT NOT NULL, `text` TEXT, " +
                        "`note` TEXT, `color` TEXT, `chapter` TEXT, `progression` REAL, `createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_annotations_bookIdentity` ON `annotations` (`bookIdentity`)")
            }
        }

        /** Adds books.identity; Add-EPUB rows' ids already are their identity. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN identity TEXT")
                db.execSQL("UPDATE books SET identity = id WHERE profileId IS NULL")
            }
        }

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
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build().also { instance = it }
            }
        }
    }
}
