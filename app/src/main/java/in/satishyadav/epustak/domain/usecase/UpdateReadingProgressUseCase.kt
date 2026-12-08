package `in`.satishyadav.epustak.domain.usecase

import `in`.satishyadav.epustak.domain.repository.BookRepository

class UpdateReadingProgressUseCase(
    private val bookRepository: BookRepository
) {
    suspend operator fun invoke(
        fileHash: String,
        positionIndex: Int,
        scrollOffset: Float,
        totalUnits: Int
    ) {
        bookRepository.updateAutoBookmark(
            fileHash = fileHash,
            positionIndex = positionIndex,
            scrollOffset = scrollOffset,
            totalUnits = totalUnits
        )
    }
}
