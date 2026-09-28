@file:OptIn(ExperimentalReadiumApi::class)

package id.my.rgmtrv.beryllium.reader

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.readium.navigator.web.reflowable.ReflowableWebRendition
import org.readium.navigator.web.reflowable.ReflowableWebRenditionState
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator

/**
 * Stateful entry point: owns the ViewModel connection and the file picker, and
 * hands plain values down to ReaderScreenContent. All the wiring lives here so
 * everything below it can be previewed without a ViewModel.
 */
@Composable
fun ReaderScreen(viewModel: EpubViewModel) {
    val uiState by viewModel.uiState.collectAsState()

    val pickFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.openBook(uri)
        }
    }
    val pickFile = { pickFileLauncher.launch(arrayOf("application/epub+zip")) }

    // Open the picker automatically the first time the screen appears.
    LaunchedEffect(Unit) {
        if (uiState is EpubUiState.NoBookPicked) {
            pickFile()
        }
    }

    ReaderScreenContent(
        uiState = uiState,
        onPickFile = pickFile,
        onLocatorChanged = viewModel::saveProgress
    )
}

/**
 * Stateless: draws whatever EpubUiState it's given. No ViewModel, no picker,
 * so it can be previewed directly (see ReaderScreenPreview.kt).
 */
@Composable
fun ReaderScreenContent(
    uiState: EpubUiState,
    onPickFile: () -> Unit,
    onLocatorChanged: (Locator) -> Unit
) {
    when (uiState) {
        is EpubUiState.NoBookPicked -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Button(onClick = onPickFile) {
                    Text("Pick an EPUB")
                }
            }
        }

        is EpubUiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is EpubUiState.Error -> {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = uiState.message, modifier = Modifier.padding(16.dp))
                Button(onClick = onPickFile) {
                    Text("Try another file")
                }
            }
        }

        is EpubUiState.Ready -> {
            ReaderContent(
                renditionState = uiState.renditionState,
                onLocatorChanged = onLocatorChanged
            )
        }
    }
}

/** Connects a real Readium rendition to the layout and saves progress as it changes. */
@Composable
fun ReaderContent(
    renditionState: ReflowableWebRenditionState,
    onLocatorChanged: (Locator) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    // Save the reading position as it changes. controller.location is the current
    // position; snapshotFlow turns it into a Flow that fires whenever it changes
    // (and also covers the controller only becoming available after first composition).
    // collectLatest + delay = "save once the reader has stopped moving for a second",
    // instead of writing to the database on every scroll tick.
    LaunchedEffect(renditionState) {
        snapshotFlow { renditionState.controller?.location }
            .filterNotNull()
            .collectLatest { location ->
                delay(1000)
                onLocatorChanged(location.toLocator())
            }
    }

    ReaderLayout(
        onPrevious = { coroutineScope.launch { renditionState.controller?.moveBackward() } },
        onNext = { coroutineScope.launch { renditionState.controller?.moveForward() } },
        book = { ReflowableWebRendition(state = renditionState) }
    )
}

/**
 * The reader's frame: the book area on top, Previous/Next below. The book is a
 * slot so a preview can drop a placeholder in where the real WebView would go.
 */
@Composable
fun ReaderLayout(
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    book: @Composable () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().weight(1f)) {
            book()
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Button(onClick = onPrevious) {
                Text("Previous")
            }
            Button(onClick = onNext) {
                Text("Next")
            }
        }
    }
}