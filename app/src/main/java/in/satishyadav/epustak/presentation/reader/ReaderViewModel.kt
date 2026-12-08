package `in`.satishyadav.epustak.presentation.reader

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.satishyadav.epustak.core.security.NormalizedStrokeSerializer
import `in`.satishyadav.epustak.data.repository.BookRepositoryImpl
import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.AnnotationNote
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.Bookmark
import `in`.satishyadav.epustak.domain.model.DictionaryEntry
import `in`.satishyadav.epustak.domain.model.Highlight
import `in`.satishyadav.epustak.domain.model.NormalizedPoint
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.model.PdfPageTextData
import `in`.satishyadav.epustak.domain.model.PdfSearchMatch
import `in`.satishyadav.epustak.domain.model.ReaderSettings
import `in`.satishyadav.epustak.domain.repository.DictionaryRepository
import `in`.satishyadav.epustak.domain.repository.PreferencesRepository
import `in`.satishyadav.epustak.domain.usecase.OpenBookContentUseCase
import `in`.satishyadav.epustak.domain.usecase.UpdateReadingProgressUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class KindleDictionaryPopupState(
    val visible: Boolean = false,
    val queryWord: String = "",
    val entries: List<DictionaryEntry> = emptyList(),
    val isLoading: Boolean = false
)

