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
    val categoryId: Long? = null
)

private val LibraryBook.started get() = (progress ?: 0.0) > 0.0
private val LibraryBook.finished get() = book.finishedAt != null

/** [categories] maps book id to the category ids it's in. */
fun applyQuery(books: List<LibraryBook>, categories: Map<String, Set<Long>>, q: LibraryQuery): List<LibraryBook> {
    val search = q.search.trim()
    val byTitle = compareBy<LibraryBook, String>(String.CASE_INSENSITIVE_ORDER) { it.book.title }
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
                (q.categoryId == null || q.categoryId in categories[b.book.id].orEmpty())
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
