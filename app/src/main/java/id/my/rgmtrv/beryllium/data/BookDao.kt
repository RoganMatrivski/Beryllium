package id.my.rgmtrv.beryllium.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** A library row: the book plus its reading progress (0..1, null if never opened). */
data class LibraryBook(
    @Embedded val book: BookEntity,
    val progress: Double?
)

data class IdFingerprint(val id: String, val fingerprint: String?)

@Dao
interface BookDao {

    @Query("SELECT * FROM books ORDER BY lastOpened DESC")
    fun getAllBooks(): Flow<List<BookEntity>>

    @Query(
        "SELECT books.*, reading_progress.totalProgression AS progress FROM books " +
            "LEFT JOIN reading_progress ON reading_progress.bookId = COALESCE(books.identity, books.id)"
    )
    fun libraryBooks(): Flow<List<LibraryBook>>

    @Query("SELECT * FROM books WHERE id = :bookId")
    suspend fun getBook(bookId: String): BookEntity?

    // Inserts if the id is new, updates if it already exists.
    @Upsert
    suspend fun upsertBook(book: BookEntity)

    @Delete
    suspend fun deleteBook(book: BookEntity)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: String)

    @Query("DELETE FROM books WHERE id IN (:ids)")
    suspend fun deleteBooks(ids: List<String>)

    // --- Sync ---

    @Query("SELECT id, fingerprint FROM books WHERE profileId = :profileId")
    suspend fun profileIndex(profileId: Long): List<IdFingerprint>

    @Query("DELETE FROM books WHERE profileId = :profileId")
    suspend fun deleteProfileBooks(profileId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(book: BookEntity): Long

    @Query(
        "UPDATE books SET source = :source, title = :title, author = :author, coverImagePath = :cover, " +
            "fingerprint = :fingerprint, identity = COALESCE(:identity, identity) WHERE id = :id"
    )
    suspend fun updateMetadata(
        id: String, source: BookSource, title: String, author: String?, cover: String?, fingerprint: String?, identity: String?
    )

    /**
     * Insert a book (sync or import), or refresh only its metadata if it exists, so the
     * user's columns (dateAdded, lastOpened, finishedAt) survive a re-sync.
     * Two statements because ON CONFLICT DO UPDATE needs SQLite 3.24 (API 30).
     */
    @Transaction
    suspend fun upsertMetadata(book: BookEntity) {
        if (insertIfAbsent(book) == -1L) {
            updateMetadata(book.id, book.source, book.title, book.author, book.coverImagePath, book.fingerprint, book.identity)
        }
    }

    // --- Shared progress ---

    @Query("UPDATE books SET identity = :identity WHERE id = :id")
    suspend fun setIdentity(id: String, identity: String)

    /** OR IGNORE: if [to] already has progress, that one wins and [from] is left as is. */
    @Query("UPDATE OR IGNORE reading_progress SET bookId = :to WHERE bookId = :from")
    suspend fun moveProgress(from: String, to: String)

    /**
     * The reader found the book's real identity: record it and carry over progress saved
     * under the old key (the row id, or a guess from sync). No-op if nothing changed.
     */
    @Transaction
    suspend fun adoptIdentity(id: String, identity: String) {
        val old = getBook(id)?.let { it.identity ?: it.id } ?: return
        if (old == identity) return
        setIdentity(id, identity)
        moveProgress(old, identity)
    }

    // --- User actions ---

    @Query("UPDATE books SET lastOpened = :at WHERE id = :id")
    suspend fun markOpened(id: String, at: Long)

    @Query("UPDATE books SET finishedAt = :at, userUpdatedAt = :now WHERE id IN (:ids)")
    suspend fun setFinished(ids: List<String>, at: Long?, now: Long = System.currentTimeMillis())

    // --- Sync ---

    @Query("SELECT * FROM books WHERE identity IS NOT NULL")
    suspend fun identified(): List<BookEntity>

    @Query("SELECT id FROM books WHERE identity = :identity")
    suspend fun idsOf(identity: String): List<String>

    /** Marks a category change on these rows, for sync. */
    @Query("UPDATE books SET userUpdatedAt = :now WHERE id IN (:ids)")
    suspend fun touch(ids: List<String>, now: Long = System.currentTimeMillis())
}
