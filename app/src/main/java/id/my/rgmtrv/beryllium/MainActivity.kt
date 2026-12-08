package id.my.rgmtrv.beryllium

import android.net.Uri
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import id.my.rgmtrv.beryllium.reader.EpubViewModel
import id.my.rgmtrv.beryllium.reader.ReaderScreen
import id.my.rgmtrv.beryllium.remote.RemoteBooksScreen
import id.my.rgmtrv.beryllium.storage.ProfileFormScreen
import id.my.rgmtrv.beryllium.storage.ProfilesScreen
import kotlinx.serialization.Serializable

@Serializable object Profiles
@Serializable object ProfileForm
@Serializable data class RemoteBooks(val profileId: Long)
/** The reader shows whatever book EpubViewModel last opened, so the route has no arguments. */
@Serializable object Reader

/**
 * App entry point. Stays in the root package so the manifest entry
 * (.MainActivity) doesn't change. Hosts the nav graph.
 */
class MainActivity : ComponentActivity() {

    // Activity-scoped so every screen that opens a book shares the one reader.
    private val viewModel: EpubViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WebView.setWebContentsDebuggingEnabled(true)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    val openBook = { uri: Uri ->
                        viewModel.openBook(uri)
                        nav.navigate(Reader)
                    }
                    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                        uri?.let(openBook)
                    }

                    NavHost(nav, startDestination = Profiles) {
                        composable<Profiles> {
                            ProfilesScreen(
                                onOpenProfile = { nav.navigate(RemoteBooks(it)) },
                                onAddProfile = { nav.navigate(ProfileForm) },
                                onOpenLocalFile = { pickFile.launch(arrayOf("application/epub+zip")) }
                            )
                        }
                        composable<ProfileForm> {
                            ProfileFormScreen(onDone = { nav.popBackStack() })
                        }
                        composable<RemoteBooks> {
                            RemoteBooksScreen(
                                onBack = { nav.popBackStack() },
                                onOpenFile = { openBook(Uri.fromFile(it)) }
                            )
                        }
                        composable<Reader> {
                            ReaderScreen(viewModel, onBack = { nav.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
