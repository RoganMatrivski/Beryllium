package id.my.rgmtrv.beryllium.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class TocTest {

    private data class Node(val name: String, val kids: List<Node> = emptyList())

    @Test
    fun flattensDepthFirstWithDepth() {
        val tree = listOf(
            Node("Part 1", listOf(Node("Ch 1"), Node("Ch 2", listOf(Node("Ch 2.1"))))),
            Node("Afterword")
        )
        val flat = flattenTree(tree, { it.kids }).map { (n, d) -> n.name to d }
        assertEquals(
            listOf("Part 1" to 0, "Ch 1" to 1, "Ch 2" to 1, "Ch 2.1" to 2, "Afterword" to 0),
            flat
        )
    }

    private val entries = listOf(
        TocEntry("Cover", "cover.xhtml", 0),
        TocEntry("Ch 1", "ch1.xhtml", 0),
        TocEntry("Ch 1 part 2", "ch1.xhtml#p2", 1),
        TocEntry("Ch 2", "ch2.xhtml", 0)
    )

    @Test
    fun currentIndexMatchesFileIgnoringFragment() {
        assertEquals(0, currentTocIndex(entries, "cover.xhtml"))
        assertEquals(3, currentTocIndex(entries, "ch2.xhtml#anything"))
    }

    @Test
    fun lastEntryOfAFileWins() {
        assertEquals(2, currentTocIndex(entries, "ch1.xhtml"))
    }

    @Test
    fun noMatchIsMinusOne() {
        assertEquals(-1, currentTocIndex(entries, "insert.xhtml"))
    }
}
