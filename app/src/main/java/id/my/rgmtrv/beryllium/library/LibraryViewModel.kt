package id.my.rgmtrv.beryllium.library

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.my.rgmtrv.beryllium.data.AppDatabase
import id.my.rgmtrv.beryllium.epub.PublicationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface ImportState {
    data object Idle : ImportState
    data object Importing : ImportState
    data class Error(val message: String) : ImportState
}

/**
 * Brain behind the (not yet built) library screen: exposes the list of books
 * and handles "add this picked file".
 */
class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val contentResolver = application.contentResolver

    private val database = AppDatabase.getInstance(application)
    private val publicationRepository = PublicationRepository(application)
    private val bookImporter = BookImporter(application, publicationRepository, database.bookDao())

    val books = database.bookDao().getAllBooks()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState

    /**
     * Call straight from the file picker's callback. Takes a persistable read
     * permission first - without it we couldn't reopen the file after a restart.
     */
    fun importBook(uri: Uri) {
        viewModelScope.launch {
            _importState.value = ImportState.Importing

            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: SecurityException) {
                _importState.value = ImportState.Error("Couldn't get permission to keep this file: ${e.message}")
                return@launch
            }

            bookImporter.importBook(uri)
                .onSuccess { _importState.value = ImportState.Idle }
                .onFailure { _importState.value = ImportState.Error(it.message ?: "Could not import book") }
        }
    }
}
