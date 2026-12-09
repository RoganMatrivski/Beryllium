@file:OptIn(ExperimentalReadiumApi::class)

package id.my.rgmtrv.beryllium.reader

import id.my.rgmtrv.beryllium.sync.ReadingSyncScheduler
import android.net.Uri
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType

/**
 * Stateful entry point: owns the ViewModel connection and the file picker, and
 * hands plain values down to ReaderScreenContent.
 */
@Composable
fun ReaderScreen(viewModel: EpubViewModel, onBack: () -> Unit = {}) {
    // Leaving the reader pushes this session's progress and annotations.
    val appContext = LocalContext.current.applicationContext
    DisposableEffect(Unit) { onDispose { ReadingSyncScheduler.syncNow(appContext) } }
    val uiState by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val search by viewModel.search.collectAsState()
    val annotationList by viewModel.annotations.collectAsState()
    val annotations = remember(annotationList) {
        AnnotationState(
            list = annotationList,
            toggleBookmark = viewModel::toggleBookmark,
            addHighlight = viewModel::addHighlight,
            update = viewModel::updateAnnotation,
            delete = viewModel::deleteAnnotation,
            export = viewModel::exportAnnotations
        )
    }
    var navigator by remember { mutableStateOf<EpubNavigatorFragment?>(null) }

    // Only while a book is on screen; leaving the reader lets the screen time out again.
    val view = LocalView.current
    DisposableEffect(view, settings.keepScreenOn, uiState is EpubUiState.Ready) {
        view.keepScreenOn = settings.keepScreenOn && uiState is EpubUiState.Ready
        onDispose { view.keepScreenOn = false }
    }

    // shortcut: paged mode only. In scroll mode Readium's goForward jumps a whole chapter;
    // revisit if volume keys should scroll by a screen there.
    DisposableEffect(settings.volumeKeys, settings.scroll, navigator) {
        val nav = navigator
        if (settings.volumeKeys && !settings.scroll && nav != null) {
            viewModel.pageTurner = { forward -> if (forward) nav.goForward() else nav.goBackward() }
        }
        onDispose { viewModel.pageTurner = null }
    }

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
        onSettingsChange = viewModel::updateSettings,
        search = search,
        onSearch = viewModel::search,
        onSelectResult = viewModel::selectResult,
        onStepResult = viewModel::stepResult,
        onClearSearch = viewModel::clearSearch,
        annotations = annotations,
        navigator = navigator,
        onNavigator = { navigator = it },
        resumeAt = { viewModel.resumeAt }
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
    onSettingsChange: ((ReadingSettings) -> ReadingSettings) -> Unit = {},
    search: SearchState = SearchState(),
    onSearch: (String) -> Unit = {},
    onSelectResult: (Int) -> Unit = {},
    onStepResult: (Int) -> Unit = {},
    onClearSearch: () -> Unit = {},
    annotations: AnnotationState = AnnotationState(),
    navigator: EpubNavigatorFragment? = null,
    onNavigator: (EpubNavigatorFragment?) -> Unit = {},
    resumeAt: () -> Locator? = { null }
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

            // Re-laid out live on every change, and on rotation: Auto spread depends on the window shape.
            val config = LocalConfiguration.current
            val wide = config.screenWidthDp >= 840 && config.screenWidthDp > config.screenHeightDp
            val preferences = remember(settings, wide) { settings.toPreferences(wide) }

            ReaderContent(
                bookTitle = uiState.bookTitle,
                navigatorFactory = uiState.navigatorFactory,
                navigator = navigator,
                onNavigator = onNavigator,
                preferences = preferences,
                linkColor = settings.theme().linkColor.toArgb(),
                resumeAt = resumeAt,
                chapters = uiState.chapters,
                positions = uiState.positions,
                toc = uiState.toc,
                onLocatorChanged = onLocatorChanged,
                onBackClick = onBack,
                onSettingsClick = { showSettings = true },
                search = search,
                onSearch = onSearch,
                onSelectResult = onSelectResult,
                onStepResult = onStepResult,
                onClearSearch = onClearSearch,
                annotations = annotations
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
 * Connects a real Readium rendition to the layout: the page, the overlay bars,
 * the contents drawer, search results and footnote popups.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderContent(
    modifier: Modifier = Modifier,
    bookTitle: String = "",
    navigatorFactory: EpubNavigatorFactory? = null,
    navigator: EpubNavigatorFragment? = null,
    onNavigator: (EpubNavigatorFragment?) -> Unit = {},
    preferences: EpubPreferences = EpubPreferences(),
    linkColor: Int = 0,
    resumeAt: () -> Locator? = { null },
    chapters: List<ChapterInfo> = emptyList(),
    positions: List<Locator> = emptyList(),
    toc: List<TocEntry> = emptyList(),
    onLocatorChanged: (Locator) -> Unit = {},
    onBackClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    search: SearchState = SearchState(),
    onSearch: (String) -> Unit = {},
    onSelectResult: (Int) -> Unit = {},
    onStepResult: (Int) -> Unit = {},
    onClearSearch: () -> Unit = {},
    annotations: AnnotationState = AnnotationState(),
    /** The page; it reports taps, footnotes, selections and highlight taps through [BookCallbacks]. */
    book: @Composable (BookCallbacks) -> Unit = { callbacks ->
        if (navigatorFactory != null) {
            // Paged mode keeps its own margins; scrolled text would otherwise run under the system bars.
            val insets = if (preferences.scroll == true) Modifier.windowInsetsPadding(WindowInsets.systemBars) else Modifier
            EpubNavigatorHost(navigatorFactory, preferences, linkColor, resumeAt, callbacks, onNavigator, insets)
        }
    }
) {
    val coroutineScope = rememberCoroutineScope()
    var currentPosition by remember { mutableIntStateOf(0) }
    var currentHref by remember { mutableStateOf("") }
    var currentLocator by remember { mutableStateOf<Locator?>(null) }
    val controller = navigator

    if (controller != null) {
        // Track location changes as the reader navigates or scrolls.
        LaunchedEffect(controller) {
            controller.currentLocator
                .collectLatest { locator ->
                    currentHref = locator.href.toString()
                    currentLocator = locator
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
    var topBarHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    var searchQuery by remember { mutableStateOf("") }
    var showResults by remember { mutableStateOf(false) }
    var barsVisible by remember { mutableStateOf(true) }
    var footnote by remember { mutableStateOf<Pair<String, Url>?>(null) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var drawerTab by remember { mutableIntStateOf(0) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current

    val chapterAt: (String) -> String? = { href -> toc.getOrNull(currentTocIndex(toc, href))?.title }
    val bookmarks = annotations.list.filter { !it.isHighlight }
    val highlights = annotations.list.filter { it.isHighlight }
    val isBookmarked = currentLocator?.let { here ->
        bookmarkAt(bookmarks.map { it.entity.id to it.locator.spot() }, here.spot()) != null
    }

    LaunchedEffect(controller, highlights) {
        controller ?: return@LaunchedEffect
        controller.applyDecorations(
            highlights.map { a ->
                Decoration(a.entity.id.toString(), a.locator, Decoration.Style.Highlight(HighlightColors.argb(a.entity.color)))
            },
            HIGHLIGHT_GROUP
        )
    }

    // Readium swaps the WebView's own selection menu for this one, so it carries Copy as well.
    val latestAnnotations by rememberUpdatedState(annotations)
    val selectionMenu = remember(controller) {
        controller?.let { c ->
            object : ActionMode.Callback {
                override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                    menu.add(0, MENU_HIGHLIGHT, 0, "Highlight")
                    menu.add(0, MENU_NOTE, 1, "Note")
                    menu.add(0, MENU_COPY, 2, "Copy")
                    return true
                }

                override fun onPrepareActionMode(mode: ActionMode, menu: Menu) = false

                override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
                    coroutineScope.launch {
                        val selection = c.currentSelection()
                        if (selection != null) when (item.itemId) {
                            MENU_COPY -> context.getSystemService(ClipboardManager::class.java)
                                .setPrimaryClip(ClipData.newPlainText("Selection", selection.locator.text.highlight.orEmpty()))
                            else -> {
                                // The selection carries only href + text; borrow the visible page's position for sorting and %.
                                val locator = selection.locator.let { l ->
                                    currentLocator?.takeIf { it.href == l.href }
                                        ?.let { l.copy(locations = l.locations.copy(position = it.locations.position, totalProgression = it.locations.totalProgression)) }
                                        ?: l
                                }
                                val id = latestAnnotations.addHighlight(locator, locator.text.highlight.orEmpty(), chapterAt(locator.href.toString()))
                                if (item.itemId == MENU_NOTE) editingId = id
                            }
                        }
                        c.clearSelection()
                        mode.finish() // after reading the selection: finishing first can clear it
                    }
                    return true
                }

                override fun onDestroyActionMode(mode: ActionMode) {}
            }
        }
    }

    // Jump to the selected match and highlight it; no selection clears the highlight.
    val selected = search.results.getOrNull(search.current)
    val highlightTint = MaterialTheme.colorScheme.tertiary.toArgb()
    LaunchedEffect(controller, selected) {
        controller ?: return@LaunchedEffect
        if (selected == null) {
            controller.applyDecorations(emptyList(), SEARCH_GROUP)
            return@LaunchedEffect
        }
        // Decorate first: a chapter that loads after the jump picks it up; one loading during it would miss it.
        controller.applyDecorations(
            listOf(Decoration(SEARCH_GROUP, selected, Decoration.Style.Highlight(highlightTint, isActive = true))),
            SEARCH_GROUP
        )
        controller.go(selected)
    }

    val openToc: () -> Unit = {
        drawerTab = 0
        coroutineScope.launch { drawerState.open() }
    }
    val openAnnotation: (Annotation) -> Unit = { a ->
        coroutineScope.launch {
            drawerState.close()
            barsVisible = false
            controller?.go(a.locator)
        }
    }
    val callbacks = remember(selectionMenu) {
        BookCallbacks(
            onCenterTap = { if (!isSearching) barsVisible = !barsVisible },
            onFootnote = { html, url -> footnote = html to url },
            selectionMenu = selectionMenu,
            onHighlightTap = { editingId = it }
        )
    }
    BackHandler(drawerState.isOpen) { coroutineScope.launch { drawerState.close() } }

    // Swipes stay with the page; the drawer opens from the bars and only swipes shut.
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet {
                PrimaryTabRow(selectedTabIndex = drawerTab) {
                    listOf("Contents", "Bookmarks", "Highlights").forEachIndexed { i, label ->
                        Tab(selected = drawerTab == i, onClick = { drawerTab = i }, text = { Text(label) })
                    }
                }
                when (drawerTab) {
                    0 -> TocList(
                        toc = toc,
                        currentIndex = currentTocIndex(toc, currentHref),
                        open = drawerState.targetValue == DrawerValue.Open,
                        onEntryClick = { entry ->
                            coroutineScope.launch {
                                drawerState.close()
                                barsVisible = false
                                Url(entry.href)?.let { controller?.go(Link(it)) }
                            }
                        }
                    )
                    1 -> AnnotationList(bookmarks, "No bookmarks yet. Tap the bookmark icon to add one.", openAnnotation) {
                        annotations.delete(it.entity.id)
                    }
                    else -> AnnotationList(highlights, "No highlights yet. Select text to highlight it.", openAnnotation) {
                        annotations.delete(it.entity.id)
                    }
                }
            }
        },
        modifier = modifier
    ) {
        // Bars overlay the page, so toggling them doesn't re-paginate the book.
        Box(Modifier.fillMaxSize()) {
            // Scrolled text jumps to a match's line at the very top; while searching, keep it below the bar.
            val belowBar = preferences.scroll == true && isSearching
            Box(if (belowBar) Modifier.padding(top = topBarHeight).consumeWindowInsets(WindowInsets.statusBars) else Modifier) {
                book(callbacks)
            }

            AnimatedVisibility(
                visible = barsVisible,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Column {
                    Box(Modifier.onSizeChanged { topBarHeight = with(density) { it.height.toDp() } }) {
                    ReaderTopAppBar(
                        title = bookTitle,
                        onBackClick = onBackClick,
                        isSearching = isSearching,
                        searchQuery = searchQuery,
                        onSearchQueryChange = {
                            searchQuery = it
                            if (it.isEmpty()) onClearSearch()
                        },
                        onSearchOpen = { isSearching = true },
                        onSearchClose = {
                            isSearching = false
                            searchQuery = ""
                            onClearSearch()
                        },
                        onSearchSubmit = {
                            onSearch(searchQuery)
                            showResults = true
                        },
                        onSearchNext = { onStepResult(1) },
                        onSearchPrev = { onStepResult(-1) },
                        matchLabel = search.query.takeIf { it.isNotEmpty() }?.let {
                            val n = "${search.results.size}${if (search.running) "+" else ""}"
                            if (search.current >= 0) "${search.current + 1} / $n" else n
                        },
                        onMatchLabelClick = { showResults = !showResults },
                        onTocClick = openToc,
                        isBookmarked = isBookmarked,
                        onBookmarkClick = {
                            currentLocator?.let { annotations.toggleBookmark(it, chapterAt(it.href.toString())) }
                        },
                        onExportClick = {
                            coroutineScope.launch {
                                val file = annotations.export() ?: return@launch
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", file)
                                val send = Intent(Intent.ACTION_SEND)
                                    .setType("text/markdown")
                                    .putExtra(Intent.EXTRA_STREAM, uri)
                                    .putExtra(Intent.EXTRA_SUBJECT, bookTitle)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                context.startActivity(Intent.createChooser(send, "Export annotations"))
                            }
                        },
                        onReaderSettingsClick = onSettingsClick
                    )
                    }
                    if (isSearching && showResults && search.query.isNotEmpty()) {
                        SearchResults(
                            search = search,
                            onResultClick = { i ->
                                onSelectResult(i)
                                showResults = false
                            }
                        )
                    }
                }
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
                            if (targetLocator != null && controller != null) {
                                controller.go(targetLocator)
                            }
                        },
                        onChapterClick = openToc
                    )
                }
            }
        }
    }

    editingId?.let { id ->
        annotations.list.firstOrNull { it.entity.id == id }?.let { a ->
            AnnotationSheet(a.entity, onSave = annotations.update, onDelete = { annotations.delete(id) }, onDismiss = { editingId = null })
        }
    }

    footnote?.let { (html, url) ->
        ModalBottomSheet(onDismissRequest = { footnote = null }) {
            Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
                Text(
                    AnnotatedString.fromHtml(html),
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                )
                TextButton(
                    onClick = {
                        footnote = null
                        controller?.go(Link(url))
                    },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("Go to note") }
            }
        }
    }
}

