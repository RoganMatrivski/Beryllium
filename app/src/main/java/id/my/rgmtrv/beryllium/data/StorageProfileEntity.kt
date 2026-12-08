package id.my.rgmtrv.beryllium.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A cloud storage profile. Only [name] and [scheme] are plain; the whole
 * OpenDAL config (credentials included) is in [configCipher], see ConfigCipher.
 */
@Entity(tableName = "storage_profiles")
data class StorageProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val scheme: String,
    val configCipher: ByteArray,
    val createdAt: Long
)
