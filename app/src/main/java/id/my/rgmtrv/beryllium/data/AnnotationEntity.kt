package id.my.rgmtrv.beryllium.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

enum class AnnotationKind { BOOKMARK, HIGHLIGHT }

/**
 * A bookmark or highlight. Keyed by the book's identity, like reading progress, so every
 * copy of a book shares them and they outlive a removed folder or storage profile.
 * [progression] (0..1 through the book) orders them; [updatedAt] is for M9 sync.
 */
@Entity(tableName = "annotations", indices = [Index("bookIdentity")])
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
    val updatedAt: Long
)

@Dao
interface AnnotationDao {
    @Query("SELECT * FROM annotations WHERE bookIdentity = :identity ORDER BY progression, createdAt")
    fun forBook(identity: String): Flow<List<AnnotationEntity>>

    @Insert
    suspend fun insert(annotation: AnnotationEntity): Long

    @Update
    suspend fun update(annotation: AnnotationEntity)

    @Query("DELETE FROM annotations WHERE id = :id")
    suspend fun delete(id: Long)
}
