package id.my.rgmtrv.beryllium.remote

import android.app.Application
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import id.my.rgmtrv.beryllium.RemoteBooks
import id.my.rgmtrv.beryllium.core.BoltFFIResult
import id.my.rgmtrv.beryllium.core.ObjectMeta
import id.my.rgmtrv.beryllium.core.getCountStreaming
import id.my.rgmtrv.beryllium.core.getStreaming
import id.my.rgmtrv.beryllium.data.AppDatabase
import id.my.rgmtrv.beryllium.storage.RemoteBookCache
import id.my.rgmtrv.beryllium.storage.StorageProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class RemoteBook(
    val meta: ObjectMeta,
    val title: String,
    val author: String?,
    val cover: ImageBitmap?
)

data class RemoteBooksState(
    val books: List<RemoteBook> = emptyList(),
    val found: Int = 0,          // EPUBs listed so far
    val unreadable: Int = 0,     // listed, but metadata couldn't be read
    val loading: Boolean = true,
    val error: String? = null,
    val downloading: String? = null  // path being downloaded
)

class RemoteBooksViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val profileId = savedStateHandle.toRoute<RemoteBooks>().profileId
    private val repository = StorageProfileRepository(AppDatabase.getInstance(application).storageProfileDao())

    private val _state = MutableStateFlow(RemoteBooksState())
    val state: StateFlow<RemoteBooksState> = _state

    private var loadJob: Job? = null

    init { refresh() }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = RemoteBooksState()
            try {
                repository.withCore(profileId) { core ->
                    // The listing below swallows errors (bad key = empty bucket), so surface them here.
                    core.check()
                    core.getBooksMetaStreamer("", true, true, false).use { scan ->
                        // getEpubStreamer snapshots the listing, so let the scan finish first.
                        scan.getCountStreaming().collect { n -> _state.update { it.copy(found = n.toInt()) } }
                        scan.getEpubStreamer(null).use { books ->
                            books.getStreaming().collect { result ->
                                when (result) {
                                    is BoltFFIResult.Ok -> {
                                        val book = result.value.toRemoteBook()
                                        // Append only: re-sorting would move tiles under the user's finger while loading.
                                        _state.update { it.copy(books = it.books + book) }
                                    }
                                    is BoltFFIResult.Err -> _state.update { it.copy(unreadable = it.unreadable + 1) }
                                }
                            }
                        }
                    }
                }
                _state.update { it.copy(loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: e.toString()) }
            }
        }
    }

    /** Downloads (or reuses the cached copy of) [book], then hands the file to [onReady]. */
    fun download(book: RemoteBook, onReady: (File) -> Unit) {
        if (_state.value.downloading != null) return
        viewModelScope.launch {
            _state.update { it.copy(downloading = book.meta.path, error = null) }
            try {
                val file = repository.withCore(profileId) { RemoteBookCache.download(getApplication(), it, book.meta) }
                onReady(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = "Download failed: ${e.message}") }
            } finally {
                _state.update { it.copy(downloading = null) }
            }
        }
    }

    private suspend fun Pair<ObjectMeta, id.my.rgmtrv.beryllium.core.EpubMeta>.toRemoteBook(): RemoteBook {
        val (meta, epub) = this
        return RemoteBook(
            meta = meta,
            title = epub.title ?: meta.path.substringAfterLast('/').removeSuffix(".epub"),
            author = epub.author,
            cover = epub.coverImage?.let { decodeThumbnail(it) }
        )
    }

    /** Decodes at roughly tile size, so a shelf of full-size covers doesn't eat memory. */
    private suspend fun decodeThumbnail(bytes: ByteArray): ImageBitmap? = withContext(Dispatchers.Default) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outHeight / (sample * 2) >= 400) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.asImageBitmap()
    }
}
