package id.my.rgmtrv.beryllium.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StorageProfileDao {

    @Query("SELECT * FROM storage_profiles ORDER BY name")
    fun getAll(): Flow<List<StorageProfileEntity>>

    @Query("SELECT * FROM storage_profiles WHERE id = :id")
    suspend fun get(id: Long): StorageProfileEntity?

    @Insert
    suspend fun insert(profile: StorageProfileEntity): Long

    @Query("DELETE FROM storage_profiles WHERE id = :id")
    suspend fun delete(id: Long)
}
