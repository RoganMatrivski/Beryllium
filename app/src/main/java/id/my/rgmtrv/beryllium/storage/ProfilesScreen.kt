package id.my.rgmtrv.beryllium.storage

import androidx.compose.material3.AlertDialog
import id.my.rgmtrv.beryllium.sync.SyncState
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import android.text.format.DateUtils
import android.net.Uri

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import android.content.pm.PackageManager
import android.os.Build

private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
    onOpenProfile: (Long) -> Unit,
    onAddProfile: () -> Unit,
    onBack: () -> Unit,
    viewModel: ProfilesViewModel = viewModel()
) {
    val profiles by viewModel.profiles.collectAsState()
    val sync by viewModel.syncState.collectAsState()
    val syncing by viewModel.syncRunning.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cloud storage") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddProfile) {
                Icon(Icons.Default.Add, contentDescription = "Add storage")
            }
        }
    ) { padding ->
        if (profiles.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(
                    "No storage yet. Add a folder, or a B2, S3 or WebDAV bucket.",
                    Modifier.padding(horizontal = 32.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
        LazyColumn(Modifier.padding(padding).readableWidth()) {
            profiles.find { it.id == sync.profileId }?.let { target ->
                item(key = "sync") {
                    var restoring by remember { mutableStateOf(false) }
                    SyncCard(
                        targetName = target.name, state = sync, syncing = syncing,
                        onSyncNow = viewModel::syncNow, onBackUp = viewModel::backUpNow,
                        onRestore = { viewModel.loadBackups(); restoring = true },
                        onStop = { viewModel.setSyncTarget(null) }
                    )
                    if (restoring) {
                        RestoreDialog(
                            backups = viewModel.backups,
                            onPick = { viewModel.restore(it); restoring = false },
                            onDismiss = { restoring = false }
                        )
                    }
                }
            }
            items(profiles, key = { it.id }) { profile ->
                val cloud = profile.scheme != StorageScheme.FOLDER.id
                ListItem(
                    headlineContent = { Text(profile.name) },
                    supportingContent = {
                        Column {
                            Text(StorageScheme.of(profile.scheme).label)
                            if (cloud && profile.id != sync.profileId) {
                                TextButton(onClick = { viewModel.setSyncTarget(profile.id) }, contentPadding = PaddingValues(0.dp)) {
                                    Text("Sync reading data here")
                                }
                            }
                        }
                    },
                    trailingContent = {
                        IconButton(onClick = { viewModel.delete(profile.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete ${profile.name}")
                        }
                    },
                    modifier = Modifier.clickable { onOpenProfile(profile.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileFormScreen(
    onDone: () -> Unit,
    viewModel: ProfileFormViewModel = viewModel()
) {
    val status = viewModel.status
    val context = LocalContext.current

    // API 37+ blocks private/LAN addresses (home NAS, WebDAV) without this permission.
    // Asked only for schemes with a user-set endpoint; the action runs whatever the answer.
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val askLocalNetwork = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pending?.invoke(); pending = null
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        tree?.let(viewModel::pickFolder)
    }
    fun withLocalNetwork(action: () -> Unit) {
        val needs = Build.VERSION.SDK_INT >= 37 &&
            viewModel.scheme.allFields.any { it.key == "endpoint" } &&
            ContextCompat.checkSelfPermission(context, LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
        if (needs) { pending = action; askLocalNetwork.launch(LOCAL_NETWORK) } else action()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add storage") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .readableWidth()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            OutlinedTextField(
                value = viewModel.name,
                onValueChange = { viewModel.name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                StorageScheme.entries.forEachIndexed { i, s ->
                    SegmentedButton(
                        selected = s == viewModel.scheme,
                        onClick = { viewModel.selectScheme(s) },
                        shape = SegmentedButtonDefaults.itemShape(i, StorageScheme.entries.size)
                    ) { Text(s.label) }
                }
            }

            if (viewModel.scheme == StorageScheme.FOLDER) {
                val tree = viewModel.values["tree"]?.takeIf { it.isNotBlank() } // selectScheme fills ""
                Text(
                    tree?.let { FolderScanner.displayName(Uri.parse(it)) } ?: "No folder chosen",
                    Modifier.padding(bottom = 8.dp)
                )
                OutlinedButton(onClick = { pickFolder.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (tree == null) "Choose folder" else "Choose another folder")
                }
            } else viewModel.scheme.allFields.forEach { field ->
                OutlinedTextField(
                    value = viewModel.values[field.key].orEmpty(),
                    onValueChange = { viewModel.values[field.key] = it },
                    label = { Text(if (field.required) field.label else "${field.label} (optional)") },
                    singleLine = true,
                    visualTransformation = if (field.secret) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = if (field.secret) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
            }

            if (status == "") LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
            else if (status != null) Text(status, Modifier.padding(vertical = 8.dp))

            if (viewModel.scheme != StorageScheme.FOLDER) {
                FilledTonalButton(onClick = { withLocalNetwork(viewModel::test) }, enabled = status != "", modifier = Modifier.fillMaxWidth()) {
                    Text("Test connection")
                }
            }
            Button(onClick = { withLocalNetwork { viewModel.save(onDone) } }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text("Save")
            }
        }
    }
}

/** Where reading data syncs to, how the last run went, and its actions. */
@Composable
private fun SyncCard(
    targetName: String, state: SyncState, syncing: Boolean,
    onSyncNow: () -> Unit, onBackUp: () -> Unit, onRestore: () -> Unit, onStop: () -> Unit
) {
    Card(Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Reading data syncs to $targetName", style = MaterialTheme.typography.titleMedium)
            val status = when {
                syncing -> "Syncing…"
                state.lastError != null -> "Last sync failed: ${state.lastError}"
                state.lastSyncAt != null -> "Last synced " + DateUtils.getRelativeTimeSpanString(state.lastSyncAt)
                else -> "Not synced yet"
            }
            Text(
                status, style = MaterialTheme.typography.bodyMedium,
                color = if (state.lastError != null && !syncing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onSyncNow, enabled = !syncing) { Text("Sync now") }
                OutlinedButton(onClick = onBackUp, enabled = !syncing) { Text("Back up now") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRestore, enabled = !syncing) { Text("Restore…") }
                TextButton(onClick = onStop) { Text("Stop syncing") }
            }
        }
    }
}

/** Picks a snapshot to merge back in. */
@Composable
private fun RestoreDialog(backups: Result<List<String>>?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore a backup") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "The backup's progress, highlights, categories and settings replace newer changes. " +
                        "Anything added since the backup stays.",
                    style = MaterialTheme.typography.bodyMedium
                )
                when {
                    backups == null -> Text("Loading…", Modifier.padding(top = 12.dp))
                    backups.isFailure -> Text(
                        "Couldn't list backups: ${backups.exceptionOrNull()?.message}",
                        Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.error
                    )
                    backups.getOrThrow().isEmpty() -> Text("No backups yet.", Modifier.padding(top = 12.dp))
                    else -> backups.getOrThrow().forEach { path ->
                        TextButton(onClick = { onPick(path) }) { Text(backupLabel(path)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** ".beryllium/backups/backup-20261208-180102.json" to "2026-12-08 18:01:02". */
fun backupLabel(path: String): String {
    val m = Regex("""backup-(\d{4})(\d{2})(\d{2})-(\d{2})(\d{2})(\d{2})\.json$""").find(path) ?: return path.substringAfterLast('/')
    val (y, mo, d, h, mi, s) = m.destructured
    return "$y-$mo-$d $h:$mi:$s"
}


/** Caps lists and forms at a readable width, centred, so they don't stretch across a tablet. */
private fun Modifier.readableWidth() = fillMaxWidth().wrapContentWidth().widthIn(max = 640.dp)
