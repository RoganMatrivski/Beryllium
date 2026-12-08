package id.my.rgmtrv.beryllium.library

import android.content.Context
import android.net.Uri
import android.util.Size
import id.my.rgmtrv.beryllium.data.BookDao
import id.my.rgmtrv.beryllium.data.BookEntity
import id.my.rgmtrv.beryllium.data.BookSource
import id.my.rgmtrv.beryllium.epub.BookIdentifier
import id.my.rgmtrv.beryllium.epub.PublicationRepository
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.coverFitting
import org.readium.r2.shared.util.getOrElse

/**
 * "Add a book to the library": opens the file just long enough to read its
 * title, author and cover, then saves a row in the books table. Never touches
 * reading progress - that belongs to the reader.
 */
class BookImporter(
    context: Context,
    private val publicationRepository: PublicationRepository,
    private val bookDao: BookDao
) {
    private val appContext = context.applicationContext

    /**
     * Call this with a Uri the caller has ALREADY taken a persistable permission
     * on. Returns the book's id, or a failure.
     */
    suspend fun importBook(uri: Uri): Result<String> {
        val meta = readMetadata(uri) { it }.getOrElse { return Result.failure(it) }
        bookDao.upsertMetadata(
            BookEntity(
                id = meta.identity,
                source = BookSource.Local(uri.toString()),
                title = meta.title ?: "Untitled",
                author = meta.author,
                coverImagePath = meta.coverPath,
                dateAdded = System.currentTimeMillis(),
                lastOpened = null,
                identity = meta.identity
            )
        )
        return Result.success(meta.identity)
    }

    /**
     * Opens the file just long enough to read title, author, identity and cover.
     * [coverKey] maps the identity to the cover's storage key (the row id).
     */
    suspend fun readMetadata(uri: Uri, coverKey: (identity: String) -> String): Result<ImportedMeta> {
        val publication = publicationRepository.openPublication(uri)
            .getOrElse { return Result.failure(it) }
        try {
            val identity = BookIdentifier.of(publication, uri, appContext.contentResolver)
            return Result.success(
                ImportedMeta(
                    title = publication.metadata.title?.takeIf { it.isNotBlank() },
                    author = publication.metadata.authors.joinToString(", ") { it.name }.ifBlank { null },
                    identity = identity,
                    coverPath = extractAndSaveCover(publication, coverKey(identity))
                )
            )
        } finally {
            // Only needed the metadata; the reader opens its own Publication later.
            publication.close()
        }
    }

    /** Saves a thumbnail-sized cover to app-internal storage; null if the book has none. */
    private suspend fun extractAndSaveCover(publication: Publication, bookId: String): String? {
        val bitmap = publication.coverFitting(Size(400, 600)) ?: return null
        return CoverStore.save(appContext, bookId, bitmap)
    }
}

data class ImportedMeta(val title: String?, val author: String?, val identity: String, val coverPath: String?)
