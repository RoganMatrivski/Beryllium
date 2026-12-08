package id.my.rgmtrv.beryllium.storage

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.my.rgmtrv.beryllium.data.AppDatabase
import androidx.work.WorkInfo
import id.my.rgmtrv.beryllium.sync.ReadingSync
import id.my.rgmtrv.beryllium.sync.ReadingSyncScheduler
import id.my.rgmtrv.beryllium.core.Error as CoreError
import id.my.rgmtrv.beryllium.sync.SyncState
import id.my.rgmtrv.beryllium.sync.SyncStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

fun Application.profileRepository() = AppDatabase.getInstance(this).let {
    StorageProfileRepository(it.storageProfileDao(), it.bookDao(), this)
}

class ProfilesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = application.profileRepository()

    val profiles = repository.profiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val syncStore = SyncStore(application)
    val syncState = syncStore.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SyncState(null, null, null))
    val syncRunning = ReadingSyncScheduler.running(application)
        .map { infos -> infos.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun delete(id: Long) {
        LibrarySync.cancel(getApplication(), id)
        viewModelScope.launch {
            if (syncStore.target() == id) setSyncTarget(null)
            repository.delete(id)
        }
    }

    /** Sync reading data to [id], or stop syncing with null. */
    fun setSyncTarget(id: Long?) {
        viewModelScope.launch {
            syncStore.setTarget(id)
            if (id == null) ReadingSyncScheduler.cancel(getApplication())
            else {
                ReadingSyncScheduler.schedulePeriodic(getApplication())
                ReadingSyncScheduler.syncNow(getApplication())
            }
        }
    }

    fun syncNow() = ReadingSyncScheduler.syncNow(getApplication())

    fun backUpNow() = ReadingSyncScheduler.syncNow(getApplication(), backup = true)

    fun restore(path: String) = ReadingSyncScheduler.syncNow(getApplication(), restore = path)

    /** Backup paths in the sync target, newest first; null while loading. */
    var backups by mutableStateOf<Result<List<String>>?>(null)
        private set

    fun loadBackups() {
        backups = null
        viewModelScope.launch {
            val target = syncStore.target() ?: return@launch
            backups = runCatching {
                repository.withCore(target) { core ->
                    try {
                        core.list(ReadingSync.BACKUPS, false).map { it.path }.filter { it.endsWith(".json") }.sortedDescending()
                    } catch (_: CoreError.NotFound) {
                        emptyList()
                    }
                }
            }
        }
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

    /** From the folder picker: keep read access across restarts and name the profile after the folder. */
    fun pickFolder(tree: Uri) {
        getApplication<Application>().contentResolver
            .takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        values["tree"] = tree.toString()
        if (name.isBlank()) name = FolderScanner.displayName(tree)
        status = null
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
