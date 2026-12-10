package id.my.rgmtrv.beryllium.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderTopAppBar(
    title: String,
    onBackClick: () -> Unit,
    isSearching: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchOpen: () -> Unit,
    onSearchClose: () -> Unit,
    onSearchNext: () -> Unit = {},
    onSearchPrev: () -> Unit = {},
    onSearchSubmit: () -> Unit = {},
    /** e.g. "3 / 42"; tapping it toggles the results list. null hides it. */
    matchLabel: String? = null,
    onMatchLabelClick: () -> Unit = {},
    onTocClick: () -> Unit = {},
    /** Whether this page has a bookmark; null hides the button. */
    isBookmarked: Boolean? = null,
    onBookmarkClick: () -> Unit = {},
    onExportClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    onReaderSettingsClick: () -> Unit = {},
    onMoreClick: () -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    AnimatedContent(
        targetState = isSearching,
        modifier = modifier,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "topBarMode"
    ) { searching ->
        if (searching) {
            SearchTopBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                onClose = onSearchClose,
                onNext = onSearchNext,
                onPrev = onSearchPrev,
                onSubmit = onSearchSubmit,
                matchLabel = matchLabel,
                onMatchLabelClick = onMatchLabelClick,
                scrollBehavior = scrollBehavior
            )
        } else {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onReaderSettingsClick) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Reading settings"
                        )
                    }
                    Box {
                        var menuOpen by remember { mutableStateOf(false) }
                        IconButton(onClick = { menuOpen = true; onMoreClick() }) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "More"
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (isBookmarked != null) {
                                DropdownMenuItem(
                                    text = { Text(if (isBookmarked) "Remove bookmark" else "Add bookmark") },
                                    leadingIcon = {
                                        Icon(if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, contentDescription = null)
                                    },
                                    onClick = { menuOpen = false; onBookmarkClick() }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Contents") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.List, contentDescription = null) },
                                onClick = { menuOpen = false; onTocClick() }
                            )
                            DropdownMenuItem(
                                text = { Text("Find in book") },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                onClick = { menuOpen = false; onSearchOpen() }
                            )
                            DropdownMenuItem(
                                text = { Text("Export annotations") },
                                leadingIcon = { Icon(Icons.Outlined.IosShare, contentDescription = null) },
                                onClick = { menuOpen = false; onExportClick() }
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSubmit: () -> Unit,
    matchLabel: String?,
    onMatchLabelClick: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior?
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    BackHandler(onBack = onClose) // system back closes search first

    TopAppBar(
        title = {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = { Text("Find in book") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit(); focusManager.clearFocus() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
        },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close search"
                )
            }
        },
        actions = {
            if (query.isNotEmpty()) {
                if (matchLabel != null) {
                    TextButton(onClick = onMatchLabelClick) { Text(matchLabel) }
                }
                IconButton(onClick = onPrev) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous match"
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next match"
                    )
                }
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear"
                    )
                }
            }
        },
        scrollBehavior = scrollBehavior
    )
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true, name = "Normal")
@Composable
private fun ReaderTopAppBarPreview() {
    MaterialTheme {
        ReaderTopAppBar(
            title = "Chapter 1: The Beginning",
            onBackClick = {},
            isSearching = false,
            searchQuery = "",
            onSearchQueryChange = {},
            onSearchOpen = {},
            onSearchClose = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true, name = "Long title")
@Composable
private fun ReaderTopAppBarLongTitlePreview() {
    MaterialTheme {
        ReaderTopAppBar(
            title = "Reborn as a Space Mercenary - I Woke Up Piloting the Strongest Starship!",
            onBackClick = {},
            isSearching = false,
            searchQuery = "",
            onSearchQueryChange = {},
            onSearchOpen = {},
            onSearchClose = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true, name = "Search - empty")
@Composable
private fun ReaderTopAppBarSearchEmptyPreview() {
    MaterialTheme {
        ReaderTopAppBar(
            title = "Chapter 1: The Beginning",
            onBackClick = {},
            isSearching = true,
            searchQuery = "",
            onSearchQueryChange = {},
            onSearchOpen = {},
            onSearchClose = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true, name = "Search - with query")
@Composable
private fun ReaderTopAppBarSearchQueryPreview() {
    MaterialTheme {
        ReaderTopAppBar(
            title = "Chapter 1: The Beginning",
            onBackClick = {},
            isSearching = true,
            searchQuery = "starship",
            onSearchQueryChange = {},
            onSearchOpen = {},
            onSearchClose = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true, name = "Interactive")
@Composable
private fun ReaderTopAppBarInteractivePreview() {
    MaterialTheme {
        var isSearching by remember { mutableStateOf(false) }
        var query by remember { mutableStateOf("") }

        ReaderTopAppBar(
            title = "Chapter 1: The Beginning",
            onBackClick = {},
            isSearching = isSearching,
            searchQuery = query,
            onSearchQueryChange = { query = it },
            onSearchOpen = { isSearching = true },
            onSearchClose = {
                isSearching = false
                query = ""
            }
        )
    }
}