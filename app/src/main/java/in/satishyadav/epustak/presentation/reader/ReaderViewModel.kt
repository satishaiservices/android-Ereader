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
    val dictionaryQuery: String = "",
    val dictionaryEntries: List<DictionaryEntry> = emptyList(),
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
    private val isLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val dictionaryResult = MutableStateFlow<Pair<String, List<DictionaryEntry>>>("" to emptyList())

    private var currentScrollFraction: Float = 0f
    private var totalUnitsCount: Int = 1
    private var lastPdfTargetWidth: Int = 1080
    private var hasLoadedBook: Boolean = false

    val uiState: StateFlow<ReaderUiState> = combine(
        bookRepository.observeBook(fileHash),
        combine(
            bookRepository.observeBookmarks(fileHash),
            bookRepository.observeHighlights(fileHash),
            bookRepository.observeAnnotations(fileHash)
        ) { bm, hl, an -> Triple(bm, hl, an) },
        preferencesRepository.settings,
        combine(parsedContent, currentUnitIndex, initialScrollOffset, pdfBitmap) { c, idx, scroll, bmp ->
            Quad(c, idx, scroll, bmp)
        },
        combine(isLoading, errorMessage, dictionaryResult) { loading, err, dict ->
            Triple(loading, err, dict)
        }
    ) { book, metaTriple, settings, contentQuad, statusTriple ->
        ReaderUiState(
            book = book,
            content = contentQuad.first,
            bookmarks = metaTriple.first,
            highlights = metaTriple.second,
            annotations = metaTriple.third,
            settings = settings,
            currentUnitIndex = contentQuad.second,
            initialScrollOffset = contentQuad.third,
            pdfBitmap = contentQuad.fourth,
            dictionaryQuery = statusTriple.third.first,
            dictionaryEntries = statusTriple.third.second,
            isLoading = statusTriple.first,
            errorMessage = statusTriple.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReaderUiState()
    )

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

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
                        is ParsedBookContent.Reflowable -> content.chapters.size.coerceAtLeast(1)
                        is ParsedBookContent.PdfDocument -> content.pageCount.coerceAtLeast(1)
                    }
                    val safeIndex = book.lastPositionIndex.coerceIn(0, totalUnitsCount - 1)
                    currentUnitIndex.value = safeIndex
                    hasLoadedBook = true
                    if (content is ParsedBookContent.PdfDocument) {
                        renderPdfPage(content.uriString, safeIndex, lastPdfTargetWidth)
                    }
                }
                .onFailure { throwable ->
                    errorMessage.value = throwable.message ?: "Failed to parse book safely."
                }

            isLoading.value = false
        }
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
            renderPdfPage(content.uriString, safeIndex, lastPdfTargetWidth)
        }

        persistAutoBookmark(safeIndex, currentScrollFraction, total)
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

    fun onPdfViewportWidthChanged(widthPx: Int) {
        val clamped = widthPx.coerceIn(480, 2200)
        if (kotlin.math.abs(clamped - lastPdfTargetWidth) > 120) {
            lastPdfTargetWidth = clamped
            val content = parsedContent.value as? ParsedBookContent.PdfDocument ?: return
            renderPdfPage(content.uriString, currentUnitIndex.value, clamped)
        }
    }

    private fun renderPdfPage(uriString: String, pageIndex: Int, widthPx: Int) {
        viewModelScope.launch {
            bookRepository.renderPdfPage(uriString, pageIndex, widthPx)
                .onSuccess { bmp -> pdfBitmap.value = bmp }
                .onFailure { err -> errorMessage.value = err.message }
        }
    }

    fun addBookmarkHere() {
        val content = parsedContent.value ?: return
        val unitIdx = currentUnitIndex.value
        val (label, excerpt) = when (content) {
            is ParsedBookContent.Reflowable -> {
                val chapter = content.chapters.getOrNull(unitIdx)
                val title = chapter?.title ?: "Chapter ${unitIdx + 1}"
                val firstLine = chapter?.paragraphs?.firstOrNull().orEmpty()
                title to firstLine
            }
            is ParsedBookContent.PdfDocument -> {
                "Page ${unitIdx + 1}" to "${content.title} — Page ${unitIdx + 1}"
            }
        }
        viewModelScope.launch {
            bookRepository.addBookmark(fileHash, unitIdx, currentScrollFraction, label, excerpt)
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            bookRepository.deleteBookmark(bookmarkId)
        }
    }

    fun addHighlight(sectionIndex: Int, startOffset: Int, endOffset: Int, selectedText: String, colorId: Int) {
        viewModelScope.launch {
            bookRepository.addHighlight(
                fileHash = fileHash,
                sectionIndex = sectionIndex,
                startOffset = startOffset,
                endOffset = endOffset,
                selectedText = selectedText,
                colorId = colorId
            )
        }
    }

    fun deleteHighlight(highlightId: Long) {
        viewModelScope.launch {
            bookRepository.deleteHighlight(highlightId)
        }
    }

    fun addMarginNote(sectionIndex: Int, colorId: Int, anchorText: String, noteText: String) {
        if (noteText.isBlank()) return
        viewModelScope.launch {
            bookRepository.addAnnotationNote(
                fileHash = fileHash,
                sectionIndex = sectionIndex,
                mode = AnnotationMode.MARGIN_NOTE,
                colorId = colorId,
                strokePathJson = "[]",
                anchorRectJson = NormalizedStrokeSerializer.encodeAnchorRect(0f, currentScrollFraction, 1f, currentScrollFraction),
                noteText = if (anchorText.isNotBlank()) "${anchorText.take(60)}: $noteText" else noteText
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
        viewModelScope.launch {
            bookRepository.deleteAnnotationNote(annotationId)
        }
    }

    fun lookupWordOffline(word: String) {
        val clean = word.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            dictionaryRepository.lookup(clean)
                .onSuccess { entries -> dictionaryResult.value = clean to entries }
        }
    }

    fun updateFontSize(sizeSp: Float) {
        viewModelScope.launch { preferencesRepository.setFontSizeSp(sizeSp) }
    }

    fun updateLineHeight(multiplier: Float) {
        viewModelScope.launch { preferencesRepository.setLineHeightMultiplier(multiplier) }
    }

    fun updateUseSerif(useSerif: Boolean) {
        viewModelScope.launch { preferencesRepository.setUseSerifFont(useSerif) }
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
