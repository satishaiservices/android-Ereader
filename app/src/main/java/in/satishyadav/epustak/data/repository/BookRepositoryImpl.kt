package `in`.satishyadav.epustak.data.repository

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import `in`.satishyadav.epustak.data.local.db.BookDao
import `in`.satishyadav.epustak.data.local.db.BookEntity
import `in`.satishyadav.epustak.data.local.db.BookmarkDao
import `in`.satishyadav.epustak.data.local.db.BookmarkEntity
import `in`.satishyadav.epustak.data.parser.DocumentParserEngine
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.Bookmark
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.repository.BookRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class BookRepositoryImpl(
    private val context: Context,
    private val bookDao: BookDao,
    private val bookmarkDao: BookmarkDao,
    private val parserEngine: DocumentParserEngine
) : BookRepository {

    override fun observeBooks(): Flow<List<Book>> =
        bookDao.observeAllBooks().map { entities -> entities.map { it.toDomain() } }

    override fun observeBook(bookId: Long): Flow<Book?> =
        bookDao.observeBookById(bookId).map { it?.toDomain() }

    override fun observeBookmarks(bookId: Long): Flow<List<Bookmark>> =
        bookmarkDao.observeBookmarksForBook(bookId).map { list -> list.map { it.toDomain() } }

    override suspend fun importDocument(uriString: String): Result<Book> {
        runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        val existing = bookDao.findByUri(uriString)
        if (existing != null) {
            return Result.success(existing.toDomain())
        }

        val inspectedResult = parserEngine.inspectForImport(uriString)
        return inspectedResult.mapCatching { book ->
            val newId = bookDao.upsertBook(BookEntity.fromDomain(book))
            book.copy(id = newId)
        }
    }

    override suspend fun openBookContent(book: Book): Result<ParsedBookContent> =
        parserEngine.parseBookContent(book)

    suspend fun renderPdfPage(uriString: String, pageIndex: Int, targetWidthPx: Int): Result<Bitmap> =
        parserEngine.renderPdfPage(uriString, pageIndex, targetWidthPx)

    override suspend fun updateReadingProgress(
        bookId: Long,
        unitIndex: Int,
        scrollOffset: Int,
        totalUnits: Int
    ) {
        val safeTotal = totalUnits.coerceAtLeast(1)
        val safeUnit = unitIndex.coerceIn(0, safeTotal - 1)
        val progress = ((safeUnit + 1).toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
        bookDao.updateProgress(
            bookId = bookId,
            unitIndex = safeUnit,
            scrollOffset = scrollOffset.coerceAtLeast(0),
            totalUnits = safeTotal,
            progressPercent = progress,
            openedAtMs = System.currentTimeMillis()
        )
    }

    override suspend fun addBookmark(bookId: Long, unitIndex: Int, label: String, excerpt: String) {
        bookmarkDao.insertBookmark(
            BookmarkEntity(
                bookId = bookId,
                unitIndex = unitIndex,
                label = label,
                excerpt = excerpt.take(140),
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteBookmark(bookmarkId: Long) {
        bookmarkDao.deleteBookmarkById(bookmarkId)
    }

    override suspend fun removeBook(bookId: Long) {
        bookDao.deleteBookById(bookId)
    }
}
