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
import java.io.File
import java.io.FileOutputStream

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
        val publication = publicationRepository.openPublication(uri)
            .getOrElse { return Result.failure(it) }

        try {
            val id = BookIdentifier.of(publication, uri, appContext.contentResolver)
            val coverPath = extractAndSaveCover(publication, id)

            val author = publication.metadata.authors
                .joinToString(", ") { it.name }
                .ifBlank { null }

            bookDao.upsertBook(
                BookEntity(
                    id = id,
                    source = BookSource.Local(uri.toString()),
                    title = publication.metadata.title ?: "Untitled",
                    author = author,
                    coverImagePath = coverPath,
                    dateAdded = System.currentTimeMillis(),
                    lastOpened = null
                )
            )

            return Result.success(id)
        } finally {
            // Only needed the metadata; the reader opens its own Publication later.
            publication.close()
        }
    }

    /** Saves a thumbnail-sized cover to app-internal storage; null if the book has none. */
    private suspend fun extractAndSaveCover(publication: Publication, bookId: String): String? {
        val bitmap = publication.coverFitting(Size(400, 600)) ?: return null

        val coversDir = File(appContext.filesDir, "covers").apply { mkdirs() }
        val coverFile = File(coversDir, "$bookId.jpg")

        FileOutputStream(coverFile).use { out ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
        }

        return coverFile.absolutePath
    }
}
