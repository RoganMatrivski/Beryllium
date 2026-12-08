package id.my.rgmtrv.beryllium.reader

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "reader_preferences")

/** Reader settings as one JSON value; unknown or corrupt data falls back to defaults. */
class ReaderPreferencesStore(private val context: Context) {

    private val key = stringPreferencesKey("reading_settings")
    private val updatedKey = longPreferencesKey("settings_updated_at")
    private val json = Json { ignoreUnknownKeys = true }

    val settingsFlow: Flow<ReadingSettings> = context.dataStore.data.map(::decode)

    /** Read-modify-write in one DataStore transaction, so quick successive changes don't drop each other. */
    suspend fun update(transform: (ReadingSettings) -> ReadingSettings) {
        context.dataStore.edit {
            it[key] = json.encodeToString(transform(decode(it)))
            it[updatedKey] = System.currentTimeMillis()
        }
    }

    /** The settings and when the user last changed them (0 = never), for sync. */
    suspend fun current(): Pair<ReadingSettings, Long> =
        context.dataStore.data.first().let { decode(it) to (it[updatedKey] ?: 0L) }

    /** Settings that came from sync: keeps their timestamp instead of stamping now. */
    suspend fun replaceFromSync(settings: ReadingSettings, updatedAt: Long) {
        context.dataStore.edit {
            it[key] = json.encodeToString(settings)
            it[updatedKey] = updatedAt
        }
    }

    private fun decode(prefs: Preferences): ReadingSettings =
        prefs[key]?.let { runCatching { json.decodeFromString<ReadingSettings>(it) }.getOrNull() }
            ?: ReadingSettings()
}
