package id.my.rgmtrv.beryllium.library

import id.my.rgmtrv.beryllium.data.BookEntity
import id.my.rgmtrv.beryllium.data.BookSource
import id.my.rgmtrv.beryllium.data.LibraryBook
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryQueryTest {

    private fun book(
        id: String, title: String, author: String? = null, profileId: Long? = null,
        added: Long = 0, opened: Long? = null, finished: Long? = null, progress: Double? = null
    ) = LibraryBook(
        BookEntity(id, BookSource.Local(id), title, author, null, added, opened, profileId, null, finished),
        progress
    )

    private val books = listOf(
        book("a", "Arifureta 1", "Shirakome", profileId = 1, added = 3, opened = 10, progress = 0.4),
        book("b", "86 Vol 1", "Asato", profileId = 1, added = 1),
        book("c", "Bookworm", null, added = 2, opened = 20, progress = 1.0, finished = 5),
        book("d", "arifureta 2", "Shirakome", profileId = 2, added = 4)
    )

    private fun ids(q: LibraryQuery, cats: Map<String, Set<Long>> = emptyMap()) = applyQuery(books, cats, q).map { it.book.id }

    @Test
    fun searchMatchesTitleOrAuthorIgnoringCase() {
        assertEquals(setOf("a", "d"), ids(LibraryQuery(search = "ARIFURETA")).toSet())
        assertEquals(listOf("b"), ids(LibraryQuery(search = "asato")))
    }

    @Test
    fun folderOfReadsParentDirectory() {
        assertEquals("Arifureta", folderOf("remote:1:lightnovels/Arifureta/v1.epub"))
        assertEquals("86", folderOf("folder:2:primary:Books/lightnovels/86/v1.epub"))
        assertEquals(null, folderOf("remote:1:loose.epub"))
        assertEquals(null, folderOf("urn:isbn:123")) // imported
        val grouped = groupByFolder(listOf(
            book("remote:1:x.epub", "Loose"), book("remote:1:ln/b/1.epub", "B1"),
            book("remote:1:ln/A/1.epub", "A1"), book("remote:1:ln/b/2.epub", "B2")
        )).map { (f, bs) -> f to bs.map { it.book.title } }
        assertEquals(listOf("A" to listOf("A1"), "b" to listOf("B1", "B2"), null to listOf("Loose")), grouped)
    }

    @Test
    fun sorts() {
        assertEquals(listOf("c", "a", "b", "d"), ids(LibraryQuery(sort = SortBy.RECENT)))
        assertEquals(listOf("b", "a", "d", "c"), ids(LibraryQuery(sort = SortBy.TITLE)))
        assertEquals(listOf("b", "a", "d", "c"), ids(LibraryQuery(sort = SortBy.AUTHOR))) // no author last
        assertEquals(listOf("d", "a", "c", "b"), ids(LibraryQuery(sort = SortBy.ADDED)))
    }

    @Test
    fun sourceStatusAndCategoryFilters() {
        assertEquals(listOf("c"), ids(LibraryQuery(source = SourceFilter.Local)))
        assertEquals(setOf("a", "b"), ids(LibraryQuery(source = SourceFilter.Profile(1))).toSet())
        assertEquals(listOf("a"), ids(LibraryQuery(status = StatusFilter.READING)))
        assertEquals(setOf("b", "d"), ids(LibraryQuery(status = StatusFilter.UNREAD)).toSet())
        assertEquals(listOf("c"), ids(LibraryQuery(status = StatusFilter.FINISHED)))
        assertEquals(listOf("d"), ids(LibraryQuery(categoryId = 7), mapOf("d" to setOf(7L))))
    }

    @Test
    fun continueReadingSkipsFinishedAndUnstarted() {
        assertEquals(listOf("a"), continueReading(books).map { it.book.id })
    }
}
