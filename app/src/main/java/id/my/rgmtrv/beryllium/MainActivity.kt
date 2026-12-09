package id.my.rgmtrv.beryllium

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import id.my.rgmtrv.beryllium.storage.BookDownload
import android.view.KeyEvent
import android.webkit.WebView
import androidx.fragment.app.FragmentActivity
import android.content.pm.ApplicationInfo
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import id.my.rgmtrv.beryllium.reader.theme
import id.my.rgmtrv.beryllium.ui.appColorScheme
import id.my.rgmtrv.beryllium.ui.isDark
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
class MainActivity : FragmentActivity() {

    // Activity-scoped so every screen that opens a book shares the one reader.
    private val viewModel: EpubViewModel by viewModels()

    /** Book id from a tapped "downloaded" notification, waiting to be opened. */
    private var openFromNotification by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // A reader fragment saved on rotation can't be rebuilt without its book: restore a dummy
        // and drop it; the reader screen makes a fresh one at the same spot.
        supportFragmentManager.fragmentFactory = EpubNavigatorFragment.createDummyFactory()
        super.onCreate(savedInstanceState)
        supportFragmentManager.fragments.takeIf { it.isNotEmpty() }?.let { stale ->
            supportFragmentManager.beginTransaction().apply { stale.forEach(::remove) }.commitNow()
        }

        // Not on recreation: the intent still carries the extra after rotation.
        if (savedInstanceState == null) openFromNotification = intent.getStringExtra(BookDownload.EXTRA_OPEN_BOOK)

        // Debug builds only: remote WebView inspection costs a little on every page.
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) WebView.setWebContentsDebuggingEnabled(true)

        setContent {
            // The whole app takes its colours from the reader theme.
            val settings by viewModel.settings.collectAsState()
            val theme = settings.theme()
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !theme.isDark()
                    isAppearanceLightNavigationBars = !theme.isDark()
                }
            }
            MaterialTheme(colorScheme = remember(theme) { appColorScheme(theme) }) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    LaunchedEffect(openFromNotification) {
                        val bookId = openFromNotification ?: return@LaunchedEffect
                        BookDownload.openDownloaded(applicationContext, bookId)?.let { uri ->
                            viewModel.openBook(uri, bookId)
                            nav.navigate(Reader) { launchSingleTop = true }
                        }
                        // Cleared last: changing the key earlier would cancel this effect mid-way.
                        openFromNotification = null
                    }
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(BookDownload.EXTRA_OPEN_BOOK)?.let { openFromNotification = it }
    }

    /** Volume keys turn pages while the reader has asked for them; otherwise they change the volume. */
    // Public Activity API; lint flags it only because ComponentActivity re-declares it @RestrictTo.
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val turn = viewModel.pageTurner ?: return super.dispatchKeyEvent(event)
        val forward = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> true
            KeyEvent.KEYCODE_VOLUME_UP -> false
            else -> return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) turn(forward)
        return true // consume down and up so the volume doesn't change
    }
}
