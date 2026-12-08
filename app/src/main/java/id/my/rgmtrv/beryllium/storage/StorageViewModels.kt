package id.my.rgmtrv.beryllium.storage

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.my.rgmtrv.beryllium.data.AppDatabase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

fun Application.profileRepository() = AppDatabase.getInstance(this).let {
    StorageProfileRepository(it.storageProfileDao(), it.bookDao())
}

class ProfilesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = application.profileRepository()

    val profiles = repository.profiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun delete(id: Long) {
        LibrarySync.cancel(getApplication(), id)
        viewModelScope.launch { repository.delete(id) }
    }
}

/** Form state lives here so it survives rotation. */
class ProfileFormViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = application.profileRepository()

    var name by mutableStateOf("")
    var scheme by mutableStateOf(StorageScheme.B2)
        private set
    val values = mutableStateMapOf<String, String>().apply { put(StorageScheme.ROOT.key, StorageScheme.ROOT.default) }

    /** null = idle, "" = running, else the last result message. */
    var status by mutableStateOf<String?>(null)
        private set

    fun selectScheme(next: StorageScheme) {
        scheme = next
        next.fields.forEach { f -> if (values[f.key].isNullOrEmpty()) values[f.key] = f.default }
    }

    init { selectScheme(scheme) }

    private fun validate(): Boolean {
        val missing = buildList { if (name.isBlank()) add("Name"); addAll(scheme.missing(values)) }
        if (missing.isNotEmpty()) status = "Missing: ${missing.joinToString()}"
        return missing.isEmpty()
    }

    fun test() {
        if (!validate()) return
        status = ""
        viewModelScope.launch {
            status = repository.test(scheme, values.toMap())
                .fold({ "Connected" }, { "Failed: ${it.message ?: it}" })
        }
    }

    fun save(onSaved: () -> Unit) {
        if (!validate()) return
        viewModelScope.launch {
            val id = repository.save(name.trim(), scheme, values.toMap())
            LibrarySync.enqueue(getApplication(), id) // first sync fills the library right away
            onSaved()
        }
    }
}
