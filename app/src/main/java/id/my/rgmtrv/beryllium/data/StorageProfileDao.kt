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

    @Query("SELECT id FROM storage_profiles")
    suspend fun ids(): List<Long>

    @Query("SELECT id FROM storage_profiles WHERE scheme = :scheme")
    suspend fun idsOfScheme(scheme: String): List<Long>

    @Insert
    suspend fun insert(profile: StorageProfileEntity): Long

    @Query("DELETE FROM storage_profiles WHERE id = :id")
    suspend fun delete(id: Long)
}
