package `in`.satishyadav.epustak.domain.repository

import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.Bookmark
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import kotlinx.coroutines.flow.Flow

interface BookRepository {
    fun observeBooks(): Flow<List<Book>>
    fun observeBook(bookId: Long): Flow<Book?>
    fun observeBookmarks(bookId: Long): Flow<List<Bookmark>>
    suspend fun importDocument(uriString: String): Result<Book>
    suspend fun openBookContent(book: Book): Result<ParsedBookContent>
    suspend fun updateReadingProgress(bookId: Long, unitIndex: Int, scrollOffset: Int, totalUnits: Int)
    suspend fun addBookmark(bookId: Long, unitIndex: Int, label: String, excerpt: String)
    suspend fun deleteBookmark(bookmarkId: Long)
    suspend fun removeBook(bookId: Long)
}
