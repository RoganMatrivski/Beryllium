package id.my.rgmtrv.beryllium.components

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * A [ModalNavigationDrawer] that opens from the end (right) edge. Material has no end drawer,
 * so the layout direction is flipped around it and flipped back inside the sheet and content.
 * [edgeSwipe] adds a strip at the end edge (wider than the system back zone) that opens it on a swipe inward, for screens
 * whose content owns horizontal swipes (the reader turns pages with them).
 */
@Composable
fun EndDrawer(
    drawerState: DrawerState,
    drawerContent: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    gesturesEnabled: Boolean = true,
    edgeSwipe: Boolean = false,
    content: @Composable () -> Unit
) {
    val outer = LocalLayoutDirection.current
    val flipped = if (outer == LayoutDirection.Ltr) LayoutDirection.Rtl else LayoutDirection.Ltr
    val scope = rememberCoroutineScope()
    CompositionLocalProvider(LocalLayoutDirection provides flipped) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = gesturesEnabled,
            modifier = modifier,
            // The sheet stays flipped so its rounded side faces the content; what's inside reads normally.
            drawerContent = {
                ModalDrawerSheet {
                    val column = this
                    CompositionLocalProvider(LocalLayoutDirection provides outer) { column.drawerContent() }
                }
            }
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides outer) {
                Box(Modifier.fillMaxSize()) {
                    content()
                    if (edgeSwipe && drawerState.isClosed) {
                        val inward = if (outer == LayoutDirection.Ltr) -1 else 1
                        Box(
                            Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(32.dp)
                                .pointerInput(outer) {
                                    detectHorizontalDragGestures { change, dx ->
                                        if (dx * inward > 8) { change.consume(); scope.launch { drawerState.open() } }
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}
