package `in`.satishyadav.epustak.domain.usecase

import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.repository.BookRepository

class ImportBookUseCase(
    private val bookRepository: BookRepository
) {
    suspend operator fun invoke(uriString: String): Result<Book> =
        bookRepository.importDocument(uriString)
}
