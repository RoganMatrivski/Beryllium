package id.my.rgmtrv.beryllium.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row per book in the library (the "books" table).
 *
 * [id] comes from BookIdentifier: the EPUB's own identifier when it has one,
 * otherwise a content hash. Reading progress deliberately lives in its own
 * table (ReadingProgressEntity) so "what book is this" stays separate from
 * "where am I in it".
 */
@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val source: BookSource,
    val title: String,
    val author: String?,
    val coverImagePath: String?,   // cached cover file in app-internal storage
    val dateAdded: Long,
    val lastOpened: Long?
)
