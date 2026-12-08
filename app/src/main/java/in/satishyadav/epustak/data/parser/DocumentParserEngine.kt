package `in`.satishyadav.epustak.data.parser

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import `in`.satishyadav.epustak.core.security.SafUriValidator
import `in`.satishyadav.epustak.core.security.UriValidationResult
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.BookFormat
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.model.PdfPageTextData
import `in`.satishyadav.epustak.domain.model.PdfSearchMatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Isolated offline multi-format document engine supporting EPUB, PDF, DOCX, DOC,
 * XLSX, XLS, PPTX, PPT, TXT, MD, HTML, CSV, and RTF.
 */
class DocumentParserEngine(private val context: Context) {

    companion object {
        private const val MAX_TEXT_FILE_BYTES = 12 * 1024 * 1024
    }

    private val pdfEngine = PdfDocumentEngine(context)

    suspend fun computeFileSha256(uriString: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            when (val validation = SafUriValidator.validateSafUri(uri)) {
                is UriValidationResult.Invalid -> {
                    return@withContext Result.failure(SecurityException(validation.reason))
                }
                is UriValidationResult.Valid -> Unit
            }

            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open stream for hashing."))

            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16 * 1024)
            stream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            Result.success(hex)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Failed to hash file: ${t.message}", t))
        }
    }

    suspend fun inspectForImport(uriString: String, precomputedHash: String? = null): Result<Book> =
        withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(uriString)
                val metadata = queryDocumentMetadata(uri)
                when (val validation = SafUriValidator.validateSafUri(uri, metadata.displayName)) {
                    is UriValidationResult.Invalid -> {
                        return@withContext Result.failure(SecurityException(validation.reason))
                    }
                    is UriValidationResult.Valid -> {
                        val safeName = validation.sanitizedName
                        val mimeType = context.contentResolver.getType(uri)
                        val format = BookFormat.fromFileNameOrMime(safeName, mimeType)
                        if (format == BookFormat.UNKNOWN) {
                            return@withContext Result.failure(
                                IllegalArgumentException(
                                    "Unsupported format. Supported: EPUB, PDF, DOCX, DOC, XLSX, XLS, PPTX, PPT, TXT, MD, HTML, CSV, RTF."
                                )
                            )
                        }

                        val fileHash = precomputedHash ?: computeFileSha256(uriString).getOrThrow()
                        val extension = safeName.substringAfterLast('.', "").lowercase()
                            .ifBlank { format.name.lowercase() }
                        val now = System.currentTimeMillis()
                        val baseTitle = safeName.substringBeforeLast('.').ifBlank { safeName }

                        val parsed = parseInternal(uri, baseTitle, format)
                        val (resolvedTitle, resolvedAuthor, totalUnits) = when (parsed) {
                            is ParsedBookContent.PdfDocument -> Triple(parsed.title, "PDF Document", parsed.pageCount)
                            is ParsedBookContent.Reflowable -> Triple(parsed.title, parsed.author, parsed.sections.size)
                            is ParsedBookContent.Spreadsheet -> Triple(parsed.title, format.label, parsed.sheets.size)
                            is ParsedBookContent.Presentation -> Triple(parsed.title, format.label, parsed.slides.size)
                        }

                        Result.success(
                            Book(
                                fileHash = fileHash,
                                uriString = uriString,
                                displayName = safeName,
                                fileExtension = extension,
                                fileSizeBytes = metadata.sizeBytes,
                                title = resolvedTitle,
                                author = resolvedAuthor,
                                totalPagesOrChapters = totalUnits.coerceAtLeast(1),
                                lastOpenedEpochMs = now,
                                dateAddedEpochMs = now
                            )
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(
                    IllegalStateException(
                        t.message ?: "Unable to read document safely. The file may be corrupted or inaccessible.",
                        t
                    )
                )
            }
        }

    suspend fun parseBookContent(book: Book): Result<ParsedBookContent> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(book.uriString)
            when (val validation = SafUriValidator.validateSafUri(uri, book.displayName)) {
                is UriValidationResult.Invalid -> {
                    return@withContext Result.failure(SecurityException(validation.reason))
                }
                is UriValidationResult.Valid -> Unit
            }

            Result.success(parseInternal(uri, book.title, book.format))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(
                    t.message ?: "Malformed or unreadable file.",
                    t
                )
            )
        }
    }

    suspend fun renderPdfTile(
        fileHash: String,
        uriString: String,
        pageIndex: Int,
        screenWidthPx: Int,
        zoomScale: Float
    ): Result<Bitmap> = pdfEngine.renderTile(fileHash, uriString, pageIndex, screenWidthPx, zoomScale)

    suspend fun extractPdfPageText(uriString: String, pageIndex: Int): Result<PdfPageTextData> =
        pdfEngine.extractPageTextAndWordBoxes(uriString, pageIndex)

    suspend fun searchPdfText(uriString: String, query: String): Result<List<PdfSearchMatch>> =
        pdfEngine.searchText(uriString, query)

    private suspend fun parseInternal(
        uri: Uri,
        fallbackTitle: String,
        format: BookFormat
    ): ParsedBookContent {
        return when (format) {
            BookFormat.PDF -> {
                val pageCount = pdfEngine.readPageCount(uri.toString()).getOrThrow()
                ParsedBookContent.PdfDocument(
                    title = fallbackTitle,
                    pageCount = pageCount,
                    uriString = uri.toString()
                )
            }
            BookFormat.EPUB -> openStream(uri).use { EpubParser.parse(it, fallbackTitle) }
            BookFormat.DOCX -> openStream(uri).use { WordDocumentParser.parseDocx(it, fallbackTitle) }
            BookFormat.DOC -> openStream(uri).use { WordDocumentParser.parseLegacyDoc(it, fallbackTitle) }
            BookFormat.XLSX -> openStream(uri).use { SpreadsheetParser.parseXlsx(it, fallbackTitle) }
            BookFormat.XLS -> openStream(uri).use { SpreadsheetParser.parseXls(it, fallbackTitle) }
            BookFormat.CSV -> openStream(uri).use { SpreadsheetParser.parseCsv(it, fallbackTitle) }
            BookFormat.PPTX -> openStream(uri).use { PresentationParser.parsePptx(it, fallbackTitle) }
            BookFormat.PPT -> openStream(uri).use { PresentationParser.parseLegacyPpt(it, fallbackTitle) }
            BookFormat.TXT, BookFormat.MD, BookFormat.HTML, BookFormat.RTF -> {
                val text = openStream(uri).use {
                    readBoundedBytes(it, MAX_TEXT_FILE_BYTES).toString(StandardCharsets.UTF_8)
                }
                TextMarkupParser.parseTextFormat(text, fallbackTitle, format)
            }
            BookFormat.UNKNOWN -> throw IllegalArgumentException("Unsupported document format.")
        }
    }

    private fun openStream(uri: Uri): InputStream =
        context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open SAF document stream.")

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buffer.size, maxBytes - total)
            val read = input.read(buffer, 0, toRead)
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private data class DocumentMetadata(
        val displayName: String,
        val sizeBytes: Long
    )

    private fun queryDocumentMetadata(uri: Uri): DocumentMetadata {
        var displayName = uri.lastPathSegment ?: "Untitled"
        var sizeBytes = 0L
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) {
                    displayName = cursor.getString(nameIndex) ?: displayName
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }
        return DocumentMetadata(displayName = displayName, sizeBytes = sizeBytes)
    }
}
