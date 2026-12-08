package id.my.rgmtrv.beryllium.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One row per book in the library (the "books" table).
 *
 * [id]: Add-EPUB books use BookIdentifier (EPUB identifier, else a content hash);
 * cloud and folder books use "remote:<profileId>:<path>" / "folder:<profileId>:<docId>",
 * one row per file.
 *
 * [identity]: the book itself (BookIdentifier). Reading progress is keyed by it, so
 * every copy of a book shares one position; null until known, then the row id is used.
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
    val finishedAt: Long? = null,
    val identity: String? = null,
    /** When the user last changed finishedAt or categories; sync's last-writer-wins clock. */
    @ColumnInfo(defaultValue = "0") val userUpdatedAt: Long = 0
)
