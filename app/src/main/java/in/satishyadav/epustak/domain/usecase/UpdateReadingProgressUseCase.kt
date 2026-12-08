package `in`.satishyadav.epustak.domain.usecase

import `in`.satishyadav.epustak.domain.repository.BookRepository

class UpdateReadingProgressUseCase(
    private val bookRepository: BookRepository
) {
    suspend operator fun invoke(
        bookId: Long,
        unitIndex: Int,
        scrollOffset: Int,
        totalUnits: Int
    ) {
        bookRepository.updateReadingProgress(
            bookId = bookId,
            unitIndex = unitIndex,
            scrollOffset = scrollOffset,
            totalUnits = totalUnits
        )
    }
}
