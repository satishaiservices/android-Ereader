package `in`.satishyadav.epustak.presentation.reader

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.presentation.theme.EPustakTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = EPustakTheme.palette

    var showChrome by rememberSaveable { mutableStateOf(true) }
    var showTocSheet by rememberSaveable { mutableStateOf(false) }
    var showTypographySheet by rememberSaveable { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(uiState.settings.keepScreenOn) {
        val window = (view.context as? Activity)?.window
        if (uiState.settings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        when {
            uiState.isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = palette.primary
                )
            }
            uiState.errorMessage != null && uiState.content == null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = palette.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = uiState.errorMessage ?: "Unable to open document.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.text
                    )
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = onBack) {
                        Text("Back to Library")
                    }
                }
            }
            else -> {
                val content = uiState.content
                val clickInteraction = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = clickInteraction,
                            indication = null
                        ) { showChrome = !showChrome }
                ) {
                    when (content) {
                        is ParsedBookContent.Reflowable -> {
                            ReflowableChapterView(
                                content = content,
                                chapterIndex = uiState.currentUnitIndex,
                                fontSizeSp = uiState.settings.fontSizeSp,
                                lineHeightMultiplier = uiState.settings.lineHeightMultiplier,
                                useSerif = uiState.settings.useSerifFont
                            )
                        }
                        is ParsedBookContent.PdfDocument -> {
                            PdfPageView(
                                uiState = uiState,
                                onWidthChanged = viewModel::onPdfViewportWidthChanged
                            )
                        }
                        null -> Unit
                    }
                }
            }
        }

        // Top Overlay Chrome
        AnimatedVisibility(
            visible = showChrome,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.book?.title ?: "Reader",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = palette.text
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.text
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.addBookmarkHere() }) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = "Bookmark",
                            tint = palette.primary
                        )
                    }
                    IconButton(onClick = { showTocSheet = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.List,
                            contentDescription = "Chapters and Bookmarks",
                            tint = palette.text
                        )
                    }
                    if (uiState.content is ParsedBookContent.Reflowable) {
                        IconButton(onClick = { showTypographySheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.FormatSize,
                                contentDescription = "Typography",
                                tint = palette.text
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.surface.copy(alpha = 0.96f)
                )
            )
        }

        // Bottom Navigation Chrome
        val totalUnits = when (val c = uiState.content) {
            is ParsedBookContent.Reflowable -> c.chapters.size
            is ParsedBookContent.PdfDocument -> c.pageCount
            null -> 0
        }

        AnimatedVisibility(
            visible = showChrome && totalUnits > 0,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val unitWord = if (uiState.content is ParsedBookContent.PdfDocument) "Page" else "Chapter"
            Surface(
                color = palette.surface.copy(alpha = 0.96f),
                tonalElevation = 0.dp,
                shadowElevation = if (palette.isFlatMatte) 0.dp else 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { viewModel.selectUnit(uiState.currentUnitIndex - 1) },
                        enabled = uiState.currentUnitIndex > 0
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                            contentDescription = "Previous"
                        )
                    }

                    Text(
                        text = "$unitWord ${uiState.currentUnitIndex + 1} of $totalUnits",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text
                    )

                    IconButton(
                        onClick = { viewModel.selectUnit(uiState.currentUnitIndex + 1) },
                        enabled = uiState.currentUnitIndex < totalUnits - 1
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                            contentDescription = "Next"
                        )
                    }
                }
            }
        }
    }

    if (showTocSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTocSheet = false },
            containerColor = palette.surface,
            contentColor = palette.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Contents & Bookmarks",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.text
                )
                Spacer(Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (uiState.bookmarks.isNotEmpty()) {
                        item {
                            Text(
                                text = "BOOKMARKS",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                        items(uiState.bookmarks, key = { "bm_${it.id}" }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectUnit(bm.unitIndex)
                                        showTocSheet = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.label, style = MaterialTheme.typography.titleMedium, color = palette.text)
                                    if (bm.excerpt.isNotBlank()) {
                                        Text(
                                            bm.excerpt,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteBookmark(bm.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bookmark")
                                }
                            }
                            HorizontalDivider(color = palette.border)
                        }
                    }

                    when (val content = uiState.content) {
                        is ParsedBookContent.Reflowable -> {
                            item {
                                Text(
                                    text = "CHAPTERS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                                )
                            }
                            items(content.chapters, key = { "ch_${it.index}" }) { chapter ->
                                Text(
                                    text = chapter.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (chapter.index == uiState.currentUnitIndex) palette.primary else palette.text,
                                    fontWeight = if (chapter.index == uiState.currentUnitIndex) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectUnit(chapter.index)
                                            showTocSheet = false
                                        }
                                        .padding(vertical = 10.dp)
                                )
                                HorizontalDivider(color = palette.border)
                            }
                        }
                        is ParsedBookContent.PdfDocument -> {
                            item {
                                Text(
                                    text = "PAGES (${content.pageCount})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                                )
                            }
                            items((0 until content.pageCount).toList()) { pageIdx ->
                                Text(
                                    text = "Page ${pageIdx + 1}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (pageIdx == uiState.currentUnitIndex) palette.primary else palette.text,
                                    fontWeight = if (pageIdx == uiState.currentUnitIndex) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectUnit(pageIdx)
                                            showTocSheet = false
                                        }
                                        .padding(vertical = 10.dp)
                                )
                                HorizontalDivider(color = palette.border)
                            }
                        }
                        null -> Unit
                    }
                }
            }
        }
    }

    if (showTypographySheet) {
        ModalBottomSheet(
            onDismissRequest = { showTypographySheet = false },
            containerColor = palette.surface,
            contentColor = palette.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text("Typography", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Spacer(Modifier.height(14.dp))

                Text("Font Size: ${uiState.settings.fontSizeSp.toInt()} sp", color = palette.secondaryText)
                Slider(
                    value = uiState.settings.fontSizeSp,
                    onValueChange = viewModel::updateFontSize,
                    valueRange = 13f..30f
                )

                Text(
                    "Line Spacing: ${"%.2f".format(uiState.settings.lineHeightMultiplier)}x",
                    color = palette.secondaryText
                )
                Slider(
                    value = uiState.settings.lineHeightMultiplier,
                    onValueChange = viewModel::updateLineHeight,
                    valueRange = 1.2f..2.2f
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = uiState.settings.useSerifFont,
                        onClick = { viewModel.updateUseSerif(true) },
                        label = { Text("Serif") }
                    )
                    FilterChip(
                        selected = !uiState.settings.useSerifFont,
                        onClick = { viewModel.updateUseSerif(false) },
                        label = { Text("Sans-Serif") }
                    )
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ReflowableChapterView(
    content: ParsedBookContent.Reflowable,
    chapterIndex: Int,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    useSerif: Boolean
) {
    val palette = EPustakTheme.palette
    val chapter = content.chapters.getOrNull(chapterIndex) ?: return
    val listState = rememberLazyListState()

    LaunchedEffect(chapterIndex) {
        listState.scrollToItem(0)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 84.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header_${chapter.index}") {
                Text(
                    text = chapter.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.primary,
                    fontFamily = if (useSerif) FontFamily.Serif else FontFamily.SansSerif
                )
                Spacer(Modifier.height(8.dp))
            }

            items(chapter.paragraphs) { paragraph ->
                Text(
                    text = paragraph,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * lineHeightMultiplier).sp,
                    fontFamily = if (useSerif) FontFamily.Serif else FontFamily.SansSerif,
                    color = palette.text
                )
            }
        }
    }
}

@Composable
private fun PdfPageView(
    uiState: ReaderUiState,
    onWidthChanged: (Int) -> Unit
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        val widthPx = with(density) { maxWidth.roundToPx() }
        LaunchedEffect(widthPx) {
            onWidthChanged(widthPx)
        }

        val bitmap = uiState.pdfBitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "PDF page ${uiState.currentUnitIndex + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxWidth()
                    .padding(top = 72.dp, bottom = 76.dp, start = 12.dp, end = 12.dp)
            )
        } else {
            CircularProgressIndicator(color = EPustakTheme.palette.primary)
        }
    }
}
