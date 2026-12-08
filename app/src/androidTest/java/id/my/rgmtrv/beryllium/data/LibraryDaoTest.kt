package id.my.rgmtrv.beryllium.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryDaoTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    private fun remote(title: String, fp: String) = BookEntity(
        id = "remote:1:a.epub", source = BookSource.Remote(1, "a.epub"), title = title, author = null,
        coverImagePath = null, dateAdded = 100, lastOpened = null, profileId = 1, fingerprint = fp
    )

    @Test
    fun resyncKeepsUserFields() = runBlocking {
        val dao = db.bookDao()
        dao.upsertMetadata(remote("Old", "1"))
        dao.markOpened("remote:1:a.epub", 500)
        dao.setFinished(listOf("remote:1:a.epub"), 600)

        dao.upsertMetadata(remote("New", "2").copy(dateAdded = 999))

        val b = dao.getBook("remote:1:a.epub")!!
        assertEquals("New", b.title)
        assertEquals("2", b.fingerprint)
        assertEquals(100L, b.dateAdded)
        assertEquals(500L, b.lastOpened)
        assertEquals(600L, b.finishedAt)
    }

    @Test
    fun libraryBooksJoinsProgress() = runBlocking {
        db.bookDao().upsertMetadata(remote("A", "1"))
        db.readingProgressDao().save(ReadingProgressEntity("remote:1:a.epub", "{}", 1, totalProgression = 0.25))
        assertEquals(0.25, db.bookDao().libraryBooks().first().single().progress)
    }

    @Test
    fun categoryLinksFollowBooksAndCategories() = runBlocking {
        db.bookDao().upsertMetadata(remote("A", "1"))
        val cats = db.categoryDao()
        val id = cats.insert(CategoryEntity(name = "Isekai"))
        assertEquals(-1L, cats.insert(CategoryEntity(name = "Isekai")))

        cats.link(listOf(BookCategoryEntity("remote:1:a.epub", id)))
        assertEquals(1, cats.links().first().size)

        cats.unlink(id, listOf("remote:1:a.epub"))
        assertTrue(cats.links().first().isEmpty())

        cats.link(listOf(BookCategoryEntity("remote:1:a.epub", id)))
        db.bookDao().deleteProfileBooks(1)
        assertTrue(cats.links().first().isEmpty()) // cascades with the book
    }
}
