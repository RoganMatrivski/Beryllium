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
import kotlinx.coroutines.launch
import org.readium.navigator.web.reflowable.ReflowableWebConfiguration
import org.readium.navigator.web.reflowable.ReflowableWebGoLocation
import org.readium.navigator.web.reflowable.ReflowableWebRenditionFactory
import org.readium.navigator.web.reflowable.ReflowableWebRenditionState
import org.readium.navigator.web.reflowable.preferences.ReflowableWebPreferences
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.getOrElse

/** What the reader screen can be showing at any moment. */
sealed interface EpubUiState {
    data object NoBookPicked : EpubUiState
    data object Loading : EpubUiState
    data class Error(val message: String) : EpubUiState
    data class Ready(val renditionState: ReflowableWebRenditionState) : EpubUiState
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
    private val contentResolver = application.contentResolver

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
            // The factory can come back null when the publication isn't something
            // the reflowable renderer supports. If your Readium version declares it
            // non-null, this check only produces a harmless compiler warning.
            if (factory == null) {
                _uiState.value = EpubUiState.Error("This EPUB can't be shown by the reflowable reader")
                return@launch
            }

            // Resume point: the navigator wants a ReflowableWebGoLocation, which has a
            // public constructor that takes a Locator. null (never opened) = start of book.
            val initialLocation = progressStore.getLocator(bookId)
                ?.let { ReflowableWebGoLocation(it) }

            val renditionState = factory.createRenditionState(
                initialPreferences = ReflowableWebPreferences(scroll = true), // vertical scroll; false = paged
                initialLocation = initialLocation
            ).getOrElse {
                _uiState.value = EpubUiState.Error("Could not create rendition: $it")
                return@launch
            }

            _uiState.value = EpubUiState.Ready(renditionState)
        }
    }

    /** Persist the current position. Nothing calls this yet - see ReaderScreen. */
    fun saveProgress(locator: Locator) {
        val bookId = currentBookId ?: return
        viewModelScope.launch {
            progressStore.saveLocator(bookId, locator)
        }
    }
}