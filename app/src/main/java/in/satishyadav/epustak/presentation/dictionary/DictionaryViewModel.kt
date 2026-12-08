package `in`.satishyadav.epustak.presentation.dictionary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.satishyadav.epustak.domain.model.DictionaryEntry
import `in`.satishyadav.epustak.domain.repository.DictionaryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DictionaryUiState(
    val query: String = "",
    val entries: List<DictionaryEntry> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val isSearching: Boolean = false,
    val lastLookupMs: Long? = null,
    val errorMessage: String? = null
)

class DictionaryViewModel(
    private val dictionaryRepository: DictionaryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DictionaryUiState())
    val uiState: StateFlow<DictionaryUiState> = _uiState.asStateFlow()

    private var suggestJob: Job? = null

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery, errorMessage = null) }
        suggestJob?.cancel()
        if (newQuery.trim().length < 2) {
            _uiState.update { it.copy(suggestions = emptyList()) }
            return
        }
        suggestJob = viewModelScope.launch {
            delay(120)
            dictionaryRepository.suggest(newQuery.trim(), limit = 10)
                .onSuccess { list -> _uiState.update { it.copy(suggestions = list) } }
        }
    }

    fun lookupWord(word: String = _uiState.value.query) {
        val clean = word.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(query = clean, isSearching = true, errorMessage = null) }
            dictionaryRepository.lookup(clean)
                .onSuccess { results ->
                    _uiState.update {
                        it.copy(
                            entries = results,
                            isSearching = false,
                            lastLookupMs = results.firstOrNull()?.lookupDurationMs,
                            suggestions = emptyList()
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            errorMessage = err.message ?: "Offline dictionary lookup error."
                        )
                    }
                }
        }
    }

    class Factory(
        private val dictionaryRepository: DictionaryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DictionaryViewModel(dictionaryRepository) as T
        }
    }
}
