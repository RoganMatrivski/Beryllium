package id.my.rgmtrv.beryllium.library

import id.my.rgmtrv.beryllium.sync.ReadingSyncScheduler
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import id.my.rgmtrv.beryllium.Library
import id.my.rgmtrv.beryllium.data.AppDatabase
import id.my.rgmtrv.beryllium.data.BookCategoryEntity
import id.my.rgmtrv.beryllium.data.BookSource
import id.my.rgmtrv.beryllium.data.CategoryEntity
import id.my.rgmtrv.beryllium.data.LibraryBook
import id.my.rgmtrv.beryllium.epub.PublicationRepository
import id.my.rgmtrv.beryllium.storage.BookDownload
import id.my.rgmtrv.beryllium.storage.LibrarySync
import id.my.rgmtrv.beryllium.storage.RemoteBookCache
import id.my.rgmtrv.beryllium.storage.profileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ImportState {
    data object Idle : ImportState
    data object Importing : ImportState
    data class Error(val message: String) : ImportState
}

/** The library screen: book list with query, selection actions, import, sync and open. */
class LibraryViewModel(application: Application, savedStateHandle: SavedStateHandle) : AndroidViewModel(application) {

    private val contentResolver = application.contentResolver
    private val database = AppDatabase.getInstance(application)
    private val bookDao = database.bookDao()
    private val categoryDao = database.categoryDao()
    private val profileRepository = application.profileRepository()
    private val bookImporter = BookImporter(application, PublicationRepository(application), bookDao)

    private val _query = MutableStateFlow(
        LibraryQuery(source = savedStateHandle.toRoute<Library>().profileId.takeIf { it >= 0 }?.let { SourceFilter.Profile(it) } ?: SourceFilter.All)
    )
    val query: StateFlow<LibraryQuery> = _query

    private val books = bookDao.libraryBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val bookCategories = categoryDao.links()
        .map { links -> links.groupBy({ it.bookId }, { it.categoryId }).mapValues { it.value.toSet() } }

