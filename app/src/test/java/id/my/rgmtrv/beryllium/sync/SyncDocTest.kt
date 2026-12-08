package id.my.rgmtrv.beryllium.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncDocTest {
    private fun p(loc: String, at: Long) = ProgressItem(loc, 0.5, at)
    private fun a(note: String?, at: Long, deleted: Long? = null) =
        AnnotationItem("urn:1", "HIGHLIGHT", "{}", "t", note, "yellow", null, 0.1, 1, at, deleted)

    @Test
    fun newerWinsEitherWayAndTiesGoToSecond() {
        val old = SyncDoc(progress = mapOf("b" to p("old", 1)))
        val new = SyncDoc(progress = mapOf("b" to p("new", 2)))
        assertEquals("new", merge(old, new).progress["b"]!!.locatorJson)
        assertEquals("new", merge(new, old).progress["b"]!!.locatorJson)
        val tie = SyncDoc(progress = mapOf("b" to p("tie", 2)))
        assertEquals("tie", merge(new, tie).progress["b"]!!.locatorJson)
    }

    @Test
    fun oneSidedItemsAreKept() {
        val m = merge(
            SyncDoc(books = mapOf("x" to BookItem(5, listOf("Isekai"), 1))),
            SyncDoc(books = mapOf("y" to BookItem(null, emptyList(), 1)))
        )
        assertEquals(setOf("x", "y"), m.books.keys)
    }

    @Test
    fun newerTombstoneBeatsOlderEditAndNewerEditBeatsOlderTombstone() {
        val edit = SyncDoc(annotations = mapOf("u" to a("edited", 2)))
        val gone = SyncDoc(annotations = mapOf("u" to a(null, 3, deleted = 3)))
        assertEquals(3L, merge(edit, gone).annotations["u"]!!.deletedAt)
        val reEdit = SyncDoc(annotations = mapOf("u" to a("again", 4)))
        assertEquals(null, merge(gone, reEdit).annotations["u"]!!.deletedAt)
    }

    @Test
    fun settingsNewerWinsAndNullSideIgnored() {
        val s1 = SyncDoc(settings = SettingsItem("one", 1))
        val s2 = SyncDoc(settings = SettingsItem("two", 2))
        assertEquals("two", merge(s2, s1).settings!!.json)
        assertEquals("one", merge(s1, SyncDoc()).settings!!.json)
    }

    @Test
    fun bumpedStampsEverythingAndRoundTrips() {
        val doc = SyncDoc(
            progress = mapOf("b" to p("x", 1)), annotations = mapOf("u" to a("n", 1)),
            books = mapOf("b" to BookItem(1, listOf("c"), 1)), settings = SettingsItem("{}", 1)
        )
        val b = doc.bumped(99)
        assertEquals(listOf(99L, 99L, 99L, 99L),
            listOf(b.progress["b"]!!.updatedAt, b.annotations["u"]!!.updatedAt, b.books["b"]!!.updatedAt, b.settings!!.updatedAt))
        assertEquals(doc, SyncDoc.decode(doc.encode()))
        assertEquals(SyncDoc(), SyncDoc.decode("""{"version":1,"future":true}"""))
    }
}
