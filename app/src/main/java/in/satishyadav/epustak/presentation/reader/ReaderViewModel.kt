package `in`.satishyadav.epustak.presentation.reader

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.satishyadav.epustak.data.repository.BookRepositoryImpl
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.Bookmark
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.model.ReaderSettings
import `in`.satishyadav.epustak.domain.repository.PreferencesRepository
import `in`.satishyadav.epustak.domain.usecase.OpenBookContentUseCase
import `in`.satishyadav.epustak.domain.usecase.UpdateReadingProgressUseCase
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
    val settings: ReaderSettings = ReaderSettings(),
    val currentUnitIndex: Int = 0,
    val pdfBitmap: Bitmap? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class ReaderViewModel(
    private val bookId: Long,
    private val bookRepository: BookRepositoryImpl,
    private val preferencesRepository: PreferencesRepository,
    private val openBookContentUseCase: OpenBookContentUseCase,
    private val updateReadingProgressUseCase: UpdateReadingProgressUseCase
) : ViewModel() {

    private val parsedContent = MutableStateFlow<ParsedBookContent?>(null)
    private val currentUnitIndex = MutableStateFlow(0)
    private val pdfBitmap = MutableStateFlow<Bitmap?>(null)
    private val isLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)

    private var lastPdfTargetWidth = 1080

    val uiState: StateFlow<ReaderUiState> = combine(
        bookRepository.observeBook(bookId),
        bookRepository.observeBookmarks(bookId),
        preferencesRepository.settings,
        combine(parsedContent, currentUnitIndex, pdfBitmap) { c, idx, bmp -> Triple(c, idx, bmp) },
        combine(isLoading, errorMessage) { loading, err -> loading to err }
    ) { book, bookmarks, settings, contentTriple, statusPair ->
        ReaderUiState(
            book = book,
            content = contentTriple.first,
            bookmarks = bookmarks,
            settings = settings,
            currentUnitIndex = contentTriple.second,
            pdfBitmap = contentTriple.third,
            isLoading = statusPair.first,
            errorMessage = statusPair.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReaderUiState()
    )

    init {
        loadBook()
    }

    private fun loadBook() {
        viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null

            val book = bookRepository.observeBook(bookId).firstOrNull()
            if (book == null) {
                errorMessage.value = "Book record not found in local library."
                isLoading.value = false
                return@launch
            }

            currentUnitIndex.value = book.currentUnitIndex.coerceAtLeast(0)

            val contentResult = openBookContentUseCase(book)
            contentResult.onSuccess { content ->
                parsedContent.value = content
                val totalUnits = when (content) {
                    is ParsedBookContent.Reflowable -> content.chapters.size.coerceAtLeast(1)
                    is ParsedBookContent.PdfDocument -> content.pageCount.coerceAtLeast(1)
                }
                val safeIndex = book.currentUnitIndex.coerceIn(0, totalUnits - 1)
                currentUnitIndex.value = safeIndex
                if (content is ParsedBookContent.PdfDocument) {
                    renderPdfPage(content.uriString, safeIndex, lastPdfTargetWidth)
                }
            }.onFailure { throwable ->
                errorMessage.value = throwable.message ?: "Failed to parse book safely."
            }

            isLoading.value = false
        }
    }

    fun selectUnit(index: Int) {
        val content = parsedContent.value ?: return
        val total = when (content) {
            is ParsedBookContent.Reflowable -> content.chapters.size
            is ParsedBookContent.PdfDocument -> content.pageCount
        }.coerceAtLeast(1)
        val safeIndex = index.coerceIn(0, total - 1)
        currentUnitIndex.value = safeIndex

        if (content is ParsedBookContent.PdfDocument) {
            renderPdfPage(content.uriString, safeIndex, lastPdfTargetWidth)
        }

        viewModelScope.launch {
            updateReadingProgressUseCase(
                bookId = bookId,
                unitIndex = safeIndex,
                scrollOffset = 0,
                totalUnits = total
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
            bookRepository.addBookmark(bookId, unitIdx, label, excerpt)
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            bookRepository.deleteBookmark(bookmarkId)
        }
    }

    fun updateFontSize(sizeSp: Float) {
        viewModelScope.launch {
            preferencesRepository.setFontSizeSp(sizeSp)
        }
    }

    fun updateLineHeight(multiplier: Float) {
        viewModelScope.launch {
            preferencesRepository.setLineHeightMultiplier(multiplier)
        }
    }

    fun updateUseSerif(useSerif: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setUseSerifFont(useSerif)
        }
    }

    class Factory(
        private val bookId: Long,
        private val bookRepository: BookRepositoryImpl,
        private val preferencesRepository: PreferencesRepository,
        private val openBookContentUseCase: OpenBookContentUseCase,
        private val updateReadingProgressUseCase: UpdateReadingProgressUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(
                bookId = bookId,
                bookRepository = bookRepository,
                preferencesRepository = preferencesRepository,
                openBookContentUseCase = openBookContentUseCase,
                updateReadingProgressUseCase = updateReadingProgressUseCase
            ) as T
        }
    }
}
