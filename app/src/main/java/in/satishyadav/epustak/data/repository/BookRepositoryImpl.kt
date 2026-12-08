package `in`.satishyadav.epustak.data.repository

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import `in`.satishyadav.epustak.core.security.SafUriValidator
import `in`.satishyadav.epustak.core.security.UriValidationResult
import `in`.satishyadav.epustak.data.local.db.AnnotationNoteDao
import `in`.satishyadav.epustak.data.local.db.AnnotationNoteEntity
import `in`.satishyadav.epustak.data.local.db.BookDao
import `in`.satishyadav.epustak.data.local.db.BookEntity
import `in`.satishyadav.epustak.data.local.db.BookmarkDao
import `in`.satishyadav.epustak.data.local.db.BookmarkEntity
import `in`.satishyadav.epustak.data.local.db.HighlightDao
import `in`.satishyadav.epustak.data.local.db.HighlightEntity
import `in`.satishyadav.epustak.data.parser.AnnotatedPdfExporter
import `in`.satishyadav.epustak.data.parser.DocumentParserEngine
import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.AnnotationNote
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.BookFormat
import `in`.satishyadav.epustak.domain.model.Bookmark
import `in`.satishyadav.epustak.domain.model.Highlight
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.model.PdfPageTextData
import `in`.satishyadav.epustak.domain.model.PdfSearchMatch
import `in`.satishyadav.epustak.domain.repository.BookRepository
import `in`.satishyadav.epustak.domain.repository.ImportBatchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class BookRepositoryImpl(
    private val context: Context,
    private val bookDao: BookDao,
    private val bookmarkDao: BookmarkDao,
    private val highlightDao: HighlightDao,
    private val annotationNoteDao: AnnotationNoteDao,
    private val parserEngine: DocumentParserEngine
) : BookRepository {

    private val pdfExporter = AnnotatedPdfExporter(context)

    companion object {
        private const val MAX_TREE_DEPTH = 5
        private const val MAX_TREE_FILES = 200
    }

    override fun observeBooks(): Flow<List<Book>> =
        bookDao.observeAllBooks().map { entities -> entities.map { it.toDomain() } }

    override fun observeFavoriteBooks(): Flow<List<Book>> =
        bookDao.observeFavoriteBooks().map { entities -> entities.map { it.toDomain() } }

    override fun observeBook(fileHash: String): Flow<Book?> =
        bookDao.observeBookByHash(fileHash).map { it?.toDomain() }

    override fun observeBookmarks(fileHash: String): Flow<List<Bookmark>> =
        bookmarkDao.observeBookmarksForBook(fileHash).map { list -> list.map { it.toDomain() } }

    override fun observeHighlights(fileHash: String): Flow<List<Highlight>> =
        highlightDao.observeHighlightsForBook(fileHash).map { list -> list.map { it.toDomain() } }

    override fun observeAnnotations(fileHash: String): Flow<List<AnnotationNote>> =
        annotationNoteDao.observeAnnotationsForBook(fileHash).map { list -> list.map { it.toDomain() } }

    override suspend fun importDocument(uriString: String): Result<Book> {
        takePersistableReadPermission(uriString)

        val hashResult = parserEngine.computeFileSha256(uriString)
        val fileHash = hashResult.getOrElse { return Result.failure(it) }

        val existing = bookDao.findByHash(fileHash)
        if (existing != null) {
            val now = System.currentTimeMillis()
            val refreshedName = SafUriValidator.sanitizeDisplayName(Uri.parse(uriString).lastPathSegment)
                .ifBlank { existing.displayName }
            bookDao.refreshUriAndOpened(
                fileHash = fileHash,
                uriString = uriString,
                displayName = refreshedName,
                openedAtMs = now
            )
            return Result.success(
                existing.copy(
                    uriString = uriString,
                    displayName = refreshedName,
                    lastOpenedEpochMs = now
                ).toDomain()
            )
        }

        val inspectedResult = parserEngine.inspectForImport(uriString, precomputedHash = fileHash)
        return inspectedResult.mapCatching { book ->
            bookDao.upsertBook(BookEntity.fromDomain(book))
            book
        }
    }

    override suspend fun importDocuments(uriStrings: List<String>): ImportBatchResult {
        val imported = mutableListOf<Book>()
        var skipped = 0
        val errors = mutableListOf<String>()
        for (uriString in uriStrings) {
            importDocument(uriString)
                .onSuccess { imported += it }
                .onFailure { err ->
                    if (err is IllegalArgumentException) skipped++ else errors += (err.message ?: "Import failed")
                }
        }
        return ImportBatchResult(imported, skipped, errors)
    }

    override suspend fun importDocumentTree(treeUriString: String): ImportBatchResult =
        withContext(Dispatchers.IO) {
            val treeUri = Uri.parse(treeUriString)
            when (val validation = SafUriValidator.validateSafUri(treeUri)) {
                is UriValidationResult.Invalid -> {
                    return@withContext ImportBatchResult(
                        importedBooks = emptyList(),
                        errorMessages = listOf(validation.reason)
                    )
                }
                is UriValidationResult.Valid -> Unit
            }

            takePersistableReadPermission(treeUriString)

            val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
                ?: return@withContext ImportBatchResult(
                    importedBooks = emptyList(),
                    errorMessages = listOf("Unable to browse selected folder.")
                )

            val candidateUris = mutableListOf<String>()
            var skipped = 0

            fun walk(dir: DocumentFile, depth: Int) {
                if (depth > MAX_TREE_DEPTH || candidateUris.size >= MAX_TREE_FILES) return
                val children = runCatching { dir.listFiles() }.getOrDefault(emptyArray())
                for (child in children) {
                    if (candidateUris.size >= MAX_TREE_FILES) break
                    if (child.isDirectory) {
                        walk(child, depth + 1)
                    } else if (child.isFile) {
                        val name = child.name.orEmpty()
                        val mime = child.type
                        val format = BookFormat.fromFileNameOrMime(name, mime)
                        if (format != BookFormat.UNKNOWN) {
                            candidateUris += child.uri.toString()
                        } else {
                            skipped++
                        }
                    }
                }
            }

            walk(rootDoc, 0)
            val batch = importDocuments(candidateUris)
            batch.copy(skippedUnsupportedCount = batch.skippedUnsupportedCount + skipped)
        }

    override suspend fun openBookContent(book: Book): Result<ParsedBookContent> =
        parserEngine.parseBookContent(book)

    suspend fun renderPdfTile(
        fileHash: String,
        uriString: String,
        pageIndex: Int,
        screenWidthPx: Int,
        zoomScale: Float
    ): Result<Bitmap> = parserEngine.renderPdfTile(fileHash, uriString, pageIndex, screenWidthPx, zoomScale)

    suspend fun extractPdfPageText(uriString: String, pageIndex: Int): Result<PdfPageTextData> =
        parserEngine.extractPdfPageText(uriString, pageIndex)

    suspend fun searchPdfText(uriString: String, query: String): Result<List<PdfSearchMatch>> =
        parserEngine.searchPdfText(uriString, query)

    suspend fun exportAnnotatedPdf(
        book: Book,
        content: ParsedBookContent,
        highlights: List<Highlight>,
        annotations: List<AnnotationNote>,
        outputUriString: String
    ): Result<Unit> = pdfExporter.export(book, content, highlights, annotations, outputUriString)

    override suspend fun updateAutoBookmark(
        fileHash: String,
        positionIndex: Int,
        scrollOffset: Float,
        totalUnits: Int
    ) {
        val safeTotal = totalUnits.coerceAtLeast(1)
        val safePosition = positionIndex.coerceIn(0, safeTotal - 1)
        val safeOffset = scrollOffset.coerceIn(0f, 1f)
        bookDao.updateAutoBookmark(
            fileHash = fileHash,
            positionIndex = safePosition,
            scrollOffset = safeOffset,
            totalUnits = safeTotal,
            openedAtMs = System.currentTimeMillis()
        )
    }

    override suspend fun setFavorite(fileHash: String, isFavorite: Boolean) {
        bookDao.setFavorite(fileHash, isFavorite)
    }

    override suspend fun addBookmark(
        fileHash: String,
        unitIndex: Int,
        scrollOffset: Float,
        label: String,
        excerpt: String
    ) {
        bookmarkDao.insertBookmark(
            BookmarkEntity(
                fileHash = fileHash,
                unitIndex = unitIndex,
                scrollOffset = scrollOffset.coerceIn(0f, 1f),
                label = label,
                excerpt = excerpt.take(140),
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteBookmark(bookmarkId: Long) {
        bookmarkDao.deleteBookmarkById(bookmarkId)
    }

    override suspend fun addHighlight(
        fileHash: String,
        sectionIndex: Int,
        startOffset: Int,
        endOffset: Int,
        selectedText: String,
        colorId: Int
    ) {
        highlightDao.insertHighlight(
            HighlightEntity(
                fileHash = fileHash,
                sectionIndex = sectionIndex,
                startOffset = startOffset,
                endOffset = endOffset,
                selectedText = selectedText,
                colorId = colorId.coerceIn(1, 5),
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteHighlight(highlightId: Long) {
        highlightDao.deleteHighlightById(highlightId)
    }

    override suspend fun clearAllHighlights(fileHash: String) {
        highlightDao.deleteAllHighlightsForBook(fileHash)
    }

    override suspend fun addAnnotationNote(
        fileHash: String,
        sectionIndex: Int,
        mode: AnnotationMode,
        colorId: Int,
        strokePathJson: String,
        anchorRectJson: String,
        noteText: String
    ) {
        annotationNoteDao.insertAnnotation(
            AnnotationNoteEntity(
                fileHash = fileHash,
                sectionIndex = sectionIndex,
                mode = mode.name,
                colorId = colorId.coerceIn(1, 5),
                strokePathJson = strokePathJson,
                anchorRectJson = anchorRectJson,
                noteText = noteText,
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteAnnotationNote(annotationId: Long) {
        annotationNoteDao.deleteAnnotationById(annotationId)
    }

    override suspend fun clearAllAnnotations(fileHash: String) {
        annotationNoteDao.deleteAllAnnotationsForBook(fileHash)
    }

    override suspend fun removeBook(fileHash: String) {
        bookDao.deleteBookByHash(fileHash)
    }

    private fun takePersistableReadPermission(uriString: String) {
        runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }
}
