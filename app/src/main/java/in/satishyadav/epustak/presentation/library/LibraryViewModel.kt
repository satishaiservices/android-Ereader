package `in`.satishyadav.epustak.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.BookFormat
import `in`.satishyadav.epustak.domain.repository.BookRepository
import `in`.satishyadav.epustak.domain.usecase.ImportBookUseCase
import `in`.satishyadav.epustak.domain.usecase.ObserveLibraryUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val books: List<Book> = emptyList(),
    val searchQuery: String = "",
    val selectedFormat: BookFormat? = null,
    val isImporting: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class LibraryViewModel(
    observeLibraryUseCase: ObserveLibraryUseCase,
    private val importBookUseCase: ImportBookUseCase,
    private val bookRepository: BookRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFormat = MutableStateFlow<BookFormat?>(null)
    private val isImporting = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<LibraryUiState> = combine(
        observeLibraryUseCase(),
        searchQuery,
        selectedFormat,
        isImporting,
        combine(errorMessage, statusMessage) { err, msg -> err to msg }
    ) { allBooks, query, format, importing, messages ->
        val filtered = allBooks.filter { book ->
            val matchesQuery = query.isBlank() ||
                book.title.contains(query, ignoreCase = true) ||
                book.author.contains(query, ignoreCase = true)
            val matchesFormat = format == null || book.format == format
            matchesQuery && matchesFormat
        }
        LibraryUiState(
            books = filtered,
            searchQuery = query,
            selectedFormat = format,
            isImporting = importing,
            errorMessage = messages.first,
            statusMessage = messages.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFormatSelected(format: BookFormat?) {
        selectedFormat.value = if (selectedFormat.value == format) null else format
    }

    fun importBookFromUri(uriString: String) {
        viewModelScope.launch {
            isImporting.value = true
            errorMessage.value = null
            statusMessage.value = null

            val result = importBookUseCase(uriString)
            result.onSuccess { book ->
                statusMessage.value = "Added \"${book.title}\""
            }.onFailure { throwable ->
                errorMessage.value = throwable.message ?: "Could not import document."
            }
            isImporting.value = false
        }
    }

    fun removeBook(bookId: Long) {
        viewModelScope.launch {
            bookRepository.removeBook(bookId)
        }
    }

    fun clearMessages() {
        errorMessage.value = null
        statusMessage.value = null
    }

    class Factory(
        private val observeLibraryUseCase: ObserveLibraryUseCase,
        private val importBookUseCase: ImportBookUseCase,
        private val bookRepository: BookRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(observeLibraryUseCase, importBookUseCase, bookRepository) as T
        }
    }
}