    val shown: StateFlow<List<LibraryBook>> = combine(books, bookCategories, _query, ::applyQuery)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Series from the source picked in the chips, so the sidebar matches the grid. */
    val series: StateFlow<List<SeriesEntry>> = combine(books, _query.map { it.source }.distinctUntilChanged()) { bs, src ->
        seriesOf(bs.filter(src::matches))
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recent: StateFlow<List<LibraryBook>> = books.map { continueReading(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories = categoryDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<CategoryEntity>())

    val profiles = profileRepository.profiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncProgress = LibrarySync.progress(application)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _selection = MutableStateFlow<Set<String>>(emptySet())
    val selection: StateFlow<Set<String>> = _selection

    /** Remote books downloading in the background, by book id. */
    val downloads = BookDownload.progress(application)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** The book tapped last: only it opens when its download finishes. */
    private var wanted: String? = null

    /** One-off message for a snackbar; the screen clears it after showing. */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState

    private val prefs = LibraryPrefs(application)

    fun updateQuery(transform: (LibraryQuery) -> LibraryQuery) {
        _query.update(transform)
        viewModelScope.launch { prefs.save(_query.value) }
    }

    fun messageShown() { _message.value = null }

    // --- Open ---

    /**
     * Hands the book's file to [onReady], downloading a remote one first. [onReady] returns
     * false when the screen is gone; the download's notification then opens the book.
     */
    fun open(item: LibraryBook, onReady: (Uri, String) -> Boolean) {
        val book = item.book
        wanted = book.id
        viewModelScope.launch {
            try {
                val uri = when (val source = book.source) {
                    is BookSource.Local -> Uri.parse(source.uri)
                    is BookSource.Remote -> {
                        val file = RemoteBookCache.file(getApplication(), book)
                        if (file.length() == 0L && !BookDownload.await(getApplication(), book)) return@launch // cancelled
                        Uri.fromFile(file)
                    }
                }
                if (wanted == book.id && onReady(uri, book.id)) {
                    BookDownload.dismissReady(getApplication(), book.id)
                    bookDao.markOpened(book.id, System.currentTimeMillis())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "Couldn't open ${book.title}: ${e.message}"
            }
        }
    }

    // --- Import and sync ---

    /** Call straight from the file picker's callback; keeps read access across restarts. */
    fun importBook(uri: Uri) {
        viewModelScope.launch {
            _importState.value = ImportState.Importing
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: SecurityException) {
                _importState.value = ImportState.Error("Couldn't get permission to keep this file: ${e.message}")
                return@launch
            }
            bookImporter.importBook(uri)
                .onSuccess { _importState.value = ImportState.Idle }
                .onFailure { _importState.value = ImportState.Error(it.message ?: "Could not import book") }
        }
    }

    fun clearImportError() { _importState.value = ImportState.Idle }

    // Folders are cheap to rescan (unchanged files are skipped), so catch up on every launch.
    init {
        viewModelScope.launch { val saved = prefs.applyTo(_query.value); _query.update { saved } }
        viewModelScope.launch { profileRepository.folderIds().forEach { LibrarySync.enqueue(getApplication(), it) } }
        ReadingSyncScheduler.syncNow(getApplication())
    }

    /** Syncs the filtered profile, or every profile. */
    fun sync() {
        viewModelScope.launch {
            val only = (_query.value.source as? SourceFilter.Profile)?.id
            val ids = only?.let(::listOf) ?: profileRepository.ids()
            if (ids.isEmpty()) _message.value = "No storage to sync. Add one first."
            ids.forEach { LibrarySync.enqueue(getApplication(), it) }
        }
    }

    // --- Selection ---

    fun toggleSelected(id: String) = _selection.update { if (id in it) it - id else it + id }
    fun clearSelection() { _selection.value = emptySet() }

    private fun selected(): List<LibraryBook> = books.value.filter { it.book.id in _selection.value }

    private fun withSelection(block: suspend (List<LibraryBook>) -> Unit) {
        val items = selected()
        clearSelection()
        viewModelScope.launch { block(items) }
    }

    fun setFinished(finished: Boolean) = withSelection { items ->
        bookDao.setFinished(items.map { it.book.id }, if (finished) System.currentTimeMillis() else null)
    }

    fun addToCategory(categoryId: Long) = withSelection { items ->
        categoryDao.link(items.map { BookCategoryEntity(it.book.id, categoryId) })
        bookDao.touch(items.map { it.book.id })
    }

    fun createCategoryAndAdd(name: String) = withSelection { items ->
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@withSelection
        val id = categoryDao.insert(CategoryEntity(name = trimmed)).takeIf { it != -1L } ?: categoryDao.idOf(trimmed) ?: return@withSelection
        categoryDao.link(items.map { BookCategoryEntity(it.book.id, id) })
        bookDao.touch(items.map { it.book.id })
    }

    fun removeFromCategory(categoryId: Long) = withSelection { items ->
        categoryDao.unlink(categoryId, items.map { it.book.id })
        bookDao.touch(items.map { it.book.id })
    }

    /** Local books only: a remote book would come back on the next sync. */
    fun removeFromLibrary() = withSelection { items ->
        bookDao.deleteBooks(items.filter { it.book.profileId == null }.map { it.book.id })
    }

    fun clearDownloads() = withSelection { items ->
        val removed = items.mapNotNull { it.book.fingerprint }
            .count { RemoteBookCache.file(getApplication(), it).delete() }
        _message.value = "Cleared $removed download${if (removed == 1) "" else "s"}"
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch {
            val members = categoryDao.bookIdsIn(id)
            categoryDao.delete(id)
            bookDao.touch(members)
            _query.update { if (it.categoryId == id) it.copy(categoryId = null) else it }
        }
    }
}
