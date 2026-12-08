package id.my.rgmtrv.beryllium.reader

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "reader_preferences")

class ReaderPreferencesStore(private val context: Context) {

    private object PreferencesKeys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val ALIGN_TYPE = stringPreferencesKey("align_type")
    }

    val themeIdFlow: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.THEME_ID] ?: "sepia"
        }

    suspend fun saveThemeId(themeId: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.THEME_ID] = themeId
        }
    }

    val alignTypeFlow: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.ALIGN_TYPE] ?: "left"
        }

    suspend fun saveAlignType(alignType: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ALIGN_TYPE] = alignType
        }
    }
}
