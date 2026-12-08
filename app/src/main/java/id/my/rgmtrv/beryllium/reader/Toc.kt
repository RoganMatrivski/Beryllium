package id.my.rgmtrv.beryllium.reader

/** One row of the contents drawer. [href] may carry a #fragment. */
data class TocEntry(val title: String, val href: String, val depth: Int)

/** Depth-first flattening of a tree, keeping each node's depth. */
fun <T> flattenTree(nodes: List<T>, children: (T) -> List<T>, depth: Int = 0): List<Pair<T, Int>> =
    nodes.flatMap { listOf(it to depth) + flattenTree(children(it), children, depth + 1) }

/**
 * The entry for the resource being read: the last one pointing into [currentHref]'s file,
 * so a chapter split into anchored sections highlights its latest heading. -1 if none.
 */
fun currentTocIndex(entries: List<TocEntry>, currentHref: String): Int {
    val file = currentHref.substringBefore('#')
    return entries.indexOfLast { it.href.substringBefore('#') == file }
}
