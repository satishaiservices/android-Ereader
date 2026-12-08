package `in`.satishyadav.epustak.presentation.reader

import android.app.Activity
import android.graphics.BitmapFactory
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.text.input.KeyboardType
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
import `in`.satishyadav.epustak.domain.model.ThemeMode
import `in`.satishyadav.epustak.presentation.components.HighlightableSelectionContainer
import `in`.satishyadav.epustak.presentation.components.KindleDictionaryBottomCard
import `in`.satishyadav.epustak.presentation.components.KindleInteractableText
import `in`.satishyadav.epustak.presentation.components.KindleMinimalTopBar
import `in`.satishyadav.epustak.presentation.components.applyInlineHighlights
import `in`.satishyadav.epustak.presentation.components.findMatchingPdfWordBoxes
import `in`.satishyadav.epustak.presentation.components.stationaryHoldObserver
import `in`.satishyadav.epustak.presentation.theme.AnnotationPalettes
import `in`.satishyadav.epustak.presentation.theme.EPustakTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    themeMode: ThemeMode,
    onCycleThemeMode: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenFileOrFolder: () -> Unit,
    onOpenSelectTheme: () -> Unit,
    onOpenTextAndDisplaySettings: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = EPustakTheme.palette
    val snackbarHostState = remember { SnackbarHostState() }

    var showChrome by rememberSaveable { mutableStateOf(true) }
    var showGoToSheet by rememberSaveable { mutableStateOf(false) }
    var showPdfSearchSheet by rememberSaveable { mutableStateOf(false) }
    var showPdfTextSelectSheet by rememberSaveable { mutableStateOf(false) }

    var pendingTypedNoteAnchor by remember { mutableStateOf<String?>(null) }
    var typedNoteInput by remember { mutableStateOf("") }
    var goToPageInput by remember { mutableStateOf("") }
    var pdfSearchInput by rememberSaveable { mutableStateOf("") }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        if (destUri != null) {
            viewModel.exportAnnotatedPdf(destUri.toString())
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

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

    val isInkDrawActive = uiState.activePenColorId != null && uiState.activePenMode == AnnotationMode.INK_STROKE
    val isTypedNoteActive = uiState.activePenColorId != null && uiState.activePenMode == AnnotationMode.MARGIN_NOTE

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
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
                        TextButton(onClick = onHome) {
                            Text("Back to Home")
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
                    val sectionNotes = remember(uiState.annotations, uiState.currentUnitIndex) {
                        uiState.annotations.filter {
                            it.sectionIndex == uiState.currentUnitIndex && it.mode == AnnotationMode.MARGIN_NOTE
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
                                enabled = !isInkDrawActive
                            ) {
                                if (isTypedNoteActive) {
                                    pendingTypedNoteAnchor = "Section ${uiState.currentUnitIndex + 1}"
                                    typedNoteInput = ""
                                } else {
                                    showChrome = !showChrome
                                }
                            }
                    ) {
                        when (content) {
                            is ParsedBookContent.Reflowable -> {
                                ReflowableSectionView(
                                    content = content,
                                    sectionIndex = uiState.currentUnitIndex,
                                    initialScrollOffset = uiState.initialScrollOffset,
                                    highlights = sectionHighlights,
                                    sectionNotes = sectionNotes,
                                    fontSizeSp = uiState.settings.fontSizeSp,
                                    lineHeightMultiplier = uiState.settings.lineHeightMultiplier,
                                    horizontalMarginDp = uiState.settings.horizontalMarginDp,
                                    useSerif = uiState.settings.useSerifFont,
                                    isTypedNoteActive = isTypedNoteActive,
                                    onLiveScrollFraction = viewModel::updateLiveScrollFraction,
                                    onScrollSettled = viewModel::onScrollSettled,
                                    onWordHeld = viewModel::openKindleDictionaryPopup,
                                    onHighlightSelectedText = { selected ->
                                        viewModel.highlightSelectedText(uiState.currentUnitIndex, selected)
                                    },
                                    onBlockNoteTap = { snippet ->
                                        pendingTypedNoteAnchor = snippet
                                        typedNoteInput = ""
                                    }
                                )
                            }
                            is ParsedBookContent.Spreadsheet -> {
                                SpreadsheetView(
                                    content = content,
                                    activeSheetIndex = uiState.currentUnitIndex,
                                    highlights = sectionHighlights,
                                    onSelectSheet = { viewModel.selectUnit(it) },
                                    onWordHeld = viewModel::openKindleDictionaryPopup,
                                    onHighlightSelectedText = { selected ->
                                        viewModel.highlightSelectedText(uiState.currentUnitIndex, selected)
                                    }
                                )
                            }
                            is ParsedBookContent.Presentation -> {
                                PresentationSlideView(
                                    slides = content.slides,
                                    slideIndex = uiState.currentUnitIndex,
                                    highlights = sectionHighlights,
                                    fontSizeSp = uiState.settings.fontSizeSp,
                                    horizontalMarginDp = uiState.settings.horizontalMarginDp,
                                    useSerif = uiState.settings.useSerifFont,
                                    onWordHeld = viewModel::openKindleDictionaryPopup,
                                    onHighlightSelectedText = { selected ->
                                        viewModel.highlightSelectedText(uiState.currentUnitIndex, selected)
                                    }
                                )
                            }
                            is ParsedBookContent.PdfDocument -> {
                                PdfPageView(
                                    uiState = uiState,
                                    highlights = sectionHighlights,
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
                            isDrawingEnabled = isInkDrawActive,
                            activePenColorId = uiState.activePenColorId ?: 1,
                            isDark = palette.isDark,
                            onCommitStroke = { points ->
                                viewModel.saveInkStroke(
                                    sectionIndex = uiState.currentUnitIndex,
                                    colorId = uiState.activePenColorId ?: 1,
                                    strokePoints = points
                                )
                            }
                        )
                    }
                }
            }

            // Minimalist 7-Item Kindle Top Bar
            AnimatedVisibility(
                visible = showChrome || isInkDrawActive || isTypedNoteActive,
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                val safeFileTitle = uiState.book?.displayName
                    ?: uiState.book?.title
                    ?: "ePustak"

                KindleMinimalTopBar(
                    title = safeFileTitle,
                    themeMode = themeMode,
                    activePenColorId = uiState.activePenColorId,
                    activePenMode = uiState.activePenMode,
                    activeHighlightColorId = uiState.activeHighlightColorId,
                    isBookOpen = uiState.book != null,
                    isBookFavorite = uiState.book?.isFavorite == true,
                    onCycleThemeMode = onCycleThemeMode,
                    onSelectPenColor = viewModel::selectPenColor,
                    onSelectPenMode = viewModel::selectPenMode,
                    onSelectHighlightColor = viewModel::selectHighlightColor,
                    onOpenAbout = onOpenAbout,
                    onMenuHome = {
                        viewModel.flushAutoBookmark()
                        onHome()
                    },
                    onMenuOpenFileOrFolder = onOpenFileOrFolder,
                    onMenuGoTo = { showGoToSheet = true },
                    onMenuToggleFavorite = viewModel::toggleFavorite,
                    onMenuExportAnnotatedPdf = {
                        val base = (uiState.book?.title ?: "document")
                            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        exportPdfLauncher.launch("${base}_annotated.pdf")
                    },
                    onMenuUndoHighlighting = viewModel::undoHighlighting,
                    onMenuUndoComments = viewModel::undoComments,
                    onMenuSelectTheme = onOpenSelectTheme,
                    onMenuTextAndDisplaySettings = onOpenTextAndDisplaySettings
                )
            }

            // Compact Kindle-style Bottom Progress / Page Navigation Bar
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
                    shadowElevation = if (palette.isFlatMatte) 0.dp else 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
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
                                color = palette.text,
                                modifier = Modifier.clickable { showGoToSheet = true }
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
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }
    }

    // Typed Note / Comment Dialog
    pendingTypedNoteAnchor?.let { anchorText ->
        AlertDialog(
            onDismissRequest = { pendingTypedNoteAnchor = null },
            containerColor = palette.surface,
            titleContentColor = palette.text,
            textContentColor = palette.text,
            title = { Text("Add Typed Note / Comment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = anchorText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = typedNoteInput,
                        onValueChange = { typedNoteInput = it },
                        label = { Text("Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addMarginNote(
                            sectionIndex = uiState.currentUnitIndex,
                            colorId = uiState.activePenColorId ?: 1,
                            anchorText = anchorText,
                            noteText = typedNoteInput
                        )
                        pendingTypedNoteAnchor = null
                    },
                    enabled = typedNoteInput.isNotBlank()
                ) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTypedNoteAnchor = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Go To Sheet (Jump to page/chapter/sheet + Table of Contents + Highlights + Notes + PDF tools)
    if (showGoToSheet) {
        val totalUnits = when (val c = uiState.content) {
            is ParsedBookContent.Reflowable -> c.sections.size
            is ParsedBookContent.Spreadsheet -> c.sheets.size
            is ParsedBookContent.Presentation -> c.slides.size
            is ParsedBookContent.PdfDocument -> c.pageCount
            null -> 1
        }
        ModalBottomSheet(
            onDismissRequest = { showGoToSheet = false },
            containerColor = palette.surface,
            contentColor = palette.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Go To & Table of Contents", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Spacer(Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = goToPageInput,
                        onValueChange = { goToPageInput = it.filter { ch -> ch.isDigit() } },
                        modifier = Modifier.weight(1f),
                        label = { Text("Jump to # (1..$totalUnits)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = {
                            val idx = (goToPageInput.toIntOrNull() ?: 1) - 1
                            viewModel.selectUnit(idx)
                            showGoToSheet = false
                        })
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val idx = (goToPageInput.toIntOrNull() ?: 1) - 1
                            viewModel.selectUnit(idx)
                            showGoToSheet = false
                        },
                        enabled = goToPageInput.isNotBlank()
                    ) {
                        Text("Go")
                    }
                }

                if (uiState.content is ParsedBookContent.PdfDocument) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                showGoToSheet = false
                                showPdfSearchSheet = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Search PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                showGoToSheet = false
                                showPdfTextSelectSheet = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Select Text")
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (uiState.highlights.isNotEmpty()) {
                        item {
                            Text(
                                text = "HIGHLIGHTS (${uiState.highlights.size})",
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
                                        showGoToSheet = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(AnnotationPalettes.highlightColor(hl.colorId, palette.isDark))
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
                                text = "PEN STROKES & NOTES (${uiState.annotations.size})",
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
                                        showGoToSheet = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(AnnotationPalettes.penColor(note.colorId, palette.isDark))
                                )
                                Spacer(Modifier.width(10.dp))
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
                                            showGoToSheet = false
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
                                            showGoToSheet = false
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
                                            showGoToSheet = false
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
                                            showGoToSheet = false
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

    // PDF Selectable Text Sheet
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
                HighlightableSelectionContainer(
                    onHighlightSelectedText = { selected ->
                        viewModel.highlightSelectedText(uiState.currentUnitIndex, selected)
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        val pageText = uiState.pdfPageTextData?.fullText.orEmpty()
                            .ifBlank { "No extractable text found on this PDF page." }
                        val pageHighlights = uiState.highlights.filter { it.sectionIndex == uiState.currentUnitIndex }
                        val styledPageText = remember(pageText, pageHighlights, palette.isDark) {
                            applyInlineHighlights(
                                source = AnnotatedString(pageText),
                                highlights = pageHighlights,
                                resolveColor = { AnnotationPalettes.highlightColor(it, palette.isDark) }
                            )
                        }
                        KindleInteractableText(
                            text = styledPageText,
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
}

@Composable
private fun ReflowableSectionView(
    content: ParsedBookContent.Reflowable,
    sectionIndex: Int,
    initialScrollOffset: Float,
    highlights: List<Highlight>,
    sectionNotes: List<AnnotationNote>,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    horizontalMarginDp: Float,
    useSerif: Boolean,
    isTypedNoteActive: Boolean,
    onLiveScrollFraction: (Float) -> Unit,
    onScrollSettled: (Float) -> Unit,
    onWordHeld: (String) -> Unit,
    onHighlightSelectedText: (String) -> Unit,
    onBlockNoteTap: (String) -> Unit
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

    val fontFamily = if (useSerif) FontFamily.Serif else FontFamily.SansSerif
    val marginDp = horizontalMarginDp.coerceIn(8f, 48f).dp

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        HighlightableSelectionContainer(
            onHighlightSelectedText = onHighlightSelectedText
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = marginDp, end = marginDp, top = 88.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "sec_hdr_${section.index}") {
                    val headerText = remember(section.title, highlights, palette.isDark) {
                        applyInlineHighlights(
                            source = AnnotatedString(section.title),
                            highlights = highlights,
                            resolveColor = { AnnotationPalettes.highlightColor(it, palette.isDark) }
                        )
                    }
                    KindleInteractableText(
                        text = headerText,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = palette.primary,
                            fontFamily = fontFamily
                        ),
                        onWordHeld = onWordHeld
                    )
                    Spacer(Modifier.height(6.dp))
                }

                if (sectionNotes.isNotEmpty()) {
                    item(key = "sec_notes_${section.index}") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            sectionNotes.forEach { note ->
                                val badgeColor = AnnotationPalettes.penColor(note.colorId, palette.isDark)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = badgeColor.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = note.noteText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.text,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                itemsIndexed(section.blocks, key = { idx, _ -> "blk_${section.index}_$idx" }) { _, block ->
                    val blockText = when (block) {
                        is DocumentBlock.Heading -> block.text
                        is DocumentBlock.Paragraph -> block.plainText
                        is DocumentBlock.BulletList -> block.items.joinToString(" ") { runs ->
                            runs.joinToString("") { it.text }
                        }
                        is DocumentBlock.TableBlock -> block.headers.joinToString(" ")
                        is DocumentBlock.ImageBlock -> ""
                    }

                    val tapModifier = if (isTypedNoteActive && blockText.isNotBlank()) {
                        Modifier.clickable { onBlockNoteTap(blockText) }
                    } else {
                        Modifier
                    }

                    Box(modifier = Modifier.fillMaxWidth().then(tapModifier)) {
                        DocumentBlockItem(
                            block = block,
                            highlights = highlights,
                            fontSizeSp = fontSizeSp,
                            lineHeightMultiplier = lineHeightMultiplier,
                            fontFamily = fontFamily,
                            onWordHeld = onWordHeld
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
    highlights: List<Highlight>,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    fontFamily: FontFamily,
    onWordHeld: (String) -> Unit
) {
    val palette = EPustakTheme.palette

    when (block) {
        is DocumentBlock.Heading -> {
            val headingSize = (fontSizeSp + (7 - block.level).coerceIn(1, 6) * 2).sp
            val highlightedHeading = remember(block.text, highlights, palette.isDark) {
                applyInlineHighlights(
                    source = AnnotatedString(block.text),
                    highlights = highlights,
                    resolveColor = { AnnotationPalettes.highlightColor(it, palette.isDark) }
                )
            }
            KindleInteractableText(
                text = highlightedHeading,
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
            val annotated = remember(block.runs, palette.surface, highlights, palette.isDark) {
                applyInlineHighlights(
                    source = styledRunsToAnnotatedString(block.runs, palette.surface),
                    highlights = highlights,
                    resolveColor = { AnnotationPalettes.highlightColor(it, palette.isDark) }
                )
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
                        val annotated = remember(runs, palette.surface, highlights, palette.isDark) {
                            applyInlineHighlights(
                                source = styledRunsToAnnotatedString(runs, palette.surface),
                                highlights = highlights,
                                resolveColor = { AnnotationPalettes.highlightColor(it, palette.isDark) }
                            )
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
                                val highlightedCell = remember(cell, highlights, palette.isDark) {
                                    applyInlineHighlights(
                                        source = AnnotatedString(cell),
                                        highlights = highlights,
                                        resolveColor = { AnnotationPalettes.highlightColor(it, palette.isDark) }
                                    )
                                }
                                KindleInteractableText(
                                    text = highlightedCell,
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
    highlights: List<Highlight>,
    onSelectSheet: (Int) -> Unit,
    onWordHeld: (String) -> Unit,
    onHighlightSelectedText: (String) -> Unit
) {
    val palette = EPustakTheme.palette
    val sheet: SpreadsheetSheet = content.sheets.getOrNull(activeSheetIndex) ?: return
    val horizontalScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 82.dp, bottom = 60.dp)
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

        HighlightableSelectionContainer(
            onHighlightSelectedText = onHighlightSelectedText
        ) {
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
                        val headerText = remember(header, highlights, palette.isDark) {
                            applyInlineHighlights(
                                source = AnnotatedString(header.ifBlank { " " }),
                                highlights = highlights,
                                resolveColor = { AnnotationPalettes.highlightColor(it, palette.isDark) }
                            )
                        }
                        KindleInteractableText(
                            text = headerText,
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
                                val highlightedCell = remember(cellValue, highlights, palette.isDark) {
                                    applyInlineHighlights(
                                        source = AnnotatedString(cellValue),
                                        highlights = highlights,
                                        resolveColor = { AnnotationPalettes.highlightColor(it, palette.isDark) }
                                    )
                                }
                                KindleInteractableText(
                                    text = highlightedCell,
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
    highlights: List<Highlight>,
    fontSizeSp: Float,
    horizontalMarginDp: Float,
    useSerif: Boolean,
    onWordHeld: (String) -> Unit,
    onHighlightSelectedText: (String) -> Unit
) {
    val palette = EPustakTheme.palette
    val slide = slides.getOrNull(slideIndex) ?: return
    val fontFamily = if (useSerif) FontFamily.Serif else FontFamily.SansSerif
    val marginDp = horizontalMarginDp.coerceIn(8f, 48f).dp

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        HighlightableSelectionContainer(
            onHighlightSelectedText = onHighlightSelectedText
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = marginDp, end = marginDp, top = 88.dp, bottom = 88.dp),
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
                        val slideTitle = remember(slide.title, highlights, palette.isDark) {
                            applyInlineHighlights(
                                source = AnnotatedString(slide.title),
                                highlights = highlights,
                                resolveColor = { AnnotationPalettes.highlightColor(it, palette.isDark) }
                            )
                        }
                        KindleInteractableText(
                            text = slideTitle,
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
                                highlights = highlights,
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
                            val styledNotes = remember(slide.speakerNotes, highlights, palette.isDark) {
                                applyInlineHighlights(
                                    source = AnnotatedString(slide.speakerNotes),
                                    highlights = highlights,
                                    resolveColor = { AnnotationPalettes.highlightColor(it, palette.isDark) }
                                )
                            }
                            KindleInteractableText(
                                text = styledNotes,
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
    highlights: List<Highlight>,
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
                    .padding(top = 84.dp, bottom = 76.dp, start = 10.dp, end = 10.dp)
            ) {
                val wordBoxes = uiState.pdfPageTextData?.wordBoxes.orEmpty()
                val innerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val highlightedBoxes = remember(wordBoxes, highlights) {
                    findMatchingPdfWordBoxes(wordBoxes, highlights)
                }
                val isDark = EPustakTheme.palette.isDark
                Box(modifier = Modifier.fillMaxWidth()) {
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
                    if (highlightedBoxes.isNotEmpty()) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val w = size.width
                            val h = size.height
                            for ((box, colorId) in highlightedBoxes) {
                                val hlColor = AnnotationPalettes.highlightColor(colorId, isDark).copy(alpha = 0.42f)
                                val left = (box.normLeft * w).coerceIn(0f, w)
                                val top = (box.normTop * h).coerceIn(0f, h)
                                val boxW = ((box.normRight - box.normLeft) * w).coerceAtLeast(2f)
                                val boxH = ((box.normBottom - box.normTop) * h).coerceAtLeast(2f)
                                drawRect(
                                    color = hlColor,
                                    topLeft = Offset(left, top),
                                    size = Size(boxW, boxH)
                                )
                            }
                        }
                    }
                }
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
    activePenColorId: Int,
    isDark: Boolean,
    onCommitStroke: (List<NormalizedPoint>) -> Unit
) {
    val activeStroke = remember { mutableStateListOf<NormalizedPoint>() }

    val pointerModifier = if (isDrawingEnabled) {
        Modifier.pointerInput(activePenColorId) {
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
            val strokeColor = AnnotationPalettes.penColor(note.colorId, isDark).copy(alpha = 0.85f)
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
                color = AnnotationPalettes.penColor(activePenColorId, isDark).copy(alpha = 0.9f),
                style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
