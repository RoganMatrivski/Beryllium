package id.my.rgmtrv.beryllium.sync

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

private val Context.syncStore: DataStore<Preferences> by preferencesDataStore(name = "sync")

/** Which storage profile reading data syncs to, and how the last run went. */
data class SyncState(val profileId: Long?, val lastSyncAt: Long?, val lastError: String?)

class SyncStore(private val context: Context) {
    private val profile = longPreferencesKey("profileId")
    private val lastAt = longPreferencesKey("lastSyncAt")
    private val error = stringPreferencesKey("lastError")

    val state: Flow<SyncState> = context.syncStore.data.map { SyncState(it[profile], it[lastAt], it[error]) }

    suspend fun target(): Long? = context.syncStore.data.first()[profile]

    suspend fun setTarget(id: Long?) = context.syncStore.edit {
        if (id == null) it.remove(profile) else it[profile] = id
        it.remove(lastAt); it.remove(error)
    }

    suspend fun succeeded(at: Long) = context.syncStore.edit { it[lastAt] = at; it.remove(error) }

    suspend fun failed(message: String) = context.syncStore.edit { it[error] = message }
}
