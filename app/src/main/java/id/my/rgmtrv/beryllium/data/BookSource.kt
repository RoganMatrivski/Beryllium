package id.my.rgmtrv.beryllium.data

import kotlinx.serialization.Serializable

/**
 * Where a book's bytes live. Kept as its own type (instead of a raw String) so a
 * new storage backend can be added later without reshaping BookEntity or every
 * call site that needs to open a book.
 */
@Serializable
sealed class BookSource {

    @Serializable
    data class Local(val uri: String) : BookSource()

    @Serializable
    data class S3(val bucket: String, val key: String) : BookSource()

    // Add WebDav, GoogleDrive, etc. here later, following the same shape.
}
