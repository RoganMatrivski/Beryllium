package id.my.rgmtrv.beryllium.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "categories", indices = [Index("name", unique = true)])
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

/** Which books are in which categories; rows go away with either side. */
@Entity(
    tableName = "book_categories",
    primaryKeys = ["bookId", "categoryId"],
    foreignKeys = [
        ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("categoryId")]
)
data class BookCategoryEntity(val bookId: String, val categoryId: Long)

data class IdentityCategory(val identity: String, val name: String)

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    fun getAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM book_categories")
    fun links(): Flow<List<BookCategoryEntity>>

    /** Returns the new id, or -1 if the name already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: CategoryEntity): Long

    @Query("SELECT id FROM categories WHERE name = :name")
    suspend fun idOf(name: String): Long?

    /** Category names per book identity (books without one are left out). */
    @Query(
        "SELECT b.identity AS identity, c.name AS name FROM book_categories bc " +
            "JOIN books b ON b.id = bc.bookId JOIN categories c ON c.id = bc.categoryId WHERE b.identity IS NOT NULL"
    )
    suspend fun namesByIdentity(): List<IdentityCategory>

    @Query("DELETE FROM book_categories WHERE bookId IN (:bookIds)")
    suspend fun unlinkAll(bookIds: List<String>)

    @Query("SELECT bookId FROM book_categories WHERE categoryId = :id")
    suspend fun bookIdsIn(id: Long): List<String>

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun link(links: List<BookCategoryEntity>)

    @Query("DELETE FROM book_categories WHERE categoryId = :categoryId AND bookId IN (:bookIds)")
    suspend fun unlink(categoryId: Long, bookIds: List<String>)
}
