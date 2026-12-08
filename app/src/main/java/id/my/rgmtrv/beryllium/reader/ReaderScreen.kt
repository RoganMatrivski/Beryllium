@file:OptIn(ExperimentalReadiumApi::class)

package id.my.rgmtrv.beryllium.reader

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import org.readium.navigator.common.InputListener
import org.readium.navigator.common.TapContext
import org.readium.navigator.common.TapEvent
import org.readium.navigator.common.defaultInputListener
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.readium.navigator.web.reflowable.ReflowableWebGoLocation
import org.readium.navigator.web.reflowable.ReflowableWebRendition
import org.readium.navigator.web.reflowable.ReflowableWebRenditionState
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType

/**
 * Stateful entry point: owns the ViewModel connection and the file picker, and
 * hands plain values down to ReaderScreenContent.
 */
@Composable
fun ReaderScreen(viewModel: EpubViewModel, onBack: () -> Unit = {}) {
    val uiState by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()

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
        onLocatorChanged = viewModel::saveProgress,
        onBack = onBack,
        settings = settings,
        onSettingsChange = viewModel::updateSettings
    )
}

/**
 * Stateless: draws whatever EpubUiState it's given. No ViewModel, no picker,
 * so it can be previewed directly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreenContent(
    uiState: EpubUiState,
    onPickFile: () -> Unit,
    onLocatorChanged: (Locator) -> Unit,
    onBack: () -> Unit = {},
    settings: ReadingSettings = ReadingSettings(),
    onSettingsChange: ((ReadingSettings) -> ReadingSettings) -> Unit = {}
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
            var showSettings by remember { mutableStateOf(false) }

            // The book opened with the saved settings; this re-lays it out live on every change.
            LaunchedEffect(uiState.renditionState, settings) {
                uiState.renditionState.controller?.preferences = settings.toPreferences()
            }

            ReaderContent(
                bookTitle = uiState.bookTitle,
                renditionState = uiState.renditionState,
                chapters = uiState.chapters,
                positions = uiState.positions,
                onLocatorChanged = onLocatorChanged,
                onBackClick = onBack,
                onSettingsClick = { showSettings = true }
            )

            if (showSettings) {
                ModalBottomSheet(onDismissRequest = { showSettings = false }) {
                    ReaderSettings(settings = settings, onChange = onSettingsChange)
                }
            }
        }
    }
}

/**
 * Connects a real Readium rendition to the layout and renders the book area
 * along with the BottomBar navigation slider.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderContent(
    modifier: Modifier = Modifier,
    bookTitle: String = "",
    renditionState: ReflowableWebRenditionState? = null,
    chapters: List<ChapterInfo> = emptyList(),
    positions: List<Locator> = emptyList(),
    onLocatorChanged: (Locator) -> Unit = {},
    onBackClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    /** The page; call the argument on a tap that isn't on a link or a page-turn edge. */
    book: @Composable (onCenterTap: () -> Unit) -> Unit = { onCenterTap ->
        if (renditionState != null) {
            val centerTap = remember(onCenterTap) {
                object : InputListener {
                    override fun onTap(event: TapEvent, context: TapContext) = onCenterTap()
                }
            }
            // Edge taps (outer 30%) turn pages in paged mode; everything else falls through.
            ReflowableWebRendition(
                state = renditionState,
                inputListener = defaultInputListener(renditionState.controller, fallbackListener = centerTap)
            )
        }
    }
) {
    val coroutineScope = rememberCoroutineScope()
    var currentPosition by remember { mutableIntStateOf(0) }

    if (renditionState != null) {
        // Track location changes as the reader navigates or scrolls.
        LaunchedEffect(renditionState) {
            snapshotFlow { renditionState.controller?.location }
                .filterNotNull()
                .collectLatest { location ->
                    val locator = location.toLocator()
                    val pos = locator.locations.position
                    if (pos != null && pos > 0) {
                        currentPosition = (pos - 1).coerceIn(0, (positions.size - 1).coerceAtLeast(0))
                    } else if (positions.isNotEmpty()) {
                        val idx = positions.indexOfFirst { it.href == locator.href }
                        if (idx >= 0) currentPosition = idx
                    }

                    delay(1000)
                    onLocatorChanged(locator)
                }
        }
    }

    var isSearching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var barsVisible by remember { mutableStateOf(true) }

    // Bars overlay the page, so toggling them doesn't re-paginate the book.
    Box(modifier.fillMaxSize()) {
        book { barsVisible = !barsVisible }

        AnimatedVisibility(
            visible = barsVisible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            ReaderTopAppBar(
                title = bookTitle,
                onBackClick = onBackClick,
                isSearching = isSearching,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onSearchOpen = { isSearching = true },
                onSearchClose = {
                    isSearching = false
                    searchQuery = ""
                },
                onReaderSettingsClick = onSettingsClick
            )
        }

        if (chapters.isNotEmpty() && positions.isNotEmpty()) {
            AnimatedVisibility(
                visible = barsVisible,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                BottomBar(
                    chapters = chapters,
                    currentPosition = currentPosition,
                    totalPositions = positions.size,
                    onSliderEvent = { targetPos ->
                        currentPosition = targetPos
                        val targetLocator = positions.getOrNull(targetPos)
                        if (targetLocator != null && renditionState != null) {
                            coroutineScope.launch {
                                renditionState.controller?.goTo(ReflowableWebGoLocation(targetLocator))
                            }
                        }
                    }
                )
            }
        }
    }
}

// =============================================================================
// Previews
// =============================================================================

@Composable
private fun PreviewFrame(content: @Composable () -> Unit) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}

@Preview(name = "No book picked", showBackground = true)
@Composable
private fun NoBookPickedPreview() {
    PreviewFrame {
        ReaderScreenContent(
            uiState = EpubUiState.NoBookPicked,
            onPickFile = {},
            onLocatorChanged = {}
        )
    }
}

@Preview(name = "Loading", showBackground = true)
@Composable
private fun LoadingPreview() {
    PreviewFrame {
        ReaderScreenContent(
            uiState = EpubUiState.Loading,
            onPickFile = {},
            onLocatorChanged = {}
        )
    }
}

@Preview(name = "Error", showBackground = true)
@Composable
private fun ErrorPreview() {
    PreviewFrame {
        ReaderScreenContent(
            uiState = EpubUiState.Error("Could not parse EPUB: unsupported format"),
            onPickFile = {},
            onLocatorChanged = {}
        )
    }
}

@Preview(name = "Reader content with BottomBar", showBackground = true)
@Composable
private fun ReaderContentPreview() {
    val dummyUrl = Url("chapter1") ?: return
    PreviewFrame {
        ReaderContent(
            chapters = listOf(
                ChapterInfo(10, "Beginning"),
                ChapterInfo(20, "Middle"),
                ChapterInfo(50, "Convoluted End"),
            ),
            positions = List(80) { Locator(href = dummyUrl, mediaType = MediaType.HTML) },
            book = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("The book renders here")
                }
            }
        )
    }
}
