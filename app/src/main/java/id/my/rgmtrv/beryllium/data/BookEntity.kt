package id.my.rgmtrv.beryllium.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One row per book in the library (the "books" table).
 *
 * [id]: local books use BookIdentifier (EPUB identifier, else a content hash);
 * remote books use "remote:<profileId>:<path>", one row per file. The reader
 * is handed this id, so progress always matches its library row.
 *
 * Sync only rewrites the metadata columns (title, author, cover, fingerprint);
 * [dateAdded], [lastOpened] and [finishedAt] belong to the user.
 */
@Entity(tableName = "books", indices = [Index("profileId")])
data class BookEntity(
    @PrimaryKey val id: String,
    val source: BookSource,
    val title: String,
    val author: String?,
    val coverImagePath: String?,   // cached cover file in app-internal storage
    val dateAdded: Long,
    val lastOpened: Long?,
    val profileId: Long? = null,   // storage profile for remote books, null for local
    val fingerprint: String? = null, // core's change key for remote files
    val finishedAt: Long? = null
)
