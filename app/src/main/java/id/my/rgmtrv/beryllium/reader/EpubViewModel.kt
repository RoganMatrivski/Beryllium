@file:OptIn(ExperimentalReadiumApi::class, ExperimentalCoroutinesApi::class)

package id.my.rgmtrv.beryllium.reader

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.my.rgmtrv.beryllium.data.AppDatabase
import id.my.rgmtrv.beryllium.data.BookSource
import id.my.rgmtrv.beryllium.epub.BookIdentifier
import id.my.rgmtrv.beryllium.epub.PublicationRepository
import id.my.rgmtrv.beryllium.data.AnnotationEntity
import id.my.rgmtrv.beryllium.data.AnnotationKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.readium.r2.shared.publication.services.search.search
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.readium.navigator.web.reflowable.ReflowableWebConfiguration
import org.readium.navigator.web.reflowable.ReflowableWebGoLocation
import org.readium.navigator.web.reflowable.ReflowableWebRenditionFactory
import org.readium.navigator.web.reflowable.ReflowableWebRenditionState
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positionsByReadingOrder
import org.readium.r2.shared.util.getOrElse

/** What the reader screen can be showing at any moment. */
sealed interface EpubUiState {
    data object NoBookPicked : EpubUiState
    data object Loading : EpubUiState
    data class Error(val message: String) : EpubUiState
    data class Ready(
        val renditionState: ReflowableWebRenditionState,
        val publication: Publication,
        val bookTitle: String,
        val chapters: List<ChapterInfo>,
        val positions: List<Locator>,
        val toc: List<TocEntry> = emptyList()
    ) : EpubUiState
}

/** In-book search. [current] is the selected result, -1 when none. */
data class SearchState(
    val query: String = "",
    val results: List<Locator> = emptyList(),
    val current: Int = -1,
    val running: Boolean = false,
    val error: String? = null
)

// shortcut: stops at 500 matches; page through further results if anyone needs more.
private const val MAX_SEARCH_RESULTS = 500

/**
 * Deliberately dumb: opens a file, works out its id, looks up a resume point,
 * and saves progress back. Knows nothing about titles, covers or the library.
 */
class EpubViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow<EpubUiState>(EpubUiState.NoBookPicked)
    val uiState: StateFlow<EpubUiState> = _uiState

    private val publicationRepository = PublicationRepository(application)
    private val progressStore = ReadingProgressStore(
        AppDatabase.getInstance(application).readingProgressDao()
    )
    private val bookDao = AppDatabase.getInstance(application).bookDao()
    private val annotationDao = AppDatabase.getInstance(application).annotationDao()
    private val preferencesStore = ReaderPreferencesStore(application)
    private val contentResolver = application.contentResolver

    val settings: StateFlow<ReadingSettings> = preferencesStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, ReadingSettings())

    fun updateSettings(transform: (ReadingSettings) -> ReadingSettings) {
        viewModelScope.launch { preferencesStore.update(transform) }
    }

    /** The open book's identity: progress and annotations are keyed by it. */
    private val identity = MutableStateFlow<String?>(null)

    /** The open book's bookmarks and highlights, in reading order. */
    val annotations: StateFlow<List<Annotation>> = identity
        .flatMapLatest { id -> id?.let(annotationDao::forBook) ?: flowOf(emptyList()) }
        .map { list ->
            list.mapNotNull { e ->
                runCatching { Locator.fromJSON(JSONObject(e.locatorJson)) }.getOrNull()?.let { Annotation(e, it) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** New highlights take the colour picked last (not saved across launches). */
    private var lastColor = HighlightColors.DEFAULT

    /** Adds a bookmark on [locator]'s page, or removes the one already there. */
    fun toggleBookmark(locator: Locator, chapter: String?) {
        val book = identity.value ?: return
        viewModelScope.launch {
            val marks = annotations.value.filter { !it.isHighlight }.map { it.entity.id to it.locator.spot() }
            val existing = bookmarkAt(marks, locator.spot())
            if (existing != null) annotationDao.delete(existing)
            else annotationDao.insert(newAnnotation(book, AnnotationKind.BOOKMARK, locator, chapter))
        }
    }

    /** Saves a highlight of [text] and returns its id, or null when no book is open. */
    suspend fun addHighlight(locator: Locator, text: String, chapter: String?): Long? {
        val book = identity.value ?: return null
        return annotationDao.insert(
            newAnnotation(book, AnnotationKind.HIGHLIGHT, locator, chapter).copy(text = text, color = lastColor)
        )
    }

    fun updateAnnotation(annotation: AnnotationEntity) {
        annotation.color?.let { lastColor = it }
        viewModelScope.launch { annotationDao.update(annotation.copy(updatedAt = System.currentTimeMillis())) }
    }

    fun deleteAnnotation(id: Long) {
        viewModelScope.launch { annotationDao.delete(id) }
    }

    /** Writes the open book's annotations as Markdown under cacheDir/exports (the FileProvider's only path). */
    suspend fun exportAnnotations(): File? {
        val ready = _uiState.value as? EpubUiState.Ready ?: return null
        val author = ready.publication.metadata.authors.joinToString(", ") { it.name }
        val markdown = annotationsMarkdown(ready.bookTitle, author, annotations.value.map { it.entity })
        return withContext(Dispatchers.IO) {
            val dir = File(getApplication<Application>().cacheDir, "exports").apply { mkdirs() }
            val name = ready.bookTitle.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").take(80).ifBlank { "annotations" }
            File(dir, "$name.md").apply { writeText(markdown) }
        }
    }

    private fun newAnnotation(book: String, kind: AnnotationKind, locator: Locator, chapter: String?): AnnotationEntity {
        val now = System.currentTimeMillis()
        return AnnotationEntity(
            bookIdentity = book, kind = kind, locatorJson = locator.toJSON().toString(), chapter = chapter,
            progression = locator.locations.totalProgression, createdAt = now, updatedAt = now
        )
    }

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search
    private var searchJob: Job? = null

    /** Set by the reader while volume-key paging is on; MainActivity calls it. true = next page. */
    var pageTurner: ((forward: Boolean) -> Unit)? = null

    /** Streams results in one resource at a time, so the list fills while it runs. */
    fun search(query: String) {
        searchJob?.cancel()
        val publication = (_uiState.value as? EpubUiState.Ready)?.publication
        if (query.isBlank() || publication == null) {
            _search.value = SearchState()
            return
        }
        _search.value = SearchState(query = query, running = true)
        searchJob = viewModelScope.launch {
            val iterator = publication.search(query) ?: run {
                _search.update { it.copy(running = false, error = "This book can't be searched") }
                return@launch
            }
            try {
                while (_search.value.results.size < MAX_SEARCH_RESULTS) {
                    val page = iterator.next().getOrElse { e ->
                        _search.update { it.copy(error = e.message) }
                        null
                    } ?: break
                    _search.update { it.copy(results = it.results + page.locators) }
                }
            } finally {
                iterator.close()
                _search.update { it.copy(running = false) }
            }
        }
    }

    fun selectResult(index: Int) = _search.update { it.copy(current = index) }

    /** Steps through results, wrapping at either end. */
    fun stepResult(delta: Int) = _search.update {
        if (it.results.isEmpty()) it
        else it.copy(current = ((it.current + delta) % it.results.size + it.results.size) % it.results.size)
    }

    fun clearSearch() {
        searchJob?.cancel()
        _search.value = SearchState()
    }

    /** [bookId]: the library row it was opened from, if any; it learns the book's identity here. */
    fun openBook(uri: Uri, bookId: String? = null) {
        clearSearch()
        viewModelScope.launch {
            _uiState.value = EpubUiState.Loading

            val publication = publicationRepository.openPublication(BookSource.Local(uri.toString()))
                .getOrElse {
                    _uiState.value = EpubUiState.Error(it.message ?: "Could not open book")
                    return@launch
                }

            // Progress is keyed by the book, not the row, so every copy of it shares one position.
            val identity = BookIdentifier.of(publication, uri, contentResolver)
            if (bookId != null) bookDao.adoptIdentity(bookId, identity)
            this@EpubViewModel.identity.value = identity

            val factory = ReflowableWebRenditionFactory(
                application = getApplication(),
                publication = publication,
                configuration = ReflowableWebConfiguration()
            )
            if (factory == null) {
                _uiState.value = EpubUiState.Error("This EPUB can't be shown by the reflowable reader")
                return@launch
            }

            val initialLocation = progressStore.getLocator(identity)
                ?.let { ReflowableWebGoLocation(it) }

            val renditionState = factory.createRenditionState(
                // first(): the StateFlow may still hold its placeholder before DataStore loads.
                initialPreferences = preferencesStore.settingsFlow.first().toPreferences(),
                initialLocation = initialLocation
            ).getOrElse {
                _uiState.value = EpubUiState.Error("Could not create rendition: $it")
                return@launch
            }

            val positionsByReadingOrder = publication.positionsByReadingOrder()
            val rawPositions = positionsByReadingOrder.flatten()
            val positions = rawPositions.ifEmpty {
                publication.readingOrder.map { link ->
                    Locator(
                        href = link.url(),
                        mediaType = link.mediaType ?: org.readium.r2.shared.util.mediatype.MediaType.HTML
                    )
                }
            }

            val chapters = publication.readingOrder.mapIndexed { index, link ->
                val title = link.title
                    ?: publication.tableOfContents.firstOrNull { it.href == link.href }?.title
                    ?: "Chapter ${index + 1}"
                val interval = positionsByReadingOrder.getOrNull(index)?.size?.coerceAtLeast(1) ?: 1
                ChapterInfo(positionInterval = interval, name = title)
            }

            val bookTitle = publication.metadata.title ?: "Reader"

            // Books without a TOC fall back to the reading order with the chapter names above.
            val toc = flattenTree(publication.tableOfContents, { it.children })
                .map { (link, depth) -> TocEntry(link.title ?: link.url().toString(), link.url().toString(), depth) }
                .ifEmpty {
                    publication.readingOrder.mapIndexed { i, link -> TocEntry(chapters[i].name, link.url().toString(), 0) }
                }

            _uiState.value = EpubUiState.Ready(
                renditionState = renditionState,
                publication = publication,
                bookTitle = bookTitle,
                chapters = chapters,
                positions = positions,
                toc = toc
            )
        }
    }

    /** Persist the current position. */
    fun saveProgress(locator: Locator) {
        val bookId = identity.value ?: return
        viewModelScope.launch {
            progressStore.saveLocator(bookId, locator)
        }
    }
}
