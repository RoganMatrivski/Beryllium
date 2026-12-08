package id.my.rgmtrv.beryllium.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.util.UUID

enum class AnnotationKind { BOOKMARK, HIGHLIGHT }

/**
 * A bookmark or highlight. Keyed by the book's identity, like reading progress, so every
 * copy of a book shares them and they outlive a removed folder or storage profile.
 * [progression] (0..1 through the book) orders them.
 * Sync: [uid] names it on every device; a delete is a tombstone ([deletedAt]) so it
 * doesn't come back from another device; the newer [updatedAt] wins.
 */
@Entity(tableName = "annotations", indices = [Index("bookIdentity"), Index("uid", unique = true)])
data class AnnotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookIdentity: String,
    val kind: AnnotationKind,
    val locatorJson: String,
    val text: String? = null,     // the highlighted text
    val note: String? = null,
    val color: String? = null,    // HighlightColors id
    val chapter: String? = null,
    val progression: Double? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val uid: String = UUID.randomUUID().toString(),
    val deletedAt: Long? = null
)

@Dao
interface AnnotationDao {
    @Query("SELECT * FROM annotations WHERE bookIdentity = :identity AND deletedAt IS NULL ORDER BY progression, createdAt")
    fun forBook(identity: String): Flow<List<AnnotationEntity>>

    /** Everything, tombstones included: what sync exports. */
    @Query("SELECT * FROM annotations")
    suspend fun all(): List<AnnotationEntity>

    @Query("SELECT * FROM annotations WHERE uid = :uid")
    suspend fun byUid(uid: String): AnnotationEntity?

    @Insert
    suspend fun insert(annotation: AnnotationEntity): Long

    @Update
    suspend fun update(annotation: AnnotationEntity)

    // shortcut: tombstones are never purged; drop ones older than ~90 days if the table grows.
    @Query("UPDATE annotations SET deletedAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun delete(id: Long, at: Long = System.currentTimeMillis())
}
