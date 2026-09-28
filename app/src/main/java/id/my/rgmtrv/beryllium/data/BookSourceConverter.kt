package id.my.rgmtrv.beryllium.data

import androidx.room.TypeConverter
import kotlinx.serialization.json.Json

/**
 * Room can only store primitive columns, so BookSource is saved as a JSON string.
 * Registered once on AppDatabase, which makes it apply to every entity.
 */
object BookSourceConverter {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromBookSource(source: BookSource): String =
        json.encodeToString(BookSource.serializer(), source)

    @TypeConverter
    fun toBookSource(raw: String): BookSource =
        json.decodeFromString(BookSource.serializer(), raw)
}
