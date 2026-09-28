package id.my.rgmtrv.beryllium.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview

/**
 * Android Studio previews for the reader screen. The Ready state (a real book)
 * can't be previewed - it needs a Readium Publication and a WebView - so the
 * layout preview below puts a placeholder where the book would be.
 */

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

@Preview(name = "Reader layout (book placeholder)", showBackground = true)
@Composable
private fun ReaderLayoutPreview() {
    PreviewFrame {
        ReaderLayout(
            onPrevious = {},
            onNext = {},
            book = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("The book renders here")
                }
            }
        )
    }
}