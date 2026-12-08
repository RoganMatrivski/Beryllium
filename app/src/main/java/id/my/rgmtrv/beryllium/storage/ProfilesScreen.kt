package id.my.rgmtrv.beryllium.storage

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
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
    onOpenProfile: (Long) -> Unit,
    onAddProfile: () -> Unit,
    onOpenLocalFile: () -> Unit,
    viewModel: ProfilesViewModel = viewModel()
) {
    val profiles by viewModel.profiles.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cloud storage") },
                actions = {
                    IconButton(onClick = onOpenLocalFile) {
                        Icon(Icons.Default.FileOpen, contentDescription = "Open a local EPUB")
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
                Text("No storage yet. Add a B2, S3 or WebDAV bucket.")
            }
        }
        LazyColumn(Modifier.padding(padding)) {
            items(profiles, key = { it.id }) { profile ->
                ListItem(
                    headlineContent = { Text(profile.name) },
                    supportingContent = { Text(StorageScheme.of(profile.scheme).label) },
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

            viewModel.scheme.allFields.forEach { field ->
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

            FilledTonalButton(onClick = viewModel::test, enabled = status != "", modifier = Modifier.fillMaxWidth()) {
                Text("Test connection")
            }
            Button(onClick = { viewModel.save(onDone) }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text("Save")
            }
        }
    }
}
