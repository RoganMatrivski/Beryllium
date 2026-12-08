package id.my.rgmtrv.beryllium

import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import id.my.rgmtrv.beryllium.library.LibraryScreen
import id.my.rgmtrv.beryllium.storage.ProfileFormScreen
import id.my.rgmtrv.beryllium.storage.ProfilesScreen
import kotlinx.serialization.Serializable

/** [profileId] preselects that storage's filter; -1 shows every source. */
@Serializable data class Library(val profileId: Long = -1)
@Serializable object Profiles
@Serializable object ProfileForm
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
                    NavHost(nav, startDestination = Library()) {
                        composable<Library> {
                            LibraryScreen(
                                onOpenBook = { uri, bookId ->
                                    viewModel.openBook(uri, bookId)
                                    nav.navigate(Reader)
                                },
                                onOpenStorage = { nav.navigate(Profiles) }
                            )
                        }
                        composable<Profiles> {
                            ProfilesScreen(
                                onOpenProfile = { nav.navigate(Library(it)) },
                                onAddProfile = { nav.navigate(ProfileForm) },
                                onBack = { nav.popBackStack() }
                            )
                        }
                        composable<ProfileForm> {
                            ProfileFormScreen(onDone = { nav.popBackStack() })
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
