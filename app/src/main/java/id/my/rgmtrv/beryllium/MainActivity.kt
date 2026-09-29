package id.my.rgmtrv.beryllium

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import android.webkit.WebView
import id.my.rgmtrv.beryllium.reader.EpubViewModel
import id.my.rgmtrv.beryllium.reader.ReaderScreen

/**
 * App entry point. Stays in the root package so the manifest entry
 * (.MainActivity) doesn't change. For now it just hosts the reader; once the
 * library screen exists, this is where you'd choose which screen to show.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: EpubViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WebView.setWebContentsDebuggingEnabled(true)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ReaderScreen(viewModel)
                }
            }
        }
    }
}
