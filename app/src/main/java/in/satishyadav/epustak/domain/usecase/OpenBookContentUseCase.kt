package `in`.satishyadav.epustak.domain.usecase

import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.repository.BookRepository

class OpenBookContentUseCase(
    private val bookRepository: BookRepository
) {
    suspend operator fun invoke(book: Book): Result<ParsedBookContent> =
        bookRepository.openBookContent(book)
}
