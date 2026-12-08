package `in`.satishyadav.epustak.domain.usecase

import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.repository.BookRepository
import kotlinx.coroutines.flow.Flow

class ObserveLibraryUseCase(
    private val bookRepository: BookRepository
) {
    operator fun invoke(): Flow<List<Book>> = bookRepository.observeBooks()
}