private const val SEARCH_GROUP = "search"
internal const val HIGHLIGHT_GROUP = "highlights"
private const val MENU_HIGHLIGHT = 1
private const val MENU_NOTE = 2
private const val MENU_COPY = 3

/** What the page reports back to ReaderContent. */
class BookCallbacks(
    val onCenterTap: () -> Unit = {},
    val onFootnote: (String, Url) -> Unit = { _, _ -> },
    val selectionMenu: ActionMode.Callback? = null,
    val onHighlightTap: (Long) -> Unit = {}
)

@Composable
private fun TocList(toc: List<TocEntry>, currentIndex: Int, open: Boolean, onEntryClick: (TocEntry) -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(open) {
        if (open && currentIndex >= 0) listState.scrollToItem((currentIndex - 3).coerceAtLeast(0))
    }
    LazyColumn(state = listState) {
        itemsIndexed(toc) { i, entry ->
            NavigationDrawerItem(
                label = { Text(entry.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                selected = i == currentIndex,
                onClick = { onEntryClick(entry) },
                modifier = Modifier.padding(start = 12.dp + 16.dp * entry.depth, end = 12.dp)
            )
        }
    }
}

@Composable
private fun SearchResults(search: SearchState, onResultClick: (Int) -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 8.dp).heightIn(max = 400.dp)) {
        when {
            search.error != null -> Text(search.error, Modifier.padding(16.dp))
            search.results.isEmpty() && !search.running -> Text("No matches", Modifier.padding(16.dp))
        }
        LazyColumn {
            itemsIndexed(search.results) { i, locator ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onResultClick(i) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    locator.title?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        buildAnnotatedString {
                            // Only the tail of the lead-in, so the match fits in the two lines.
                            val before = locator.text.before.orEmpty().trimStart()
                            append(if (before.length > 40) "…" + before.takeLast(40).trimStart() else before)
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(locator.text.highlight.orEmpty()) }
                            append(locator.text.after.orEmpty().trimEnd())
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            if (search.running) item {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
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
            book = { _ ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("The book renders here")
                }
            }
        )
    }
}
