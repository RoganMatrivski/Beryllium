package id.my.rgmtrv.beryllium.library

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.my.rgmtrv.beryllium.data.BookSource
import id.my.rgmtrv.beryllium.storage.DownloadProgress
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FileDownloadOff
import androidx.compose.material.icons.filled.LabelOff
import androidx.compose.material.icons.filled.NewLabel
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import id.my.rgmtrv.beryllium.data.CategoryEntity
import id.my.rgmtrv.beryllium.data.LibraryBook
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onOpenBook: (Uri, String) -> Unit,
    onOpenStorage: () -> Unit,
    viewModel: LibraryViewModel = viewModel()
) {
    val query by viewModel.query.collectAsState()
    val shown by viewModel.shown.collectAsState()
    val recent by viewModel.recent.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val profiles by viewModel.profiles.collectAsState()
    val sync by viewModel.syncProgress.collectAsState()
    val selection by viewModel.selection.collectAsState()
    val downloads by viewModel.downloads.collectAsState()
    val message by viewModel.message.collectAsState()
    val importState by viewModel.importState.collectAsState()

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.messageShown() } }
    LaunchedEffect(importState) {
        (importState as? ImportState.Error)?.let { snackbar.showSnackbar(it.message); viewModel.clearImportError() }
    }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importBook)
    }
    var showCategoryDialog by remember { mutableStateOf(false) }
    val selecting = selection.isNotEmpty()
    BackHandler(selecting) { viewModel.clearSelection() }
    BackHandler(!selecting && query.folder != null) { viewModel.updateQuery { it.copy(folder = null) } }
    val series by viewModel.series.collectAsState()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Best effort: without it the download still runs, just with no "ready" notification.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val context = LocalContext.current
    val onTap = { book: LibraryBook ->
        if (selecting) viewModel.toggleSelected(book.book.id)
        else {
            if (book.book.source is BookSource.Remote && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            viewModel.open(book) { uri, id ->
                // Left the app while it downloaded: the notification opens it instead.
                lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED).also { if (it) onOpenBook(uri, id) }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = { ModalDrawerSheet {
            SeriesDrawer(series, query.folder, sourceChoices(profiles.map { it.id to it.name }), query.source,
                onSource = { src -> viewModel.updateQuery { it.copy(source = src, folder = null) } }) { folder ->
                viewModel.updateQuery { it.copy(folder = folder) }
                scope.launch { drawer.close() }
            }
        } }
    ) {
    Scaffold(
        topBar = {
            if (selecting) {
                SelectionBar(
                    count = selection.size,
                    anyLocal = shown.any { it.book.id in selection && it.book.profileId == null },
                    categoryFilter = query.categoryId,
                    onClose = viewModel::clearSelection,
                    onFinished = { viewModel.setFinished(true) },
                    onUnread = { viewModel.setFinished(false) },
                    onCategory = { showCategoryDialog = true },
                    onRemoveFromCategory = { query.categoryId?.let(viewModel::removeFromCategory) },
                    onClearDownloads = viewModel::clearDownloads,
                    onRemove = viewModel::removeFromLibrary
                )
            } else {
                LibraryBar(
                    sort = query.sort,
                    onSort = { s -> viewModel.updateQuery { it.copy(sort = s) } },
                    title = query.folder ?: "Library",
                    onMenu = { scope.launch { drawer.open() } },
                    onShowAll = query.folder?.let { { viewModel.updateQuery { q -> q.copy(folder = null) } } },
                    listView = query.listView,
                    onToggleView = { viewModel.updateQuery { it.copy(listView = !it.listView) } },
                    onSync = viewModel::sync,
                    onStorage = onOpenStorage,
                    onDeleteCategory = query.categoryId?.let { id -> { viewModel.deleteCategory(id) } }
                )
            }
        },
        floatingActionButton = {
            if (!selecting) {
                FloatingActionButton(onClick = { pickFile.launch(arrayOf("application/epub+zip")) }) {
                    if (importState is ImportState.Importing) CircularProgressIndicator(Modifier.padding(8.dp))
                    else Icon(Icons.Default.Add, contentDescription = "Add EPUB")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyVerticalGrid(
            // Bigger covers on tablets / unfolded foldables (expanded width class).
            // List rows take the full width on phones, two side by side on tablets.
            columns = GridCells.Adaptive(
                when {
                    query.listView -> 360.dp
                    LocalConfiguration.current.screenWidthDp >= 840 -> 150.dp
                    else -> 110.dp
                }
            ),
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 8.dp)
        ) {
            val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

            sync?.let { p ->
                item(span = full) {
                    Column(Modifier.padding(8.dp)) {
                        if (p.total == 0) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else LinearProgressIndicator({ p.done / p.total.toFloat() }, Modifier.fillMaxWidth())
                        Text(
                            if (p.total == 0) "Syncing: listing books…" else "Syncing ${p.done} / ${p.total}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item(span = full) {
                OutlinedTextField(
                    value = query.search,
                    onValueChange = { s -> viewModel.updateQuery { it.copy(search = s) } },
                    placeholder = { Text("Search title or author") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.search.isNotEmpty()) IconButton(onClick = { viewModel.updateQuery { it.copy(search = "") } }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(8.dp)
                )
            }

            item(span = full) {
                Filters(query, profiles.map { it.id to it.name }, categories) { t -> viewModel.updateQuery(t) }
            }

            // Not hidden while selecting: the grid would jump and the next tap hit the wrong book.
            if (recent.isNotEmpty() && query.search.isBlank()) {
                item(span = full) {
                    Column {
                        Text("Continue reading", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
                        LazyRow {
                            items(recent, key = { it.book.id }) { book ->
                                BookTile(book, selected = book.book.id in selection, download = downloads[book.book.id],
                                    onClick = { onTap(book) }, onLongClick = { viewModel.toggleSelected(book.book.id) }, modifier = Modifier.width(110.dp))
                            }
                        }
                        Text("All books", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
                    }
                }
            }

            if (shown.isEmpty()) {
                item(span = full) {
                    Text(
                        if (query == LibraryQuery()) "No books yet. Add an EPUB, or connect a storage and sync."
                        else "No books match.",
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            items(shown, key = { it.book.id }) { book ->
                BookTile(
                    book = book,
                    selected = book.book.id in selection,
                    download = downloads[book.book.id],
                    onClick = { onTap(book) },
                    onLongClick = { viewModel.toggleSelected(book.book.id) },
                    row = query.listView
                )
            }
        }
    }
    }

    if (showCategoryDialog) {
        CategoryDialog(
            categories = categories,
            onPick = { viewModel.addToCategory(it); showCategoryDialog = false },
            onCreate = { viewModel.createCategoryAndAdd(it); showCategoryDialog = false },
            onDismiss = { showCategoryDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryBar(
    sort: SortBy,
    onSort: (SortBy) -> Unit,
    title: String,
    onMenu: () -> Unit,
    onShowAll: (() -> Unit)?,
    listView: Boolean,
    onToggleView: () -> Unit,
    onSync: () -> Unit,
    onStorage: () -> Unit,
    onDeleteCategory: (() -> Unit)?
) {
    var sortMenu by remember { mutableStateOf(false) }
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { IconButton(onClick = onMenu) { Icon(Icons.Default.Menu, contentDescription = "Series") } },
        actions = {
            onShowAll?.let {
                IconButton(onClick = it) { Icon(Icons.Default.Close, contentDescription = "Show all books") }
            }
            onDeleteCategory?.let {
                IconButton(onClick = it) { Icon(Icons.Default.DeleteSweep, contentDescription = "Delete this category") }
            }
            IconButton(onClick = onToggleView) {
                if (listView) Icon(Icons.Default.GridView, contentDescription = "Show as grid")
                else Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = "Show as list")
            }
            Box {
                IconButton(onClick = { sortMenu = true }) {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort, now ${sort.label}")
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    SortBy.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.label) },
                            leadingIcon = { if (s == sort) Icon(Icons.Default.DoneAll, contentDescription = null) },
                            onClick = { onSort(s); sortMenu = false }
                        )
                    }
                }
            }
            IconButton(onClick = onSync) { Icon(Icons.Default.Sync, contentDescription = "Sync storage") }
            IconButton(onClick = onStorage) { Icon(Icons.Default.Cloud, contentDescription = "Storage") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionBar(
    count: Int,
    anyLocal: Boolean,
    categoryFilter: Long?,
    onClose: () -> Unit,
    onFinished: () -> Unit,
    onUnread: () -> Unit,
    onCategory: () -> Unit,
    onRemoveFromCategory: () -> Unit,
    onClearDownloads: () -> Unit,
    onRemove: () -> Unit
) {
    TopAppBar(
        title = { Text("$count selected") },
        navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Cancel selection") } },
        actions = {
            IconButton(onClick = onFinished) { Icon(Icons.Default.DoneAll, contentDescription = "Mark finished") }
            IconButton(onClick = onUnread) { Icon(Icons.Default.RemoveDone, contentDescription = "Mark unread") }
            IconButton(onClick = onCategory) { Icon(Icons.Default.NewLabel, contentDescription = "Add to category") }
            if (categoryFilter != null) {
                IconButton(onClick = onRemoveFromCategory) { Icon(Icons.Default.LabelOff, contentDescription = "Remove from this category") }
            }
            IconButton(onClick = onClearDownloads) { Icon(Icons.Default.FileDownloadOff, contentDescription = "Clear downloads") }
            // Remote books would return on the next sync, so only local ones can be removed.
            IconButton(onClick = onRemove, enabled = anyLocal) {
                Icon(Icons.Default.Delete, contentDescription = "Remove local books from library")
            }
        }
    )
}

@Composable
private fun Filters(
    query: LibraryQuery,
    profiles: List<Pair<Long, String>>,
    categories: List<CategoryEntity>,
    update: ((LibraryQuery) -> LibraryQuery) -> Unit
) {
    @Composable
    fun ChipRow(content: @Composable () -> Unit) = Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }

    Column {
        ChipRow {
            sourceChoices(profiles).forEach { (label, s) ->
                FilterChip(selected = query.source == s, onClick = { update { it.copy(source = s) } }, label = { Text(label) })
            }
        }
        ChipRow {
            StatusFilter.entries.forEach { s ->
                FilterChip(selected = query.status == s, onClick = { update { it.copy(status = s) } }, label = { Text(s.label) })
            }
        }
        if (categories.isNotEmpty()) ChipRow {
            categories.forEach { c ->
                FilterChip(
                    selected = query.categoryId == c.id,
                    onClick = { update { it.copy(categoryId = if (it.categoryId == c.id) null else c.id) } },
                    label = { Text(c.name) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookTile(
    book: LibraryBook,
    selected: Boolean,
    download: DownloadProgress?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    row: Boolean = false
) {
    val progress = if (book.book.finishedAt != null) 1.0 else book.progress
    // One TalkBack stop per tile: "Title, Author, 42% read", with select as the long-press action.
    val state = when {
        download != null -> download.fraction?.let { "Downloading, ${(it * 100).toInt()}%" } ?: "Downloading"
        book.book.finishedAt != null -> "Finished"
        progress != null && progress > 0 -> "${(progress * 100).toInt()}% read"
        else -> "Unread"
    }
    val clickable = Modifier
        .combinedClickable(onClickLabel = "Open", onLongClickLabel = "Select", onClick = onClick, onLongClick = onLongClick)
        .semantics(mergeDescendants = true) { this.selected = selected; stateDescription = state }
    val cover = @Composable { m: Modifier -> BookCover(book, selected, download, m) }
    val text = @Composable {
        if (progress != null && progress > 0) {
            LinearProgressIndicator({ progress.toFloat() }, Modifier.fillMaxWidth().padding(top = 4.dp).clearAndSetSemantics {})
        }
        Text(book.book.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        book.book.author?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (row) {
        Row(modifier.then(clickable).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            cover(Modifier.width(56.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                text()
                if (progress != null && progress > 0) {
                    Text(state, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } else {
        Column(modifier.padding(8.dp).then(clickable)) { cover(Modifier.fillMaxWidth()); text() }
    }
}

@Composable
private fun BookCover(book: LibraryBook, selected: Boolean, download: DownloadProgress?, modifier: Modifier) {
        Box(
            modifier
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            val cover = book.book.coverImagePath
            if (cover != null) {
                AsyncImage(model = File(cover), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
            }
            if (download != null) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
                val fraction = download.fraction
                if (fraction != null) CircularProgressIndicator({ fraction }, color = Color.White, trackColor = Color.White.copy(alpha = 0.3f))
                else CircularProgressIndicator(color = Color.White)
            }
            if (selected) {
                Icon(
                    Icons.Default.CheckCircle, contentDescription = null, // announced via `selected`
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(50))
                )
            }
        }
}

private fun sourceChoices(profiles: List<Pair<Long, String>>): List<Pair<String, SourceFilter>> =
    listOf("All" to SourceFilter.All, "Local" to SourceFilter.Local) + profiles.map { (id, name) -> name to SourceFilter.Profile(id) }

/** Sidebar: All books, then every series with a filter field, since there can be hundreds. */
@Composable
private fun ColumnScope.SeriesDrawer(
    series: List<SeriesEntry>,
    current: String?,
    sources: List<Pair<String, SourceFilter>>,
    source: SourceFilter,
    onSource: (SourceFilter) -> Unit,
    onPick: (String?) -> Unit
) {
    var filter by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val shownSeries = remember(series, filter) { series.filter { it.name.contains(filter.trim(), ignoreCase = true) } }
    NavigationDrawerItem(
        label = { Text("All books") }, selected = current == null, onClick = { focus.clearFocus(); onPick(null) },
        icon = { Icon(Icons.AutoMirrored.Filled.LibraryBooks, contentDescription = null) },
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
    )
    Text("Series (${series.size})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp).semantics { heading() })
    // Same chips as the library: the list only shows series from the picked source.
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        sources.forEach { (label, s) -> FilterChip(selected = source == s, onClick = { onSource(s) }, label = { Text(label) }) }
    }
    OutlinedTextField(
        value = filter, onValueChange = { filter = it }, singleLine = true,
        placeholder = { Text("Find series") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    )
    LazyColumn(Modifier.fillMaxWidth()) {
        items(shownSeries, key = { it.name }) { s ->
            val state = when { s.finished -> "Finished"; s.started -> "In progress"; else -> "Unread" }
            NavigationDrawerItem(
                label = {
                    Text(
                        s.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (s.finished) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else Color.Unspecified
                    )
                },
                // A dot marks a series you're partway through.
                icon = {
                    Box(Modifier.size(8.dp).then(
                        if (s.started && !s.finished) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape) else Modifier
                    ))
                },
                badge = { Text("${s.count}") },
                selected = s.name == current,
                onClick = { focus.clearFocus(); onPick(s.name) },
                modifier = Modifier.padding(horizontal = 12.dp).semantics { stateDescription = "$state, ${s.count} books" }
            )
        }
    }
}

@Composable
private fun CategoryDialog(
    categories: List<CategoryEntity>,
    onPick: (Long) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to category") },
        text = {
            Column {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                    items(categories, key = { it.id }) { c ->
                        ListItem(headlineContent = { Text(c.name) }, modifier = Modifier.clickable { onPick(c.id) })
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("New category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank()) { Text("Create and add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
