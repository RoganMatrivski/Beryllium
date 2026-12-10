@file:OptIn(ExperimentalReadiumApi::class)

package id.my.rgmtrv.beryllium.reader

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri
import android.view.ActionMode
import android.view.View
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import id.my.rgmtrv.beryllium.epub.ORNAMENT_SCRIPT_ASSET
import org.readium.r2.navigator.DecorableNavigator
import org.readium.r2.navigator.HyperlinkNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.epub.css.Color
import org.readium.r2.navigator.epub.css.RsProperties
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.util.DirectionalNavigationAdapter
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.AbsoluteUrl

/**
 * Readium's EpubNavigatorFragment inside Compose. One WebView per chapter, scrolled natively.
 * A new fragment is made per book and per link colour (Readium only takes that at creation);
 * it opens at [resumeAt] and reports itself through [onNavigator].
 */
@Composable
fun EpubNavigatorHost(
    factory: EpubNavigatorFactory,
    preferences: EpubPreferences,
    linkColor: Int,
    resumeAt: () -> Locator?,
    callbacks: BookCallbacks,
    onNavigator: (EpubNavigatorFragment?) -> Unit,
    modifier: Modifier = Modifier
) {
    val activity = LocalActivity.current as FragmentActivity
    val containerId = remember { View.generateViewId() }
    val latest by rememberUpdatedState(callbacks)
    var fragment by remember { mutableStateOf<EpubNavigatorFragment?>(null) }

    AndroidView({ FragmentContainerView(it).apply { id = containerId } }, modifier)

    DisposableEffect(factory, linkColor) {
        val fm = activity.supportFragmentManager
        val listener = object : EpubNavigatorFragment.Listener {
            override fun shouldFollowInternalLink(link: Link, context: HyperlinkNavigator.LinkContext?): Boolean {
                if (context !is HyperlinkNavigator.FootnoteContext) return true
                latest.onFootnote(context.noteContent, link.url())
                return false
            }

            override fun onExternalLinkActivated(url: AbsoluteUrl) {
                try {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, url.toString().toUri()))
                } catch (_: ActivityNotFoundException) {
                }
            }
        }
        // The menu is read when text is selected, so it always sees the latest callbacks.
        val selectionMenu = object : ActionMode.Callback {
            override fun onCreateActionMode(mode: ActionMode, menu: android.view.Menu) =
                latest.selectionMenu?.onCreateActionMode(mode, menu) ?: false
            override fun onPrepareActionMode(mode: ActionMode, menu: android.view.Menu) =
                latest.selectionMenu?.onPrepareActionMode(mode, menu) ?: false
            override fun onActionItemClicked(mode: ActionMode, item: android.view.MenuItem) =
                latest.selectionMenu?.onActionItemClicked(mode, item) ?: false
            override fun onDestroyActionMode(mode: ActionMode) {
                latest.selectionMenu?.onDestroyActionMode(mode)
            }
        }
        val navigator = factory.createFragmentFactory(
            initialLocator = resumeAt(),
            initialPreferences = preferences,
            listener = listener,
            configuration = EpubNavigatorFragment.Configuration(
                readiumCssRsProperties = RsProperties(linkColor = Color.Int(linkColor)),
                servedAssets = listOf(ORNAMENT_SCRIPT_ASSET),
                selectionActionModeCallback = selectionMenu
            )
        ).instantiate(activity.classLoader, EpubNavigatorFragment::class.java.name) as EpubNavigatorFragment

        fm.beginTransaction().replace(containerId, navigator).commitNow()

        // Edge taps turn pages in paged mode (scroll mode lets them through); the rest toggles the bars.
        navigator.addInputListener(DirectionalNavigationAdapter(navigator))
        navigator.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean {
                latest.onCenterTap()
                return true
            }
        })
        navigator.addDecorationListener(HIGHLIGHT_GROUP, object : DecorableNavigator.Listener {
            override fun onDecorationActivated(event: DecorableNavigator.OnActivatedEvent): Boolean {
                val id = event.decoration.id.toLongOrNull() ?: return false
                latest.onHighlightTap(id)
                return true
            }
        })
        fragment = navigator
        onNavigator(navigator)

        onDispose {
            fragment = null
            onNavigator(null)
            // When the activity is saving state (rotation), MainActivity drops the restored copy instead.
            if (!fm.isStateSaved && !fm.isDestroyed) fm.beginTransaction().remove(navigator).commitNow()
        }
    }

    LaunchedEffect(fragment, preferences) {
        fragment?.submitPreferences(preferences)
    }
}
