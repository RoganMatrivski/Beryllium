package id.my.rgmtrv.beryllium.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private fun progress(key: String, p: Double) = ReadingProgressEntity(key, "{}", 1, totalProgression = p)

    @Test
    fun copiesOfABookShareProgress() = runBlocking {
        val dao = db.bookDao()
        dao.upsertMetadata(remote("Cloud", "1").copy(identity = "urn:isbn:1"))
        dao.upsertMetadata(remote("Folder", "1").copy(id = "folder:2:x", profileId = 2, identity = "urn:isbn:1"))
        db.readingProgressDao().save(progress("urn:isbn:1", 0.4))
        assertEquals(listOf(0.4, 0.4), dao.libraryBooks().first().map { it.progress })
    }

    @Test
    fun adoptIdentityMovesProgressFromTheRowKey() = runBlocking {
        val dao = db.bookDao()
        dao.upsertMetadata(remote("A", "1")) // pre-M6 row: no identity, progress under the row id
        db.readingProgressDao().save(progress("remote:1:a.epub", 0.3))

        dao.adoptIdentity("remote:1:a.epub", "urn:isbn:1")

        assertEquals("urn:isbn:1", dao.getBook("remote:1:a.epub")!!.identity)
        assertEquals(0.3, db.readingProgressDao().get("urn:isbn:1")!!.totalProgression)
        assertNull(db.readingProgressDao().get("remote:1:a.epub"))
    }

    @Test
    fun adoptIdentityKeepsExistingIdentityProgress() = runBlocking {
        val dao = db.bookDao()
        dao.upsertMetadata(remote("A", "1"))
        db.readingProgressDao().save(progress("remote:1:a.epub", 0.3))
        db.readingProgressDao().save(progress("urn:isbn:1", 0.8)) // read further in another copy

        dao.adoptIdentity("remote:1:a.epub", "urn:isbn:1")

        assertEquals(0.8, db.readingProgressDao().get("urn:isbn:1")!!.totalProgression)
        assertEquals(0.8, dao.libraryBooks().first().single().progress)
    }

    private fun note(progression: Double, kind: AnnotationKind = AnnotationKind.HIGHLIGHT) = AnnotationEntity(
        bookIdentity = "urn:isbn:1", kind = kind, locatorJson = "{}", text = "t", progression = progression,
        createdAt = 1, updatedAt = 1
    )

    @Test
    fun annotationsInReadingOrderAndEditable() = runBlocking {
        val dao = db.annotationDao()
        val late = dao.insert(note(0.9))
        dao.insert(note(0.1, AnnotationKind.BOOKMARK))
        assertEquals(listOf(0.1, 0.9), dao.forBook("urn:isbn:1").first().map { it.progression })

        val row = dao.forBook("urn:isbn:1").first().last()
        dao.update(row.copy(note = "hi", color = "green"))
        assertEquals("hi", dao.forBook("urn:isbn:1").first().last().note)

        dao.delete(late, at = 5)
        assertEquals(1, dao.forBook("urn:isbn:1").first().size)
        // A tombstone, kept for sync.
        assertEquals(5L, dao.all().single { it.id == late }.deletedAt)
    }

    @Test
    fun annotationsOutliveTheBookRow() = runBlocking {
        db.bookDao().upsertMetadata(remote("A", "1").copy(identity = "urn:isbn:1"))
        db.annotationDao().insert(note(0.5))
        db.bookDao().deleteProfileBooks(1)
        assertEquals(1, db.annotationDao().forBook("urn:isbn:1").first().size)
    }
}
