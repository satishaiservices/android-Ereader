package `in`.satishyadav.epustak.presentation.reader

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.satishyadav.epustak.core.security.NormalizedStrokeSerializer
import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.AnnotationNote
import `in`.satishyadav.epustak.domain.model.Highlight
import `in`.satishyadav.epustak.domain.model.NormalizedPoint
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.presentation.dictionary.DictionaryEntryCard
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
    var showDictionarySheet by rememberSaveable { mutableStateOf(false) }
    var inkDrawMode by rememberSaveable { mutableStateOf(false) }
    var selectedColorId by rememberSaveable { mutableIntStateOf(1) }

    var activeParagraphAction by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var marginNoteInput by remember { mutableStateOf("") }
    var dictSearchInput by rememberSaveable { mutableStateOf("") }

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
                            ReflowableChapterView(
                                content = content,
                                chapterIndex = uiState.currentUnitIndex,
                                initialScrollOffset = uiState.initialScrollOffset,
                                highlights = sectionHighlights,
                                fontSizeSp = uiState.settings.fontSizeSp,
                                lineHeightMultiplier = uiState.settings.lineHeightMultiplier,
                                useSerif = uiState.settings.useSerifFont,
                                onLiveScrollFraction = viewModel::updateLiveScrollFraction,
                                onScrollSettled = viewModel::onScrollSettled,
                                onParagraphAction = { index, text ->
                                    activeParagraphAction = index to text
                                    marginNoteInput = ""
                                }
                            )
                        }
                        is ParsedBookContent.PdfDocument -> {
                            PdfPageView(
                                uiState = uiState,
                                onWidthChanged = viewModel::onPdfViewportWidthChanged,
                                onLiveScrollFraction = viewModel::updateLiveScrollFraction,
                                onScrollSettled = viewModel::onScrollSettled
                            )
                        }
                        null -> Unit
                    }

                    // Normalized [0.0..1.0] Ink Stroke Overlay (Portrait & Landscape consistent)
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
                    IconButton(onClick = { showDictionarySheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Offline Dictionary",
                            tint = palette.text
                        )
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
                            contentDescription = "Contents, Highlights & Notes",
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

        // Ink Color Palette Bar when Ink Mode is active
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
                        Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous")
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
                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next")
                    }
                }
            }
        }
    }

    // Paragraph Action Sheet: Highlight, Margin Note, or Quick Dictionary Word Lookup
    activeParagraphAction?.let { (paragraphIdx, paragraphText) ->
        ModalBottomSheet(
            onDismissRequest = { activeParagraphAction = null },
            containerColor = palette.surface,
            contentColor = palette.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text("Paragraph Actions", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = paragraphText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(14.dp))
                Text("Highlight Color", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                Spacer(Modifier.height(8.dp))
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
                                        startOffset = paragraphIdx,
                                        endOffset = paragraphIdx + 1,
                                        selectedText = paragraphText.take(220),
                                        colorId = id
                                    )
                                    activeParagraphAction = null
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
                            anchorText = paragraphText,
                            noteText = marginNoteInput
                        )
                        activeParagraphAction = null
                    },
                    enabled = marginNoteInput.isNotBlank()
                ) {
                    Text("Save Margin Note")
                }

                Spacer(Modifier.height(16.dp))
                Text("Tap a word to look up offline", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                Spacer(Modifier.height(6.dp))
                val sampleWords = remember(paragraphText) {
                    paragraphText.split(Regex("\\s+"))
                        .map { it.trim { ch -> !ch.isLetter() } }
                        .filter { it.length >= 3 }
                        .distinct()
                        .take(12)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sampleWords.forEach { w ->
                        AssistChip(
                            onClick = {
                                dictSearchInput = w
                                viewModel.lookupWordOffline(w)
                                activeParagraphAction = null
                                showDictionarySheet = true
                            },
                            label = { Text(w) }
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Offline Dictionary Lookup Sheet inside Reader
    if (showDictionarySheet) {
        ModalBottomSheet(
            onDismissRequest = { showDictionarySheet = false },
            containerColor = palette.surface,
            contentColor = palette.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Offline Dictionary",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.text,
                        modifier = Modifier.weight(1f)
                    )
                    uiState.dictionaryEntries.firstOrNull()?.let { first ->
                        Text(
                            text = "${first.lookupDurationMs} ms",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = dictSearchInput,
                        onValueChange = { dictSearchInput = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Enter word") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            viewModel.lookupWordOffline(dictSearchInput)
                        })
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { viewModel.lookupWordOffline(dictSearchInput) }) {
                        Text("Find")
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (uiState.dictionaryEntries.isEmpty() && uiState.dictionaryQuery.isNotBlank()) {
                        item {
                            Text(
                                text = "No entry found for \"${uiState.dictionaryQuery}\".",
                                color = palette.secondaryText
                            )
                        }
                    } else {
                        items(uiState.dictionaryEntries) { entry ->
                            DictionaryEntryCard(
                                entry = entry,
                                onSynonymClick = { syn ->
                                    dictSearchInput = syn
                                    viewModel.lookupWordOffline(syn)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // TOC, Bookmarks, Highlights, & Annotations Sheet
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
                    text = "Contents, Highlights & Notes",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.text
                )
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

@Composable
private fun ReflowableChapterView(
    content: ParsedBookContent.Reflowable,
    chapterIndex: Int,
    initialScrollOffset: Float,
    highlights: List<Highlight>,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    useSerif: Boolean,
    onLiveScrollFraction: (Float) -> Unit,
    onScrollSettled: (Float) -> Unit,
    onParagraphAction: (Int, String) -> Unit
) {
    val palette = EPustakTheme.palette
    val chapter = content.chapters.getOrNull(chapterIndex) ?: return
    val listState = rememberLazyListState()
    var restoredChapter by remember(chapterIndex) { mutableStateOf(false) }

    // Restore exact proportional scroll position when opening chapter
    LaunchedEffect(chapterIndex, chapter.paragraphs.size) {
        if (!restoredChapter) {
            val totalItems = (chapter.paragraphs.size + 1).coerceAtLeast(1)
            val targetItem = ((totalItems - 1) * initialScrollOffset.coerceIn(0f, 1f)).toInt()
                .coerceIn(0, totalItems - 1)
            listState.scrollToItem(targetItem)
            restoredChapter = true
        }
    }

    // Auto-bookmark on scroll pause (debounced)
    LaunchedEffect(listState, chapterIndex) {
        val totalItems = (chapter.paragraphs.size + 1).coerceAtLeast(2)
        snapshotFlow {
            val firstIdx = listState.firstVisibleItemIndex
            val frac = (firstIdx.toFloat() / (totalItems - 1).toFloat()).coerceIn(0f, 1f)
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

    val highlightMap = remember(highlights) {
        highlights.associateBy { it.startOffset }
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

            itemsIndexed(chapter.paragraphs, key = { idx, _ -> "p_${chapter.index}_$idx" }) { idx, paragraph ->
                val hl = highlightMap[idx]
                val bgModifier = if (hl != null) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(annotationColorForId(hl.colorId).copy(alpha = 0.24f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                } else {
                    Modifier
                }

                Text(
                    text = paragraph,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * lineHeightMultiplier).sp,
                    fontFamily = if (useSerif) FontFamily.Serif else FontFamily.SansSerif,
                    color = palette.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(bgModifier)
                        .clickable { onParagraphAction(idx, paragraph) }
                )
            }
        }
    }
}

@Composable
private fun PdfPageView(
    uiState: ReaderUiState,
    onWidthChanged: (Int) -> Unit,
    onLiveScrollFraction: (Float) -> Unit,
    onScrollSettled: (Float) -> Unit
) {
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    LaunchedEffect(uiState.currentUnitIndex, uiState.pdfBitmap) {
        if (uiState.pdfBitmap != null && scrollState.maxValue > 0) {
            val targetPx = (scrollState.maxValue * uiState.initialScrollOffset.coerceIn(0f, 1f)).toInt()
            scrollState.scrollTo(targetPx)
        }
    }

    LaunchedEffect(scrollState, uiState.currentUnitIndex) {
        snapshotFlow {
            val max = scrollState.maxValue.coerceAtLeast(1)
            val frac = (scrollState.value.toFloat() / max.toFloat()).coerceIn(0f, 1f)
            frac to scrollState.isScrollInProgress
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
            .verticalScroll(scrollState),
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
