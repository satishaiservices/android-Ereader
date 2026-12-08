package `in`.satishyadav.epustak.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.BookFormat
import `in`.satishyadav.epustak.domain.repository.BookRepository
import `in`.satishyadav.epustak.domain.usecase.ImportBookUseCase
import `in`.satishyadav.epustak.domain.usecase.ImportMultipleBooksUseCase
import `in`.satishyadav.epustak.domain.usecase.ObserveLibraryUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryTab(val label: String) {
    RECENT("Recent"),
    FAVORITES("Favorites"),
    ALL_FILES("All Files")
}

data class LibraryUiState(
    val books: List<Book> = emptyList(),
    val recentHighlightBook: Book? = null,
    val activeTab: LibraryTab = LibraryTab.RECENT,
    val searchQuery: String = "",
    val selectedFormat: BookFormat? = null,
    val totalBookCount: Int = 0,
    val favoriteBookCount: Int = 0,
    val isImporting: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class LibraryViewModel(
    observeLibraryUseCase: ObserveLibraryUseCase,
    private val importBookUseCase: ImportBookUseCase,
    private val importMultipleBooksUseCase: ImportMultipleBooksUseCase,
    private val bookRepository: BookRepository
) : ViewModel() {

    private val activeTab = MutableStateFlow(LibraryTab.RECENT)
    private val searchQuery = MutableStateFlow("")
    private val selectedFormat = MutableStateFlow<BookFormat?>(null)
    private val isImporting = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<LibraryUiState> = combine(
        observeLibraryUseCase(),
        activeTab,
        searchQuery,
        selectedFormat,
        combine(isImporting, errorMessage, statusMessage) { imp, err, msg -> Triple(imp, err, msg) }
    ) { allBooks, tab, query, format, status ->
        val tabBooks = when (tab) {
            LibraryTab.RECENT -> allBooks.sortedByDescending { it.lastOpenedEpochMs }
            LibraryTab.FAVORITES -> allBooks.filter { it.isFavorite }.sortedByDescending { it.lastOpenedEpochMs }
            LibraryTab.ALL_FILES -> allBooks.sortedBy { it.title.lowercase() }
        }

        val filtered = tabBooks.filter { book ->
            val matchesQuery = query.isBlank() ||
                book.title.contains(query, ignoreCase = true) ||
                book.author.contains(query, ignoreCase = true) ||
                book.displayName.contains(query, ignoreCase = true)
            val matchesFormat = format == null || book.format == format
            matchesQuery && matchesFormat
        }

        LibraryUiState(
            books = filtered,
            recentHighlightBook = allBooks.maxByOrNull { it.lastOpenedEpochMs },
            activeTab = tab,
            searchQuery = query,
            selectedFormat = format,
            totalBookCount = allBooks.size,
            favoriteBookCount = allBooks.count { it.isFavorite },
            isImporting = status.first,
            errorMessage = status.second,
            statusMessage = status.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun selectTab(tab: LibraryTab) {
        activeTab.value = tab
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFormatSelected(format: BookFormat?) {
        selectedFormat.value = if (selectedFormat.value == format) null else format
    }

    fun importSingleUri(uriString: String) {
        viewModelScope.launch {
            isImporting.value = true
            errorMessage.value = null
            statusMessage.value = null

            importBookUseCase(uriString)
                .onSuccess { book -> statusMessage.value = "Added \"${book.title}\"" }
                .onFailure { err -> errorMessage.value = err.message ?: "Could not import document." }

            isImporting.value = false
        }
    }

    fun importMultipleUris(uriStrings: List<String>) {
        if (uriStrings.isEmpty()) return
        viewModelScope.launch {
            isImporting.value = true
            errorMessage.value = null
            statusMessage.value = null

            val batch = importMultipleBooksUseCase.fromFiles(uriStrings)
            val count = batch.importedBooks.size
            if (count > 0) {
                statusMessage.value = "Imported $count book(s)"
            } else if (batch.errorMessages.isNotEmpty()) {
                errorMessage.value = batch.errorMessages.first()
            } else {
                errorMessage.value = "No supported books found in selection."
            }
            isImporting.value = false
        }
    }

    fun importFolderTree(treeUriString: String) {
        viewModelScope.launch {
            isImporting.value = true
            errorMessage.value = null
            statusMessage.value = null

            val batch = importMultipleBooksUseCase.fromFolderTree(treeUriString)
            val count = batch.importedBooks.size
            if (count > 0) {
                statusMessage.value = "Scanned folder: imported $count book(s)"
            } else if (batch.errorMessages.isNotEmpty()) {
                errorMessage.value = batch.errorMessages.first()
            } else {
                errorMessage.value = "No supported EPUB, PDF, TXT, MD, or HTML files found in folder."
            }
            isImporting.value = false
        }
    }

    fun toggleFavorite(book: Book) {
        viewModelScope.launch {
            bookRepository.setFavorite(book.fileHash, !book.isFavorite)
        }
    }

    fun removeBook(fileHash: String) {
        viewModelScope.launch {
            bookRepository.removeBook(fileHash)
        }
    }

    fun clearMessages() {
        errorMessage.value = null
        statusMessage.value = null
    }

    class Factory(
        private val observeLibraryUseCase: ObserveLibraryUseCase,
        private val importBookUseCase: ImportBookUseCase,
        private val importMultipleBooksUseCase: ImportMultipleBooksUseCase,
        private val bookRepository: BookRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(
                observeLibraryUseCase = observeLibraryUseCase,
                importBookUseCase = importBookUseCase,
                importMultipleBooksUseCase = importMultipleBooksUseCase,
                bookRepository = bookRepository
            ) as T
        }
    }
}
