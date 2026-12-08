package id.my.rgmtrv.beryllium.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import id.my.rgmtrv.beryllium.data.AnnotationEntity
import id.my.rgmtrv.beryllium.data.AnnotationKind
import id.my.rgmtrv.beryllium.data.AppDatabase
import id.my.rgmtrv.beryllium.data.BookCategoryEntity
import id.my.rgmtrv.beryllium.data.BookEntity
import id.my.rgmtrv.beryllium.data.BookSource
import id.my.rgmtrv.beryllium.data.CategoryEntity
import id.my.rgmtrv.beryllium.data.ReadingProgressEntity
import id.my.rgmtrv.beryllium.reader.ReaderPreferencesStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Device A exports, device B (a fresh database with the same book under another row id) applies. */
@RunWith(AndroidJUnit4::class)
class ReadingSyncTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private lateinit var a: AppDatabase
    private lateinit var b: AppDatabase

    @Before
    fun setUp() {
        a = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        b = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() { a.close(); b.close() }

    private fun book(id: String) = BookEntity(
        id = id, source = BookSource.Local("content://x/$id"), title = "86", author = null, coverImagePath = null,
        dateAdded = 1, lastOpened = null, identity = "urn:86"
    )

    @Test
    fun exportThenApplyReproducesDataByIdentity() = runBlocking {
        a.bookDao().upsertMetadata(book("folder:1:86"))
        a.readingProgressDao().save(ReadingProgressEntity("urn:86", "{\"p\":1}", 10, 0.3))
        val kept = a.annotationDao().insert(
            AnnotationEntity(bookIdentity = "urn:86", kind = AnnotationKind.HIGHLIGHT, locatorJson = "{}", text = "Legion", note = "n", createdAt = 1, updatedAt = 2)
        )
        val gone = a.annotationDao().insert(
            AnnotationEntity(bookIdentity = "urn:86", kind = AnnotationKind.BOOKMARK, locatorJson = "{}", createdAt = 1, updatedAt = 2)
        )
        a.annotationDao().delete(gone, at = 3)
        val cat = a.categoryDao().insert(CategoryEntity(name = "Mecha"))
        a.categoryDao().link(listOf(BookCategoryEntity("folder:1:86", cat)))
        a.bookDao().setFinished(listOf("folder:1:86"), 50, now = 60)

        val prefs = ReaderPreferencesStore(context)
        val doc = SyncDoc.decode(ReadingSync(a, prefs).export().encode()) // through JSON, like the bucket

        b.bookDao().upsertMetadata(book("remote:2:86.epub"))
        val syncB = ReadingSync(b, prefs)
        syncB.apply(doc, syncB.export().copy(settings = doc.settings)) // settings: same store, leave alone

        assertEquals(0.3, b.readingProgressDao().get("urn:86")!!.totalProgression)
        val visible = b.annotationDao().forBook("urn:86").first()
        assertEquals(listOf("Legion"), visible.map { it.text })
        assertEquals(a.annotationDao().all().single { it.id == kept }.uid, visible.single().uid)
        assertEquals(3L, b.annotationDao().all().single { it.kind == AnnotationKind.BOOKMARK }.deletedAt)
        val row = b.bookDao().getBook("remote:2:86.epub")!!
        assertEquals(50L, row.finishedAt)
        assertEquals(60L, row.userUpdatedAt)
        assertEquals(listOf("Mecha"), b.categoryDao().namesByIdentity().map { it.name })

        // Applying again changes nothing: B's copies now match.
        val again = syncB.export()
        assertEquals(merge(doc, again).copy(settings = null), again.copy(settings = null))
    }
}
