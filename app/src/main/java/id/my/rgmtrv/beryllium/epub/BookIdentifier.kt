package id.my.rgmtrv.beryllium.epub

import android.content.ContentResolver
import android.net.Uri
import org.readium.r2.shared.publication.Publication
import java.security.MessageDigest

/**
 * Derives a stable id for a book: the EPUB's own metadata.identifier when it has
 * one, otherwise a content hash of the file. Both the reader and the importer
 * use this, so they always agree on the id for the same file.
 */
object BookIdentifier {

    fun of(publication: Publication, uri: Uri, contentResolver: ContentResolver): String {
        return publication.metadata.identifier ?: hashOf(uri, contentResolver)
    }

    /** Hashing the first ~1MB is plenty to tell books apart, and much faster than the whole file. */
    private fun hashOf(uri: Uri, contentResolver: ContentResolver): String {
        val digest = MessageDigest.getInstance("SHA-256")
        contentResolver.openInputStream(uri)?.use { stream ->
            val buffer = ByteArray(8192)
            var read: Int
            var totalRead = 0
            val cap = 1_000_000
            while (stream.read(buffer).also { read = it } != -1 && totalRead < cap) {
                digest.update(buffer, 0, read)
                totalRead += read
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