data class ReaderUiState(
    val book: Book? = null,
    val content: ParsedBookContent? = null,
    val bookmarks: List<Bookmark> = emptyList(),
    val highlights: List<Highlight> = emptyList(),
    val annotations: List<AnnotationNote> = emptyList(),
    val settings: ReaderSettings = ReaderSettings(),
    val currentUnitIndex: Int = 0,
    val initialScrollOffset: Float = 0f,
    val pdfBitmap: Bitmap? = null,
    val pdfZoomScale: Float = 1.0f,
    val pdfPageTextData: PdfPageTextData? = null,
    val pdfSearchMatches: List<PdfSearchMatch> = emptyList(),
    val isSearchingPdf: Boolean = false,
    val activePenColorId: Int? = null,
    val activePenMode: AnnotationMode = AnnotationMode.INK_STROKE,
    val activeHighlightColorId: Int = 1,
    val kindlePopup: KindleDictionaryPopupState = KindleDictionaryPopupState(),
    val statusMessage: String? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class ReaderViewModel(
    private val fileHash: String,
    private val appScope: CoroutineScope,
    private val bookRepository: BookRepositoryImpl,
    private val preferencesRepository: PreferencesRepository,
    private val dictionaryRepository: DictionaryRepository,
    private val openBookContentUseCase: OpenBookContentUseCase,
    private val updateReadingProgressUseCase: UpdateReadingProgressUseCase
) : ViewModel() {

    private val parsedContent = MutableStateFlow<ParsedBookContent?>(null)
    private val currentUnitIndex = MutableStateFlow(0)
    private val initialScrollOffset = MutableStateFlow(0f)
    private val pdfBitmap = MutableStateFlow<Bitmap?>(null)
    private val pdfZoomScale = MutableStateFlow(1.0f)
    private val pdfPageTextData = MutableStateFlow<PdfPageTextData?>(null)
    private val pdfSearchState = MutableStateFlow<Pair<Boolean, List<PdfSearchMatch>>>(false to emptyList())
    private val activePenColorId = MutableStateFlow<Int?>(null)
    private val activePenMode = MutableStateFlow(AnnotationMode.INK_STROKE)
    private val activeHighlightColorId = MutableStateFlow(1)
    private val kindlePopup = MutableStateFlow(KindleDictionaryPopupState())
    private val statusMessage = MutableStateFlow<String?>(null)
    private val isLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)

    private var currentScrollFraction: Float = 0f
    private var totalUnitsCount: Int = 1
    private var lastPdfScreenWidthPx: Int = 1080
    private var hasLoadedBook: Boolean = false

    val uiState: StateFlow<ReaderUiState> = combine(
        bookRepository.observeBook(fileHash),
        combine(
            bookRepository.observeBookmarks(fileHash),
            bookRepository.observeHighlights(fileHash),
            bookRepository.observeAnnotations(fileHash)
        ) { bm, hl, an -> Triple(bm, hl, an) },
        preferencesRepository.settings,
        combine(parsedContent, currentUnitIndex, initialScrollOffset) { c, idx, scroll ->
            Triple(c, idx, scroll)
        },
        combine(
            combine(pdfBitmap, pdfZoomScale, pdfPageTextData, pdfSearchState) { bmp, zoom, pageText, search ->
                PdfUiBundle(bmp, zoom, pageText, search)
            },
            combine(activePenColorId, activePenMode, activeHighlightColorId) { penC, penM, hlC ->
                Triple(penC, penM, hlC)
            },
            kindlePopup,
            combine(statusMessage, isLoading, errorMessage) { msg, loading, err ->
                Triple(msg, loading, err)
            }
        ) { pdfBundle, tools, popup, statusTriple ->
            StatusBundle(pdfBundle, tools, popup, statusTriple.first, statusTriple.second, statusTriple.third)
        }
    ) { book, metaTriple, settings, contentTriple, statusBundle ->
        ReaderUiState(
            book = book,
            content = contentTriple.first,
            bookmarks = metaTriple.first,
            highlights = metaTriple.second,
            annotations = metaTriple.third,
            settings = settings,
            currentUnitIndex = contentTriple.second,
            initialScrollOffset = contentTriple.third,
            pdfBitmap = statusBundle.pdf.bitmap,
            pdfZoomScale = statusBundle.pdf.zoomScale,
            pdfPageTextData = statusBundle.pdf.pageTextData,
            pdfSearchMatches = statusBundle.pdf.search.second,
            isSearchingPdf = statusBundle.pdf.search.first,
            activePenColorId = statusBundle.tools.first,
            activePenMode = statusBundle.tools.second,
            activeHighlightColorId = statusBundle.tools.third,
            kindlePopup = statusBundle.popup,
            statusMessage = statusBundle.statusMessage,
            isLoading = statusBundle.isLoading,
            errorMessage = statusBundle.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReaderUiState()
    )

    private data class PdfUiBundle(
        val bitmap: Bitmap?,
        val zoomScale: Float,
        val pageTextData: PdfPageTextData?,
        val search: Pair<Boolean, List<PdfSearchMatch>>
    )

    private data class StatusBundle(
        val pdf: PdfUiBundle,
        val tools: Triple<Int?, AnnotationMode, Int>,
        val popup: KindleDictionaryPopupState,
        val statusMessage: String?,
        val isLoading: Boolean,
        val errorMessage: String?
    )

    init {
        loadBook()
    }

    private fun loadBook() {
        viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null

            val book = bookRepository.observeBook(fileHash).firstOrNull()
            if (book == null) {
                errorMessage.value = "Book record not found in local library."
                isLoading.value = false
                return@launch
            }

            currentUnitIndex.value = book.lastPositionIndex.coerceAtLeast(0)
            currentScrollFraction = book.lastScrollOffset.coerceIn(0f, 1f)
            initialScrollOffset.value = currentScrollFraction

            openBookContentUseCase(book)
                .onSuccess { content ->
                    parsedContent.value = content
                    totalUnitsCount = when (content) {
                        is ParsedBookContent.Reflowable -> content.sections.size.coerceAtLeast(1)
                        is ParsedBookContent.Spreadsheet -> content.sheets.size.coerceAtLeast(1)
                        is ParsedBookContent.Presentation -> content.slides.size.coerceAtLeast(1)
                        is ParsedBookContent.PdfDocument -> content.pageCount.coerceAtLeast(1)
                    }
                    val safeIndex = book.lastPositionIndex.coerceIn(0, totalUnitsCount - 1)
                    currentUnitIndex.value = safeIndex
                    hasLoadedBook = true
                    if (content is ParsedBookContent.PdfDocument) {
                        loadPdfPage(content.uriString, safeIndex, lastPdfScreenWidthPx, pdfZoomScale.value)
                    }
                }
                .onFailure { throwable ->
                    errorMessage.value = throwable.message ?: "Failed to parse document safely."
                }

            isLoading.value = false
        }
    }

    fun selectPenColor(colorId: Int?) {
        activePenColorId.value = colorId
    }

    fun selectPenMode(mode: AnnotationMode) {
        activePenMode.value = mode
        if (activePenColorId.value == null) {
            activePenColorId.value = 1
        }
    }

    fun selectHighlightColor(colorId: Int) {
        activeHighlightColorId.value = colorId.coerceIn(1, 5)
        activePenColorId.value = null
    }

    fun toggleFavorite() {
        val currentBook = uiState.value.book ?: return
        viewModelScope.launch {
            val next = !currentBook.isFavorite
            bookRepository.setFavorite(currentBook.fileHash, next)
            statusMessage.value = if (next) "Marked as Favourite" else "Removed from Favourites"
        }
    }

    fun undoHighlighting() {
        viewModelScope.launch {
            bookRepository.clearAllHighlights(fileHash)
            statusMessage.value = "All highlights cleared for this file"
        }
    }

    fun undoComments() {
        viewModelScope.launch {
            bookRepository.clearAllAnnotations(fileHash)
            statusMessage.value = "All pen strokes and notes cleared for this file"
        }
    }

    fun exportAnnotatedPdf(outputUriString: String) {
        val book = uiState.value.book ?: return
        val content = uiState.value.content ?: return
        val highlights = uiState.value.highlights
        val annotations = uiState.value.annotations
        viewModelScope.launch {
            statusMessage.value = "Exporting annotated PDF..."
            bookRepository.exportAnnotatedPdf(
                book = book,
                content = content,
                highlights = highlights,
                annotations = annotations,
                outputUriString = outputUriString
            ).onSuccess {
                statusMessage.value = "Exported annotated PDF copy successfully"
            }.onFailure { err ->
                statusMessage.value = err.message ?: "PDF export failed"
            }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun selectUnit(index: Int, resetScroll: Boolean = true) {
        val content = parsedContent.value ?: return
        val total = totalUnitsCount.coerceAtLeast(1)
        val safeIndex = index.coerceIn(0, total - 1)
        currentUnitIndex.value = safeIndex
        if (resetScroll) {
            currentScrollFraction = 0f
            initialScrollOffset.value = 0f
        }

        if (content is ParsedBookContent.PdfDocument) {
            loadPdfPage(content.uriString, safeIndex, lastPdfScreenWidthPx, pdfZoomScale.value)
        }

        persistAutoBookmark(safeIndex, currentScrollFraction, total)
    }

    fun setPdfZoomScale(zoom: Float) {
        val clamped = zoom.coerceIn(1.0f, 3.0f)
        if (kotlin.math.abs(clamped - pdfZoomScale.value) < 0.05f) return
        pdfZoomScale.value = clamped
        val content = parsedContent.value as? ParsedBookContent.PdfDocument ?: return
        viewModelScope.launch {
            bookRepository.renderPdfTile(
                fileHash = fileHash,
                uriString = content.uriString,
                pageIndex = currentUnitIndex.value,
                screenWidthPx = lastPdfScreenWidthPx,
                zoomScale = clamped
            ).onSuccess { bmp -> pdfBitmap.value = bmp }
        }
    }

    fun onPdfViewportWidthChanged(widthPx: Int) {
        val clamped = widthPx.coerceIn(480, 2200)
        if (kotlin.math.abs(clamped - lastPdfScreenWidthPx) > 100) {
            lastPdfScreenWidthPx = clamped
            val content = parsedContent.value as? ParsedBookContent.PdfDocument ?: return
            loadPdfPage(content.uriString, currentUnitIndex.value, clamped, pdfZoomScale.value)
        }
    }

    private fun loadPdfPage(uriString: String, pageIndex: Int, widthPx: Int, zoomScale: Float) {
        viewModelScope.launch {
            bookRepository.renderPdfTile(fileHash, uriString, pageIndex, widthPx, zoomScale)
                .onSuccess { bmp -> pdfBitmap.value = bmp }
                .onFailure { err -> errorMessage.value = err.message }
        }
        viewModelScope.launch {
            bookRepository.extractPdfPageText(uriString, pageIndex)
                .onSuccess { data -> pdfPageTextData.value = data }
        }
    }

    fun searchPdf(query: String) {
        val content = parsedContent.value as? ParsedBookContent.PdfDocument ?: return
        viewModelScope.launch {
            pdfSearchState.value = true to emptyList()
            bookRepository.searchPdfText(content.uriString, query)
                .onSuccess { matches -> pdfSearchState.value = false to matches }
                .onFailure { pdfSearchState.value = false to emptyList() }
        }
    }

    fun onScrollSettled(scrollFraction: Float) {
        if (!hasLoadedBook) return
        val clamped = scrollFraction.coerceIn(0f, 1f)
        currentScrollFraction = clamped
        persistAutoBookmark(currentUnitIndex.value, clamped, totalUnitsCount)
    }

    fun updateLiveScrollFraction(scrollFraction: Float) {
        currentScrollFraction = scrollFraction.coerceIn(0f, 1f)
    }

    fun flushAutoBookmark() {
        if (!hasLoadedBook) return
        persistAutoBookmark(currentUnitIndex.value, currentScrollFraction, totalUnitsCount)
    }

    private fun persistAutoBookmark(positionIndex: Int, scrollOffset: Float, totalUnits: Int) {
        appScope.launch(NonCancellable) {
            updateReadingProgressUseCase(
                fileHash = fileHash,
                positionIndex = positionIndex,
                scrollOffset = scrollOffset,
                totalUnits = totalUnits
            )
        }
    }

    fun openKindleDictionaryPopup(rawWord: String) {
        val cleaned = rawWord.trim { !it.isLetterOrDigit() && it != '-' }
        if (cleaned.isEmpty()) return
        kindlePopup.value = KindleDictionaryPopupState(
            visible = true,
            queryWord = cleaned,
            isLoading = true
        )
        viewModelScope.launch {
            dictionaryRepository.lookup(cleaned)
                .onSuccess { entries ->
                    kindlePopup.value = KindleDictionaryPopupState(
                        visible = true,
                        queryWord = cleaned,
                        entries = entries,
                        isLoading = false
                    )
                }
                .onFailure {
                    kindlePopup.value = KindleDictionaryPopupState(
                        visible = true,
                        queryWord = cleaned,
                        entries = emptyList(),
                        isLoading = false
                    )
                }
        }
    }

    fun dismissKindleDictionaryPopup() {
        kindlePopup.value = KindleDictionaryPopupState(visible = false)
    }

    fun addHighlight(sectionIndex: Int, startOffset: Int, endOffset: Int, selectedText: String, colorId: Int) {
        viewModelScope.launch {
            bookRepository.addHighlight(fileHash, sectionIndex, startOffset, endOffset, selectedText, colorId)
        }
    }

    fun highlightSelectedText(sectionIndex: Int, selectedText: String) {
        val cleaned = selectedText.trim()
        if (cleaned.isEmpty()) return
        addHighlight(
            sectionIndex = sectionIndex,
            startOffset = 0,
            endOffset = cleaned.length,
            selectedText = cleaned,
            colorId = activeHighlightColorId.value
        )
    }

    fun deleteHighlight(highlightId: Long) {
        viewModelScope.launch { bookRepository.deleteHighlight(highlightId) }
    }

    fun addMarginNote(
        sectionIndex: Int,
        colorId: Int,
        anchorText: String,
        noteText: String,
        normX: Float = 0.08f,
        normY: Float = currentScrollFraction
    ) {
        if (noteText.isBlank()) return
        viewModelScope.launch {
            bookRepository.addAnnotationNote(
                fileHash = fileHash,
                sectionIndex = sectionIndex,
                mode = AnnotationMode.MARGIN_NOTE,
                colorId = colorId,
                strokePathJson = "[]",
                anchorRectJson = NormalizedStrokeSerializer.encodeAnchorRect(normX, normY, normX + 0.1f, normY + 0.05f),
                noteText = if (anchorText.isNotBlank()) "${anchorText.take(50)}: $noteText" else noteText
            )
        }
    }

    fun saveInkStroke(sectionIndex: Int, colorId: Int, strokePoints: List<NormalizedPoint>) {
        if (strokePoints.size < 2) return
        viewModelScope.launch {
            val encoded = NormalizedStrokeSerializer.encodeStrokes(listOf(strokePoints))
            bookRepository.addAnnotationNote(
                fileHash = fileHash,
                sectionIndex = sectionIndex,
                mode = AnnotationMode.INK_STROKE,
                colorId = colorId,
                strokePathJson = encoded,
                anchorRectJson = "{}",
                noteText = ""
            )
        }
    }

    fun deleteAnnotation(annotationId: Long) {
        viewModelScope.launch { bookRepository.deleteAnnotationNote(annotationId) }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch { bookRepository.deleteBookmark(bookmarkId) }
    }

    class Factory(
        private val fileHash: String,
        private val appScope: CoroutineScope,
        private val bookRepository: BookRepositoryImpl,
        private val preferencesRepository: PreferencesRepository,
        private val dictionaryRepository: DictionaryRepository,
        private val openBookContentUseCase: OpenBookContentUseCase,
        private val updateReadingProgressUseCase: UpdateReadingProgressUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(
                fileHash = fileHash,
                appScope = appScope,
                bookRepository = bookRepository,
                preferencesRepository = preferencesRepository,
                dictionaryRepository = dictionaryRepository,
                openBookContentUseCase = openBookContentUseCase,
                updateReadingProgressUseCase = updateReadingProgressUseCase
            ) as T
        }
    }
}
