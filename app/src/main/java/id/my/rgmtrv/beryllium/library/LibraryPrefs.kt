package id.my.rgmtrv.beryllium.library

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.libraryStore by preferencesDataStore(name = "library")

/** Remembers how the library is shown (sort, folder groups, list or grid) across restarts. */
class LibraryPrefs(private val context: Context) {
    private val sort = stringPreferencesKey("sort")
    private val grouped = booleanPreferencesKey("groupByFolder")
    private val list = booleanPreferencesKey("listView")

    suspend fun applyTo(q: LibraryQuery): LibraryQuery {
        val p = context.libraryStore.data.first()
        return q.copy(
            sort = SortBy.entries.find { it.name == p[sort] } ?: q.sort,
            groupByFolder = p[grouped] ?: q.groupByFolder,
            listView = p[list] ?: q.listView
        )
    }

    suspend fun save(q: LibraryQuery) = context.libraryStore.edit {
        it[sort] = q.sort.name; it[grouped] = q.groupByFolder; it[list] = q.listView
    }
}
