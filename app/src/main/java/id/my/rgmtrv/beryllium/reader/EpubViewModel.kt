@file:OptIn(ExperimentalReadiumApi::class)

package id.my.rgmtrv.beryllium.reader

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.my.rgmtrv.beryllium.data.AppDatabase
import id.my.rgmtrv.beryllium.data.BookSource
import id.my.rgmtrv.beryllium.epub.BookIdentifier
import id.my.rgmtrv.beryllium.epub.PublicationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.readium.navigator.web.reflowable.ReflowableWebConfiguration
import org.readium.navigator.web.reflowable.ReflowableWebGoLocation
import org.readium.navigator.web.reflowable.ReflowableWebRenditionFactory
import org.readium.navigator.web.reflowable.ReflowableWebRenditionState
import org.readium.navigator.web.reflowable.preferences.ReflowableWebPreferences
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
        val positions: List<Locator>
    ) : EpubUiState
}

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
    private val preferencesStore = ReaderPreferencesStore(application)
    private val contentResolver = application.contentResolver

    val themeId: StateFlow<String> = preferencesStore.themeIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "sepia")

    val alignType: StateFlow<String> = preferencesStore.alignTypeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "left")

    fun setThemeId(themeId: String) {
        viewModelScope.launch {
            preferencesStore.saveThemeId(themeId)
        }
    }

    fun setAlignType(alignType: String) {
        viewModelScope.launch {
            preferencesStore.saveAlignType(alignType)
        }
    }

    private var currentBookId: String? = null

    fun openBook(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = EpubUiState.Loading

            val publication = publicationRepository.openPublication(BookSource.Local(uri.toString()))
                .getOrElse {
                    _uiState.value = EpubUiState.Error(it.message ?: "Could not open book")
                    return@launch
                }

            val bookId = BookIdentifier.of(publication, uri, contentResolver)
            currentBookId = bookId

            val factory = ReflowableWebRenditionFactory(
                application = getApplication(),
                publication = publication,
                configuration = ReflowableWebConfiguration()
            )
            if (factory == null) {
                _uiState.value = EpubUiState.Error("This EPUB can't be shown by the reflowable reader")
                return@launch
            }

            val initialLocation = progressStore.getLocator(bookId)
                ?.let { ReflowableWebGoLocation(it) }

            val renditionState = factory.createRenditionState(
                initialPreferences = ReflowableWebPreferences(scroll = true),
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

            _uiState.value = EpubUiState.Ready(
                renditionState = renditionState,
                publication = publication,
                bookTitle = bookTitle,
                chapters = chapters,
                positions = positions
            )
        }
    }

    /** Persist the current position. */
    fun saveProgress(locator: Locator) {
        val bookId = currentBookId ?: return
        viewModelScope.launch {
            progressStore.saveLocator(bookId, locator)
        }
    }
}
