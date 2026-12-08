package `in`.satishyadav.epustak.domain.usecase

import `in`.satishyadav.epustak.domain.repository.BookRepository
import `in`.satishyadav.epustak.domain.repository.ImportBatchResult

class ImportMultipleBooksUseCase(
    private val bookRepository: BookRepository
) {
    suspend fun fromFiles(uriStrings: List<String>): ImportBatchResult =
        bookRepository.importDocuments(uriStrings)

    suspend fun fromFolderTree(treeUriString: String): ImportBatchResult =
        bookRepository.importDocumentTree(treeUriString)
}
