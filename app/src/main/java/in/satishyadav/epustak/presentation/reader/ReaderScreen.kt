package `in`.satishyadav.epustak.presentation.reader

import android.app.Activity
import android.graphics.BitmapFactory
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.satishyadav.epustak.core.security.NormalizedStrokeSerializer
import `in`.satishyadav.epustak.data.parser.PdfDocumentEngine
import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.AnnotationNote
import `in`.satishyadav.epustak.domain.model.DocumentBlock
import `in`.satishyadav.epustak.domain.model.Highlight
import `in`.satishyadav.epustak.domain.model.NormalizedPoint
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.model.PresentationSlide
import `in`.satishyadav.epustak.domain.model.SpreadsheetSheet
import `in`.satishyadav.epustak.domain.model.StyledRun
import `in`.satishyadav.epustak.presentation.components.KindleDictionaryBottomCard
import `in`.satishyadav.epustak.presentation.components.KindleInteractableText
import `in`.satishyadav.epustak.presentation.components.stationaryHoldObserver
import `in`.satishyadav.epustak.presentation.theme.EPustakTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

private fun annotationColorForId(colorId: Int): Color = when (colorId) {
    1 -> Color(0xFFFFD54F)
    2 -> Color(0xFF81C784)
    3 -> Color(0xFF4FC3F7)
    4 -> Color(0xFFEF9A9A)
    else -> Color(0xFFCE93D8)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var showPdfSearchSheet by rememberSaveable { mutableStateOf(false) }
    var showPdfTextSelectSheet by rememberSaveable { mutableStateOf(false) }
    var inkDrawMode by rememberSaveable { mutableStateOf(false) }
    var selectedColorId by rememberSaveable { mutableIntStateOf(1) }

    var activeBlockNote by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var marginNoteInput by remember { mutableStateOf("") }
    var pdfSearchInput by rememberSaveable { mutableStateOf("") }

    // Auto-Bookmark on ON_PAUSE and ON_STOP lifecycle events
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.flushAutoBookmark()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            viewModel.flushAutoBookmark()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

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
                val sectionInkStrokes = remember(uiState.annotations, uiState.currentUnitIndex) {
                    uiState.annotations.filter {
                        it.sectionIndex == uiState.currentUnitIndex && it.mode == AnnotationMode.INK_STROKE
                    }
                }
                val sectionHighlights = remember(uiState.highlights, uiState.currentUnitIndex) {
                    uiState.highlights.filter { it.sectionIndex == uiState.currentUnitIndex }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = clickInteraction,
                            indication = null,
                            enabled = !inkDrawMode
                        ) { showChrome = !showChrome }
                ) {
                    when (content) {
                        is ParsedBookContent.Reflowable -> {
                            ReflowableSectionView(
                                content = content,
                                sectionIndex = uiState.currentUnitIndex,
                                initialScrollOffset = uiState.initialScrollOffset,
                                highlights = sectionHighlights,
                                fontSizeSp = uiState.settings.fontSizeSp,
                                lineHeightMultiplier = uiState.settings.lineHeightMultiplier,
                                useSerif = uiState.settings.useSerifFont,
                                onLiveScrollFraction = viewModel::updateLiveScrollFraction,
                                onScrollSettled = viewModel::onScrollSettled,
                                onWordHeld = viewModel::openKindleDictionaryPopup,
                                onBlockLongMenu = { idx, snippet ->
                                    activeBlockNote = idx to snippet
                                    marginNoteInput = ""
                                }
                            )
                        }
                        is ParsedBookContent.Spreadsheet -> {
                            SpreadsheetView(
                                content = content,
                                activeSheetIndex = uiState.currentUnitIndex,
                                onSelectSheet = { viewModel.selectUnit(it) },
                                onWordHeld = viewModel::openKindleDictionaryPopup
                            )
                        }
                        is ParsedBookContent.Presentation -> {
                            PresentationSlideView(
                                slides = content.slides,
                                slideIndex = uiState.currentUnitIndex,
                                fontSizeSp = uiState.settings.fontSizeSp,
                                useSerif = uiState.settings.useSerifFont,
                                onWordHeld = viewModel::openKindleDictionaryPopup
                            )
                        }
                        is ParsedBookContent.PdfDocument -> {
                            PdfPageView(
                                uiState = uiState,
                                onWidthChanged = viewModel::onPdfViewportWidthChanged,
                                onLiveScrollFraction = viewModel::updateLiveScrollFraction,
                                onScrollSettled = viewModel::onScrollSettled,
                                onWordHeld = viewModel::openKindleDictionaryPopup
                            )
                        }
                        null -> Unit
                    }

                    // Normalized [0.0..1.0] Ink Stroke Overlay
                    InkAnnotationOverlay(
                        savedInkAnnotations = sectionInkStrokes,
                        isDrawingEnabled = inkDrawMode,
                        activeColorId = selectedColorId,
                        onCommitStroke = { points ->
                            viewModel.saveInkStroke(
                                sectionIndex = uiState.currentUnitIndex,
                                colorId = selectedColorId,
                                strokePoints = points
                            )
                        }
                    )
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
                    IconButton(onClick = {
                        viewModel.flushAutoBookmark()
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.text
                        )
                    }
                },
                actions = {
                    if (uiState.content is ParsedBookContent.PdfDocument) {
                        IconButton(onClick = { showPdfSearchSheet = true }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search PDF", tint = palette.text)
                        }
                        IconButton(onClick = { showPdfTextSelectSheet = true }) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select PDF text", tint = palette.text)
                        }
                    }
                    IconButton(onClick = { inkDrawMode = !inkDrawMode }) {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = "Toggle Ink Drawing",
                            tint = if (inkDrawMode) palette.primary else palette.text
                        )
                    }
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
                            contentDescription = "Contents & Notes",
                            tint = palette.text
                        )
                    }
                    if (uiState.content is ParsedBookContent.Reflowable ||
                        uiState.content is ParsedBookContent.Presentation
                    ) {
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

        // Ink Color Bar
        AnimatedVisibility(
            visible = inkDrawMode,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 72.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.surface.copy(alpha = 0.96f),
                shadowElevation = if (palette.isFlatMatte) 0.dp else 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ink:", style = MaterialTheme.typography.labelMedium, color = palette.text)
                    (1..5).forEach { id ->
                        val color = annotationColorForId(id)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selectedColorId == id) 2.5.dp else 1.dp,
                                    color = if (selectedColorId == id) palette.text else palette.border,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorId = id }
                        )
                    }
                    TextButton(onClick = { inkDrawMode = false }) {
                        Text("Done")
                    }
                }
            }
        }

        // Bottom Navigation / Zoom Chrome
        val totalUnits = when (val c = uiState.content) {
            is ParsedBookContent.Reflowable -> c.sections.size
            is ParsedBookContent.Spreadsheet -> c.sheets.size
            is ParsedBookContent.Presentation -> c.slides.size
            is ParsedBookContent.PdfDocument -> c.pageCount
            null -> 0
        }

        AnimatedVisibility(
            visible = showChrome && totalUnits > 0 && !uiState.kindlePopup.visible,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val unitWord = when (uiState.content) {
                is ParsedBookContent.PdfDocument -> "Page"
                is ParsedBookContent.Spreadsheet -> "Sheet"
                is ParsedBookContent.Presentation -> "Slide"
                else -> "Section"
            }
            Surface(
                color = palette.surface.copy(alpha = 0.96f),
                tonalElevation = 0.dp,
                shadowElevation = if (palette.isFlatMatte) 0.dp else 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { viewModel.selectUnit(uiState.currentUnitIndex - 1) },
                        enabled = uiState.currentUnitIndex > 0
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous")
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.content is ParsedBookContent.PdfDocument) {
                            IconButton(
                                onClick = { viewModel.setPdfZoomScale(uiState.pdfZoomScale - 0.25f) },
                                enabled = uiState.pdfZoomScale > 1.0f
                            ) {
                                Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                            }
                        }
                        Text(
                            text = "$unitWord ${uiState.currentUnitIndex + 1} of $totalUnits",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text
                        )
                        if (uiState.content is ParsedBookContent.PdfDocument) {
                            IconButton(
                                onClick = { viewModel.setPdfZoomScale(uiState.pdfZoomScale + 0.25f) },
                                enabled = uiState.pdfZoomScale < 3.0f
                            ) {
                                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
                            }
                        }
                    }

                    IconButton(
                        onClick = { viewModel.selectUnit(uiState.currentUnitIndex + 1) },
                        enabled = uiState.currentUnitIndex < totalUnits - 1
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next")
                    }
                }
            }
        }

        // 1.5-Second Stationary Hold Kindle-Style Dictionary Bottom Card
        KindleDictionaryBottomCard(
            state = uiState.kindlePopup,
            onDismiss = viewModel::dismissKindleDictionaryPopup,
            onSynonymClick = viewModel::openKindleDictionaryPopup,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    // Highlight & Margin Note Action Sheet
    activeBlockNote?.let { (blockIdx, blockSnippet) ->
        ModalBottomSheet(
            onDismissRequest = { activeBlockNote = null },
            containerColor = palette.surface,
            contentColor = palette.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text("Highlight & Margin Note", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = blockSnippet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    (1..5).forEach { id ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(annotationColorForId(id))
                                .border(1.dp, palette.border, CircleShape)
                                .clickable {
                                    viewModel.addHighlight(
                                        sectionIndex = uiState.currentUnitIndex,
                                        startOffset = blockIdx,
                                        endOffset = blockIdx + 1,
                                        selectedText = blockSnippet.take(220),
                                        colorId = id
                                    )
                                    activeBlockNote = null
                                }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = marginNoteInput,
                    onValueChange = { marginNoteInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Add margin note") },
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.addMarginNote(
                            sectionIndex = uiState.currentUnitIndex,
                            colorId = selectedColorId,
                            anchorText = blockSnippet,
                            noteText = marginNoteInput
                        )
                        activeBlockNote = null
                    },
                    enabled = marginNoteInput.isNotBlank()
                ) {
                    Text("Save Margin Note")
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // PDF Search Sheet
    if (showPdfSearchSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPdfSearchSheet = false },
            containerColor = palette.surface,
            contentColor = palette.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Search Inside PDF", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = pdfSearchInput,
                        onValueChange = { pdfSearchInput = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Enter search phrase") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.searchPdf(pdfSearchInput) })
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { viewModel.searchPdf(pdfSearchInput) }) {
                        Text("Search")
                    }
                }
                if (uiState.isSearchingPdf) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = palette.primary)
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(uiState.pdfSearchMatches) { match ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectUnit(match.pageIndex)
                                    showPdfSearchSheet = false
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = "Page ${match.pageIndex + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "…${match.snippet}…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.text
                            )
                        }
                        HorizontalDivider(color = palette.border)
                    }
                }
            }
        }
    }

    // PDF Selectable Text Sheet (via pdfbox-android)
    if (showPdfTextSelectSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPdfTextSelectSheet = false },
            containerColor = palette.surface,
            contentColor = palette.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Page ${uiState.currentUnitIndex + 1} Selectable Text",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.text
                )
                Spacer(Modifier.height(8.dp))
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        val pageText = uiState.pdfPageTextData?.fullText.orEmpty()
                            .ifBlank { "No extractable text found on this PDF page." }
                        KindleInteractableText(
                            text = AnnotatedString(pageText),
                            style = MaterialTheme.typography.bodyLarge.copy(color = palette.text),
                            onWordHeld = { word ->
                                showPdfTextSelectSheet = false
                                viewModel.openKindleDictionaryPopup(word)
                            }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // TOC, Bookmarks, Highlights, & Notes Sheet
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
                Text("Contents, Highlights & Notes", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Spacer(Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (uiState.highlights.isNotEmpty()) {
                        item {
                            Text(
                                text = "HIGHLIGHTS",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                        items(uiState.highlights, key = { "hl_${it.id}" }) { hl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectUnit(hl.sectionIndex)
                                        showTocSheet = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(annotationColorForId(hl.colorId))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = hl.selectedText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.deleteHighlight(hl.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete highlight")
                                }
                            }
                            HorizontalDivider(color = palette.border)
                        }
                    }

                    if (uiState.annotations.isNotEmpty()) {
                        item {
                            Text(
                                text = "ANNOTATIONS & INK",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
                            )
                        }
                        items(uiState.annotations, key = { "an_${it.id}" }) { note ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectUnit(note.sectionIndex)
                                        showTocSheet = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (note.mode == AnnotationMode.INK_STROKE) {
                                        "Ink drawing • Section ${note.sectionIndex + 1}"
                                    } else {
                                        note.noteText
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.deleteAnnotation(note.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete annotation")
                                }
                            }
                            HorizontalDivider(color = palette.border)
                        }
                    }

                    if (uiState.bookmarks.isNotEmpty()) {
                        item {
                            Text(
                                text = "BOOKMARKS",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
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
                                    text = "TABLE OF CONTENTS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                                )
                            }
                            items(content.tocEntries) { toc ->
                                Text(
                                    text = toc.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (toc.sectionIndex == uiState.currentUnitIndex) palette.primary else palette.text,
                                    fontWeight = if (toc.sectionIndex == uiState.currentUnitIndex) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectUnit(toc.sectionIndex)
                                            showTocSheet = false
                                        }
                                        .padding(vertical = 10.dp)
                                )
                                HorizontalDivider(color = palette.border)
                            }
                        }
                        is ParsedBookContent.Spreadsheet -> {
                            item {
                                Text(
                                    text = "SHEETS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                                )
                            }
                            itemsIndexed(content.sheets) { idx, sheet ->
                                Text(
                                    text = sheet.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (idx == uiState.currentUnitIndex) palette.primary else palette.text,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectUnit(idx)
                                            showTocSheet = false
                                        }
                                        .padding(vertical = 10.dp)
                                )
                                HorizontalDivider(color = palette.border)
                            }
                        }
                        is ParsedBookContent.Presentation -> {
                            item {
                                Text(
                                    text = "SLIDES",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                                )
                            }
                            items(content.slides, key = { "sl_${it.index}" }) { slide ->
                                Text(
                                    text = "${slide.index + 1}. ${slide.title}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (slide.index == uiState.currentUnitIndex) palette.primary else palette.text,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectUnit(slide.index)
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
private fun ReflowableSectionView(
    content: ParsedBookContent.Reflowable,
    sectionIndex: Int,
    initialScrollOffset: Float,
    highlights: List<Highlight>,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    useSerif: Boolean,
    onLiveScrollFraction: (Float) -> Unit,
    onScrollSettled: (Float) -> Unit,
    onWordHeld: (String) -> Unit,
    onBlockLongMenu: (Int, String) -> Unit
) {
    val palette = EPustakTheme.palette
    val section = content.sections.getOrNull(sectionIndex) ?: return
    val listState = rememberLazyListState()
    var restored by remember(sectionIndex) { mutableStateOf(false) }

    LaunchedEffect(sectionIndex, section.blocks.size) {
        if (!restored) {
            val totalItems = (section.blocks.size + 1).coerceAtLeast(1)
            val target = ((totalItems - 1) * initialScrollOffset.coerceIn(0f, 1f)).toInt()
                .coerceIn(0, totalItems - 1)
            listState.scrollToItem(target)
            restored = true
        }
    }

    LaunchedEffect(listState, sectionIndex) {
        val totalItems = (section.blocks.size + 1).coerceAtLeast(2)
        snapshotFlow {
            val frac = (listState.firstVisibleItemIndex.toFloat() / (totalItems - 1).toFloat()).coerceIn(0f, 1f)
            frac to listState.isScrollInProgress
        }
            .distinctUntilChanged()
            .collectLatest { (fraction, inProgress) ->
                onLiveScrollFraction(fraction)
                if (!inProgress) {
                    delay(300)
                    onScrollSettled(fraction)
                }
            }
    }

    val highlightMap = remember(highlights) { highlights.associateBy { it.startOffset } }
    val fontFamily = if (useSerif) FontFamily.Serif else FontFamily.SansSerif

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        SelectionContainer {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 84.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "sec_hdr_${section.index}") {
                    KindleInteractableText(
                        text = AnnotatedString(section.title),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = palette.primary,
                            fontFamily = fontFamily
                        ),
                        onWordHeld = onWordHeld
                    )
                    Spacer(Modifier.height(6.dp))
                }

                itemsIndexed(section.blocks, key = { idx, _ -> "blk_${section.index}_$idx" }) { idx, block ->
                    val hl = highlightMap[idx]
                    val containerModifier = if (hl != null) {
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(annotationColorForId(hl.colorId).copy(alpha = 0.24f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    } else {
                        Modifier.fillMaxWidth()
                    }

                    Box(modifier = containerModifier) {
                        DocumentBlockItem(
                            block = block,
                            fontSizeSp = fontSizeSp,
                            lineHeightMultiplier = lineHeightMultiplier,
                            fontFamily = fontFamily,
                            onWordHeld = onWordHeld,
                            onNoteTrigger = { snippet -> onBlockLongMenu(idx, snippet) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentBlockItem(
    block: DocumentBlock,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    fontFamily: FontFamily,
    onWordHeld: (String) -> Unit,
    onNoteTrigger: ((String) -> Unit)? = null
) {
    val palette = EPustakTheme.palette

    when (block) {
        is DocumentBlock.Heading -> {
            val headingSize = (fontSizeSp + (7 - block.level).coerceIn(1, 6) * 2).sp
            KindleInteractableText(
                text = AnnotatedString(block.text),
                style = TextStyle(
                    fontSize = headingSize,
                    lineHeight = headingSize * 1.25f,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    color = palette.primary
                ),
                onWordHeld = onWordHeld
            )
        }
        is DocumentBlock.Paragraph -> {
            val annotated = remember(block.runs, palette.surface) {
                styledRunsToAnnotatedString(block.runs, palette.surface)
            }
            Column {
                KindleInteractableText(
                    text = annotated,
                    style = TextStyle(
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * lineHeightMultiplier).sp,
                        fontFamily = fontFamily,
                        color = palette.text
                    ),
                    onWordHeld = onWordHeld
                )
                if (onNoteTrigger != null) {
                    Text(
                        text = "Highlight / Note",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryText.copy(alpha = 0.7f),
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable { onNoteTrigger(block.plainText) }
                    )
                }
            }
        }
        is DocumentBlock.BulletList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEach { runs ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "• ",
                            fontSize = fontSizeSp.sp,
                            color = palette.primary,
                            fontWeight = FontWeight.Bold
                        )
                        val annotated = remember(runs, palette.surface) {
                            styledRunsToAnnotatedString(runs, palette.surface)
                        }
                        KindleInteractableText(
                            text = annotated,
                            style = TextStyle(
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * lineHeightMultiplier).sp,
                                fontFamily = fontFamily,
                                color = palette.text
                            ),
                            onWordHeld = onWordHeld
                        )
                    }
                }
            }
        }
        is DocumentBlock.TableBlock -> {
            val hScroll = rememberScrollState()
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(hScroll)
                ) {
                    Row(
                        modifier = Modifier
                            .background(palette.primary.copy(alpha = 0.14f))
                            .padding(8.dp)
                    ) {
                        block.headers.forEach { h ->
                            Text(
                                text = h,
                                fontWeight = FontWeight.Bold,
                                color = palette.text,
                                modifier = Modifier
                                    .width(140.dp)
                                    .padding(end = 8.dp)
                            )
                        }
                    }
                    block.rows.forEach { row ->
                        HorizontalDivider(color = palette.border)
                        Row(modifier = Modifier.padding(8.dp)) {
                            row.forEach { cell ->
                                KindleInteractableText(
                                    text = AnnotatedString(cell),
                                    style = MaterialTheme.typography.bodyMedium.copy(color = palette.text),
                                    modifier = Modifier
                                        .width(140.dp)
                                        .padding(end = 8.dp),
                                    onWordHeld = onWordHeld
                                )
                            }
                        }
                    }
                }
            }
        }
        is DocumentBlock.ImageBlock -> {
            val imageBitmap = remember(block.imageBytes) {
                runCatching {
                    BitmapFactory.decodeByteArray(block.imageBytes, 0, block.imageBytes.size)?.asImageBitmap()
                }.getOrNull()
            }
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = block.caption.ifBlank { "Embedded document image" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }
    }
}

private fun styledRunsToAnnotatedString(runs: List<StyledRun>, codeBg: Color): AnnotatedString =
    buildAnnotatedString {
        for (run in runs) {
            withStyle(
                SpanStyle(
                    fontWeight = if (run.isBold) FontWeight.Bold else null,
                    fontStyle = if (run.isItalic) FontStyle.Italic else null,
                    fontFamily = if (run.isCode) FontFamily.Monospace else null,
                    background = if (run.isCode) codeBg else Color.Unspecified
                )
            ) {
                append(run.text)
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpreadsheetView(
    content: ParsedBookContent.Spreadsheet,
    activeSheetIndex: Int,
    onSelectSheet: (Int) -> Unit,
    onWordHeld: (String) -> Unit
) {
    val palette = EPustakTheme.palette
    val sheet: SpreadsheetSheet = content.sheets.getOrNull(activeSheetIndex) ?: return
    val horizontalScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 64.dp, bottom = 60.dp)
    ) {
        if (content.sheets.size > 1) {
            PrimaryScrollableTabRow(
                selectedTabIndex = activeSheetIndex.coerceIn(0, content.sheets.lastIndex),
                containerColor = palette.surface,
                contentColor = palette.primary
            ) {
                content.sheets.forEachIndexed { idx, s ->
                    Tab(
                        selected = idx == activeSheetIndex,
                        onClick = { onSelectSheet(idx) },
                        text = { Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }

        // Frozen Header Row + Smooth 2D Scrolling Grid
        SelectionContainer {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(horizontalScroll)
            ) {
                Row(
                    modifier = Modifier
                        .background(palette.primary.copy(alpha = 0.16f))
                        .border(1.dp, palette.border)
                        .padding(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    Text(
                        text = "#",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary,
                        modifier = Modifier.width(44.dp)
                    )
                    sheet.headers.forEach { header ->
                        KindleInteractableText(
                            text = AnnotatedString(header.ifBlank { " " }),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = palette.text
                            ),
                            modifier = Modifier
                                .width(150.dp)
                                .padding(horizontal = 6.dp),
                            onWordHeld = onWordHeld
                        )
                    }
                }

                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(sheet.rows) { rowIdx, row ->
                        Row(
                            modifier = Modifier
                                .background(
                                    if (rowIdx % 2 == 0) palette.background else palette.surface.copy(alpha = 0.55f)
                                )
                                .padding(vertical = 8.dp, horizontal = 8.dp)
                        ) {
                            Text(
                                text = "${rowIdx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondaryText,
                                modifier = Modifier.width(44.dp)
                            )
                            sheet.headers.indices.forEach { colIdx ->
                                val cellValue = row.getOrNull(colIdx).orEmpty()
                                KindleInteractableText(
                                    text = AnnotatedString(cellValue),
                                    style = MaterialTheme.typography.bodyMedium.copy(color = palette.text),
                                    modifier = Modifier
                                        .width(150.dp)
                                        .padding(horizontal = 6.dp),
                                    onWordHeld = onWordHeld
                                )
                            }
                        }
                        HorizontalDivider(color = palette.border)
                    }
                }
            }
        }
    }
}

@Composable
private fun PresentationSlideView(
    slides: List<PresentationSlide>,
    slideIndex: Int,
    fontSizeSp: Float,
    useSerif: Boolean,
    onWordHeld: (String) -> Unit
) {
    val palette = EPustakTheme.palette
    val slide = slides.getOrNull(slideIndex) ?: return
    val fontFamily = if (useSerif) FontFamily.Serif else FontFamily.SansSerif

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        SelectionContainer {
            Column(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 18.dp, top = 80.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.border),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = if (palette.isFlatMatte) 0.dp else 2.dp
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "SLIDE ${slide.index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            fontWeight = FontWeight.Bold
                        )
                        KindleInteractableText(
                            text = AnnotatedString(slide.title),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                color = palette.text,
                                fontFamily = fontFamily
                            ),
                            onWordHeld = onWordHeld
                        )
                        HorizontalDivider(color = palette.border)

                        slide.blocks.forEach { block ->
                            DocumentBlockItem(
                                block = block,
                                fontSizeSp = fontSizeSp,
                                lineHeightMultiplier = 1.45f,
                                fontFamily = fontFamily,
                                onWordHeld = onWordHeld
                            )
                        }

                        slide.images.forEach { imgBytes ->
                            val bmp = remember(imgBytes) {
                                runCatching {
                                    BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size)?.asImageBitmap()
                                }.getOrNull()
                            }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Slide image",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                    }
                }

                if (slide.speakerNotes.isNotBlank()) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.surface.copy(alpha = 0.7f)),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "SPEAKER NOTES",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            KindleInteractableText(
                                text = AnnotatedString(slide.speakerNotes),
                                style = MaterialTheme.typography.bodyMedium.copy(color = palette.secondaryText),
                                onWordHeld = onWordHeld
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageView(
    uiState: ReaderUiState,
    onWidthChanged: (Int) -> Unit,
    onLiveScrollFraction: (Float) -> Unit,
    onScrollSettled: (Float) -> Unit,
    onWordHeld: (String) -> Unit
) {
    val density = LocalDensity.current
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(uiState.currentUnitIndex, uiState.pdfBitmap) {
        if (uiState.pdfBitmap != null && vScroll.maxValue > 0) {
            val targetPx = (vScroll.maxValue * uiState.initialScrollOffset.coerceIn(0f, 1f)).toInt()
            vScroll.scrollTo(targetPx)
        }
    }

    LaunchedEffect(vScroll, uiState.currentUnitIndex) {
        snapshotFlow {
            val max = vScroll.maxValue.coerceAtLeast(1)
            val frac = (vScroll.value.toFloat() / max.toFloat()).coerceIn(0f, 1f)
            frac to vScroll.isScrollInProgress
        }
            .distinctUntilChanged()
            .collectLatest { (fraction, inProgress) ->
                onLiveScrollFraction(fraction)
                if (!inProgress) {
                    delay(300)
                    onScrollSettled(fraction)
                }
            }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(vScroll)
            .horizontalScroll(hScroll),
        contentAlignment = Alignment.Center
    ) {
        val widthPx = with(density) { maxWidth.roundToPx() }
        val targetDisplayWidthDp = (maxWidth * uiState.pdfZoomScale)
        LaunchedEffect(widthPx) {
            onWidthChanged(widthPx)
        }

        val bitmap = uiState.pdfBitmap
        if (bitmap != null) {
            BoxWithConstraints(
                modifier = Modifier
                    .width(targetDisplayWidthDp)
                    .padding(top = 72.dp, bottom = 76.dp, start = 10.dp, end = 10.dp)
            ) {
                val wordBoxes = uiState.pdfPageTextData?.wordBoxes.orEmpty()
                val innerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "PDF page ${uiState.currentUnitIndex + 1}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .stationaryHoldObserver(key = "${uiState.currentUnitIndex}:${wordBoxes.size}") { pos ->
                            val ratio = bitmap.height.toFloat() / bitmap.width.toFloat().coerceAtLeast(1f)
                            val imgH = (innerWidthPx * ratio).coerceAtLeast(1f)
                            val normX = (pos.x / innerWidthPx).coerceIn(0f, 1f)
                            val normY = (pos.y / imgH).coerceIn(0f, 1f)
                            val matchedWord = PdfDocumentEngine.findWordAtNormalizedPoint(wordBoxes, normX, normY)
                            if (!matchedWord.isNullOrBlank()) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onWordHeld(matchedWord)
                            }
                        }
                )
            }
        } else {
            CircularProgressIndicator(color = EPustakTheme.palette.primary)
        }
    }
}

@Composable
private fun InkAnnotationOverlay(
    savedInkAnnotations: List<AnnotationNote>,
    isDrawingEnabled: Boolean,
    activeColorId: Int,
    onCommitStroke: (List<NormalizedPoint>) -> Unit
) {
    val activeStroke = remember { mutableStateListOf<NormalizedPoint>() }

    val pointerModifier = if (isDrawingEnabled) {
        Modifier.pointerInput(activeColorId) {
            detectDragGestures(
                onDragStart = { startOffset ->
                    activeStroke.clear()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    activeStroke += NormalizedPoint(
                        x = (startOffset.x / w).coerceIn(0f, 1f),
                        y = (startOffset.y / h).coerceIn(0f, 1f)
                    )
                },
                onDrag = { change, _ ->
                    change.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    activeStroke += NormalizedPoint(
                        x = (change.position.x / w).coerceIn(0f, 1f),
                        y = (change.position.y / h).coerceIn(0f, 1f)
                    )
                },
                onDragEnd = {
                    val committed = activeStroke.toList()
                    activeStroke.clear()
                    onCommitStroke(committed)
                },
                onDragCancel = {
                    activeStroke.clear()
                }
            )
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .then(pointerModifier)
    ) {
        val w = size.width
        val h = size.height

        for (note in savedInkAnnotations) {
            val strokeColor = annotationColorForId(note.colorId).copy(alpha = 0.72f)
            val strokes = NormalizedStrokeSerializer.decodeStrokes(note.strokePathJson)
            for (pts in strokes) {
                if (pts.size < 2) continue
                val path = Path().apply {
                    moveTo(pts.first().x * w, pts.first().y * h)
                    for (i in 1 until pts.size) {
                        lineTo(pts[i].x * w, pts[i].y * h)
                    }
                }
                drawPath(
                    path = path,
                    color = strokeColor,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        if (activeStroke.size >= 2) {
            val activePath = Path().apply {
                moveTo(activeStroke.first().x * w, activeStroke.first().y * h)
                for (i in 1 until activeStroke.size) {
                    lineTo(activeStroke[i].x * w, activeStroke[i].y * h)
                }
            }
            drawPath(
                path = activePath,
                color = annotationColorForId(activeColorId).copy(alpha = 0.85f),
                style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
