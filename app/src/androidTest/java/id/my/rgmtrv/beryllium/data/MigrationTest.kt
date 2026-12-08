package id.my.rgmtrv.beryllium.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun v3ToV4GivesLocalBooksTheirIdAsIdentity() {
        helper.createDatabase(DB, 3).use { db ->
            db.execSQL(
                "INSERT INTO books (id, source, title, dateAdded, profileId) VALUES " +
                    "('urn:isbn:1', '{}', 'Local', 1, NULL), ('remote:1:a.epub', '{}', 'Remote', 1, 1)"
            )
        }
        helper.runMigrationsAndValidate(DB, 4, true, AppDatabase.MIGRATION_3_4).use { db ->
            db.query("SELECT id, identity FROM books ORDER BY id").use { c ->
                c.moveToNext(); assertEquals("remote:1:a.epub", c.getString(0)); assertNull(c.getString(1))
                c.moveToNext(); assertEquals("urn:isbn:1", c.getString(0)); assertEquals("urn:isbn:1", c.getString(1))
            }
        }
    }

    @Test
    fun v4ToV5ReplacesBookmarksWithAnnotations() {
        helper.createDatabase(DB, 4).close()
        helper.runMigrationsAndValidate(DB, 5, true, AppDatabase.MIGRATION_4_5).use { db ->
            db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name IN ('bookmarks', 'annotations')").use { c ->
                assertEquals(1, c.count)
                c.moveToFirst()
                assertEquals("annotations", c.getString(0))
            }
        }
    }

    @Test
    fun v5ToV6GivesAnnotationsUidsAndBooksAClock() {
        helper.createDatabase(DB, 5).use { db ->
            db.execSQL("INSERT INTO books (id, source, title, dateAdded) VALUES ('a', 'local:x', 'A', 1)")
            repeat(2) {
                db.execSQL(
                    "INSERT INTO annotations (bookIdentity, kind, locatorJson, createdAt, updatedAt) " +
                        "VALUES ('urn:1', 'HIGHLIGHT', '{}', 1, 1)"
                )
            }
        }
        helper.runMigrationsAndValidate(DB, 6, true, AppDatabase.MIGRATION_5_6).use { db ->
            db.query("SELECT COUNT(DISTINCT uid), COUNT(*), COUNT(deletedAt) FROM annotations").use { c ->
                c.moveToFirst()
                assertEquals(2, c.getInt(0)); assertEquals(2, c.getInt(1)); assertEquals(0, c.getInt(2))
            }
            db.query("SELECT userUpdatedAt FROM books").use { c -> c.moveToFirst(); assertEquals(0L, c.getLong(0)) }
        }
    }

    private companion object {
        const val DB = "migration-test"
    }
}
