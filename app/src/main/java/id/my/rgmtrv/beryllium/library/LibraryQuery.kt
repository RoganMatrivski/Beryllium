package id.my.rgmtrv.beryllium.library

import id.my.rgmtrv.beryllium.data.LibraryBook

enum class SortBy(val label: String) { RECENT("Recent"), TITLE("Title"), AUTHOR("Author"), ADDED("Added") }

enum class StatusFilter(val label: String) { ALL("All"), READING("Reading"), UNREAD("Unread"), FINISHED("Finished") }

sealed interface SourceFilter {
    data object All : SourceFilter
    data object Local : SourceFilter
    data class Profile(val id: Long) : SourceFilter
}

data class LibraryQuery(
    val search: String = "",
    val sort: SortBy = SortBy.RECENT,
    val source: SourceFilter = SourceFilter.All,
    val status: StatusFilter = StatusFilter.ALL,
    val categoryId: Long? = null,
    val listView: Boolean = false,
    /** A series (folder name, see [folderOf]) picked in the sidebar, or null for all books. */
    val folder: String? = null
)

/**
 * The folder a book file sits in ("lightnovels/Series/v1.epub" -> "Series"), or null for
 * imported books and files at the storage root.
 * shortcut: folder books read the path from the SAF document id, which only local storage
 * ("primary:a/b.epub") spells out; other providers' opaque ids group under null.
 */
fun folderOf(bookId: String): String? {
    val parts = bookId.split(':', limit = 3)
    if (parts.size < 3) return null
    val path = when (parts[0]) {
        "remote" -> parts[2]
        "folder" -> parts[2].substringAfter(':')
        else -> return null
    }
    return path.substringBeforeLast('/', "").substringAfterLast('/').ifEmpty { null }
}

/** One sidebar row: a folder of books, with how far through it you are. */
data class SeriesEntry(val name: String, val count: Int, val started: Boolean, val finished: Boolean)

/** Every series (books grouped by [folderOf]), A-Z in natural order; same-named folders merge. */
fun seriesOf(books: List<LibraryBook>): List<SeriesEntry> =
    books.groupBy { folderOf(it.book.id) }
        .mapNotNull { (name, bs) ->
            name?.let { SeriesEntry(it, bs.size, bs.any { b -> b.started || b.finished }, bs.all { b -> b.finished }) }
        }
        .sortedWith(compareBy(naturalOrder) { it.name })

private val chunks = Regex("\\d+|\\D+")

/** Case-insensitive, with digit runs compared as numbers: "Vol 2" before "Vol 10". */
val naturalOrder: Comparator<String> = Comparator { a, b ->
    val x = chunks.findAll(a.lowercase()).map { it.value }.toList()
    val y = chunks.findAll(b.lowercase()).map { it.value }.toList()
    x.zip(y).firstNotNullOfOrNull { (p, q) ->
        val c = if (p[0].isDigit() && q[0].isDigit()) {
            val (m, n) = p.trimStart('0') to q.trimStart('0')
            m.length.compareTo(n.length).takeIf { it != 0 } ?: m.compareTo(n)
        } else p.compareTo(q)
        c.takeIf { it != 0 }
    } ?: x.size.compareTo(y.size)
}

private val LibraryBook.started get() = (progress ?: 0.0) > 0.0
private val LibraryBook.finished get() = book.finishedAt != null

/** [categories] maps book id to the category ids it's in. */
fun applyQuery(books: List<LibraryBook>, categories: Map<String, Set<Long>>, q: LibraryQuery): List<LibraryBook> {
    val search = q.search.trim()
    val byTitle = compareBy<LibraryBook, String>(naturalOrder) { it.book.title }
    return books
        .filter { b ->
            (search.isEmpty() || b.book.title.contains(search, ignoreCase = true) ||
                b.book.author?.contains(search, ignoreCase = true) == true) &&
                when (val s = q.source) {
                    SourceFilter.All -> true
                    SourceFilter.Local -> b.book.profileId == null
                    is SourceFilter.Profile -> b.book.profileId == s.id
                } &&
                when (q.status) {
                    StatusFilter.ALL -> true
                    StatusFilter.READING -> b.started && !b.finished
                    StatusFilter.UNREAD -> !b.started && !b.finished
                    StatusFilter.FINISHED -> b.finished
                } &&
                (q.categoryId == null || q.categoryId in categories[b.book.id].orEmpty()) &&
                (q.folder == null || folderOf(b.book.id) == q.folder)
        }
        .sortedWith(
            when (q.sort) {
                SortBy.RECENT -> compareByDescending<LibraryBook> { it.book.lastOpened ?: 0L }.then(byTitle)
                SortBy.TITLE -> byTitle
                SortBy.AUTHOR -> compareBy<LibraryBook> { it.book.author == null }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.book.author.orEmpty() }.then(byTitle)
                SortBy.ADDED -> compareByDescending<LibraryBook> { it.book.dateAdded }.then(byTitle)
            }
        )
}

/** Started, unfinished books, most recently opened first. */
fun continueReading(books: List<LibraryBook>, limit: Int = 10): List<LibraryBook> =
    books.filter { it.started && !it.finished && it.book.lastOpened != null }
        .sortedByDescending { it.book.lastOpened }
        .take(limit)
