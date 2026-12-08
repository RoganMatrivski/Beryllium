package id.my.rgmtrv.beryllium.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface ReadingProgressDao {

    @Query("SELECT * FROM reading_progress WHERE bookId = :bookId")
    suspend fun get(bookId: String): ReadingProgressEntity?

    @Query("SELECT * FROM reading_progress")
    suspend fun all(): List<ReadingProgressEntity>

    @Upsert
    suspend fun save(progress: ReadingProgressEntity)
}
