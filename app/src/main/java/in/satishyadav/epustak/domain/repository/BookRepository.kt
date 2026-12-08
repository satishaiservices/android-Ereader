package `in`.satishyadav.epustak.domain.repository

import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.AnnotationNote
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.Bookmark
import `in`.satishyadav.epustak.domain.model.Highlight
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import kotlinx.coroutines.flow.Flow

data class ImportBatchResult(
    val importedBooks: List<Book>,
    val skippedUnsupportedCount: Int = 0,
    val errorMessages: List<String> = emptyList()
)

interface BookRepository {
    fun observeBooks(): Flow<List<Book>>
    fun observeFavoriteBooks(): Flow<List<Book>>
    fun observeBook(fileHash: String): Flow<Book?>
    fun observeBookmarks(fileHash: String): Flow<List<Bookmark>>
    fun observeHighlights(fileHash: String): Flow<List<Highlight>>
    fun observeAnnotations(fileHash: String): Flow<List<AnnotationNote>>

    suspend fun importDocument(uriString: String): Result<Book>
    suspend fun importDocuments(uriStrings: List<String>): ImportBatchResult
    suspend fun importDocumentTree(treeUriString: String): ImportBatchResult
    suspend fun openBookContent(book: Book): Result<ParsedBookContent>

    suspend fun updateAutoBookmark(
        fileHash: String,
        positionIndex: Int,
        scrollOffset: Float,
        totalUnits: Int
    )

    suspend fun setFavorite(fileHash: String, isFavorite: Boolean)

    suspend fun addBookmark(
        fileHash: String,
        unitIndex: Int,
        scrollOffset: Float,
        label: String,
        excerpt: String
    )
    suspend fun deleteBookmark(bookmarkId: Long)

    suspend fun addHighlight(
        fileHash: String,
        sectionIndex: Int,
        startOffset: Int,
        endOffset: Int,
        selectedText: String,
        colorId: Int
    )
    suspend fun deleteHighlight(highlightId: Long)
    suspend fun clearAllHighlights(fileHash: String)

    suspend fun addAnnotationNote(
        fileHash: String,
        sectionIndex: Int,
        mode: AnnotationMode,
        colorId: Int,
        strokePathJson: String,
        anchorRectJson: String,
        noteText: String
    )
    suspend fun deleteAnnotationNote(annotationId: Long)
    suspend fun clearAllAnnotations(fileHash: String)

    suspend fun removeBook(fileHash: String)
}
