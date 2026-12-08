package `in`.satishyadav.epustak.presentation.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.BookFormat
import `in`.satishyadav.epustak.presentation.dictionary.DictionaryScreen
import `in`.satishyadav.epustak.presentation.dictionary.DictionaryViewModel
import `in`.satishyadav.epustak.presentation.theme.EPustakTheme
import kotlin.math.roundToInt

private val SUPPORTED_MIME_TYPES = arrayOf("*/*")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    dictionaryViewModel: DictionaryViewModel,
    onOpenBook: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = EPustakTheme.palette
    val snackbarHostState = remember { SnackbarHostState() }
    var showImportMenu by remember { mutableStateOf(false) }
    var showDictionaryTab by rememberSaveable { mutableIntStateOf(0) }

    val singleDocumentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importSingleUri(uri.toString())
        }
    }

    val multiDocumentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importMultipleUris(uris.map { it.toString() })
        }
    }

    val folderTreePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.importFolderTree(treeUri.toString())
        }
    }

    LaunchedEffect(uiState.errorMessage, uiState.statusMessage) {
        val msg = uiState.errorMessage ?: uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    val selectedTabIndex = if (showDictionaryTab == 1) 3 else uiState.activeTab.ordinal

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (showDictionaryTab == 0) {
                Box {
                    ExtendedFloatingActionButton(
                        onClick = { showImportMenu = true },
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Add Books") }
                    )
                    DropdownMenu(
                        expanded = showImportMenu,
                        onDismissRequest = { showImportMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Open Single File") },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = {
                                showImportMenu = false
                                singleDocumentPicker.launch(SUPPORTED_MIME_TYPES)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Select Multiple Files") },
                            leadingIcon = { Icon(Icons.Rounded.FileCopy, contentDescription = null) },
                            onClick = {
                                showImportMenu = false
                                multiDocumentPicker.launch(SUPPORTED_MIME_TYPES)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Browse & Scan Folder") },
                            leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                            onClick = {
                                showImportMenu = false
                                folderTreePicker.launch(null)
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedVisibility(visible = uiState.isImporting) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.primary
                )
            }

            PrimaryTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = palette.surface,
                contentColor = palette.primary
            ) {
                LibraryTab.entries.forEach { tab ->
                    val label = when (tab) {
                        LibraryTab.RECENT -> "Recent"
                        LibraryTab.FAVORITES -> "Favorites (${uiState.favoriteBookCount})"
                        LibraryTab.ALL_FILES -> "All (${uiState.totalBookCount})"
                    }
                    Tab(
                        selected = showDictionaryTab == 0 && uiState.activeTab == tab,
                        onClick = {
                            showDictionaryTab = 0
                            viewModel.selectTab(tab)
                        },
                        text = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
                Tab(
                    selected = showDictionaryTab == 1,
                    onClick = { showDictionaryTab = 1 },
                    text = { Text(text = "Dictionary", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }

            if (showDictionaryTab == 1) {
                DictionaryScreen(viewModel = dictionaryViewModel)
            } else {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Search title, author, or filename") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filterFormats = listOf(
                        BookFormat.EPUB,
                        BookFormat.PDF,
                        BookFormat.DOCX,
                        BookFormat.DOC,
                        BookFormat.XLSX,
                        BookFormat.XLS,
                        BookFormat.PPTX,
                        BookFormat.PPT,
                        BookFormat.TXT,
                        BookFormat.MD,
                        BookFormat.HTML,
                        BookFormat.CSV,
                        BookFormat.RTF
                    )
                    filterFormats.forEach { format ->
                        FilterChip(
                            selected = uiState.selectedFormat == format,
                            onClick = { viewModel.onFormatSelected(format) },
                            label = { Text(format.label) }
                        )
                    }
                }

                if (uiState.books.isEmpty()) {
                    EmptyLibraryState(
                        activeTab = uiState.activeTab,
                        onPickSingle = { singleDocumentPicker.launch(SUPPORTED_MIME_TYPES) },
                        onPickFolder = { folderTreePicker.launch(null) },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val heroBook = uiState.recentHighlightBook
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 260.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 88.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (uiState.activeTab == LibraryTab.RECENT &&
                            heroBook != null &&
                            uiState.searchQuery.isBlank() &&
                            uiState.selectedFormat == null
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                ContinueReadingCard(
                                    book = heroBook,
                                    onClick = { onOpenBook(heroBook.fileHash) },
                                    onToggleFavorite = { viewModel.toggleFavorite(heroBook) }
                                )
                            }
                        }

                        items(uiState.books, key = { it.fileHash }) { book ->
                            BookCard(
                                book = book,
                                onClick = { onOpenBook(book.fileHash) },
                                onToggleFavorite = { viewModel.toggleFavorite(book) },
                                onDelete = { viewModel.removeBook(book.fileHash) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    book: Book,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val palette = EPustakTheme.palette
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(1.dp, palette.border),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (palette.isFlatMatte) 0.dp else 2.dp
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "RESUME READING",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${(book.progressPercent * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (book.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (book.isFavorite) "Remove favorite" else "Mark favorite",
                        tint = palette.primary
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${book.author} • ${book.format.label} • Pos ${book.lastPositionIndex + 1}/${book.totalPagesOrChapters}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { book.progressPercent.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = palette.primary,
                trackColor = palette.border
            )
        }
    }
}

@Composable
private fun BookCard(
    book: Book,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = EPustakTheme.palette
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(1.dp, palette.border),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (palette.isFlatMatte) 0.dp else 1.dp
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = palette.primary.copy(alpha = 0.15f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = palette.primary
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (book.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (book.isFavorite) "Unfavorite" else "Favorite",
                        tint = if (book.isFavorite) palette.primary else palette.secondaryText
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove from library",
                        tint = palette.secondaryText
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                AssistChip(
                    onClick = onClick,
                    label = { Text(book.format.label) }
                )
                Text(
                    text = "${book.lastPositionIndex + 1}/${book.totalPagesOrChapters} • ${(book.progressPercent * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.secondaryText
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    activeTab: LibraryTab,
    onPickSingle: () -> Unit,
    onPickFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EPustakTheme.palette
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (activeTab == LibraryTab.FAVORITES) Icons.Rounded.StarBorder else Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = when (activeTab) {
                    LibraryTab.FAVORITES -> "No Favorite Books Yet"
                    LibraryTab.RECENT, LibraryTab.ALL_FILES -> "Your Offline Bookshelf is Empty"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = when (activeTab) {
                    LibraryTab.FAVORITES -> "Tap the star icon on any book in Recent or All Files to pin it here."
                    else -> "Import EPUB, PDF, DOCX, DOC, XLSX, XLS, PPTX, PPT, TXT, MD, HTML, CSV, or RTF files via SAF."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText
            )
            if (activeTab != LibraryTab.FAVORITES) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "SHA-256 Deduplicated • Persistent SAF Access",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary
                    )
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onPickSingle) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pick File")
                    }
                    OutlinedButton(onClick = onPickFolder) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Folder")
                    }
                }
            }
        }
    }
}
