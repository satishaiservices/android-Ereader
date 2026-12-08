package `in`.satishyadav.epustak.data.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import `in`.satishyadav.epustak.core.security.SafUriValidator
import `in`.satishyadav.epustak.core.security.UriValidationResult
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.BookChapter
import `in`.satishyadav.epustak.domain.model.BookFormat
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Isolated offline document parser engine.
 * Every operation validates SAF URIs via SafUriValidator, computes SHA-256 content hashes,
 * and runs inside Dispatchers.IO with structured try-catch guards.
 */
class DocumentParserEngine(private val context: Context) {

    companion object {
        private const val MAX_TEXT_FILE_BYTES = 12 * 1024 * 1024
        private const val MAX_EPUB_ENTRY_BYTES = 2 * 1024 * 1024
        private const val MAX_EPUB_CHAPTERS = 250
        private const val PARAGRAPHS_PER_TEXT_CHAPTER = 40
    }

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
                                IllegalArgumentException("Unsupported format. Please select an EPUB, PDF, TXT, Markdown, or HTML file.")
                            )
                        }

                        val fileHash = precomputedHash ?: computeFileSha256(uriString).getOrThrow()
                        val extension = safeName.substringAfterLast('.', "").lowercase()
                            .ifBlank { format.name.lowercase() }
                        val now = System.currentTimeMillis()

                        val inspected = when (format) {
                            BookFormat.PDF -> {
                                val pageCount = readPdfPageCount(uri).coerceAtLeast(1)
                                Book(
                                    fileHash = fileHash,
                                    uriString = uriString,
                                    displayName = safeName,
                                    fileExtension = extension,
                                    fileSizeBytes = metadata.sizeBytes,
                                    title = safeName.substringBeforeLast('.').ifBlank { safeName },
                                    author = "PDF Document",
                                    totalPagesOrChapters = pageCount,
                                    lastOpenedEpochMs = now,
                                    dateAddedEpochMs = now
                                )
                            }
                            BookFormat.EPUB -> {
                                val parsed = parseEpubContent(uri, safeName.substringBeforeLast('.'))
                                Book(
                                    fileHash = fileHash,
                                    uriString = uriString,
                                    displayName = safeName,
                                    fileExtension = extension,
                                    fileSizeBytes = metadata.sizeBytes,
                                    title = parsed.title,
                                    author = parsed.author,
                                    totalPagesOrChapters = parsed.chapters.size.coerceAtLeast(1),
                                    lastOpenedEpochMs = now,
                                    dateAddedEpochMs = now
                                )
                            }
                            BookFormat.TXT, BookFormat.MD, BookFormat.HTML -> {
                                val parsed = parseTextDocument(uri, safeName, format)
                                Book(
                                    fileHash = fileHash,
                                    uriString = uriString,
                                    displayName = safeName,
                                    fileExtension = extension,
                                    fileSizeBytes = metadata.sizeBytes,
                                    title = parsed.title,
                                    author = parsed.author,
                                    totalPagesOrChapters = parsed.chapters.size.coerceAtLeast(1),
                                    lastOpenedEpochMs = now,
                                    dateAddedEpochMs = now
                                )
                            }
                            BookFormat.UNKNOWN -> error("Unreachable")
                        }
                        Result.success(inspected)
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

            val content = when (book.format) {
                BookFormat.PDF -> {
                    val count = readPdfPageCount(uri)
                    ParsedBookContent.PdfDocument(
                        title = book.title,
                        pageCount = count.coerceAtLeast(1),
                        uriString = book.uriString
                    )
                }
                BookFormat.EPUB -> parseEpubContent(uri, book.title)
                BookFormat.TXT, BookFormat.MD, BookFormat.HTML -> parseTextDocument(uri, book.title, book.format)
                BookFormat.UNKNOWN -> throw IllegalArgumentException("Unsupported document format.")
            }
            Result.success(content)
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

    suspend fun renderPdfPage(
        uriString: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            when (val validation = SafUriValidator.validateSafUri(uri)) {
                is UriValidationResult.Invalid -> {
                    return@withContext Result.failure(SecurityException(validation.reason))
                }
                is UriValidationResult.Valid -> Unit
            }

            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext Result.failure(IllegalStateException("Cannot open PDF file descriptor."))

            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount <= 0) {
                        return@withContext Result.failure(IllegalStateException("PDF contains no pages."))
                    }
                    val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIndex).use { page ->
                        val width = targetWidthPx.coerceIn(360, 2200)
                        val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val height = (width * ratio).toInt().coerceIn(360, 3400)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        Result.success(bitmap)
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Failed to render PDF page: ${t.message}", t))
        }
    }

    private fun readPdfPageCount(uri: Uri): Int {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Unable to open PDF descriptor.")
        return pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                renderer.pageCount
            }
        }
    }

    private fun parseEpubContent(uri: Uri, fallbackTitle: String): ParsedBookContent.Reflowable {
        val entries = LinkedHashMap<String, ByteArray>()
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open EPUB stream.")

        stream.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                var count = 0
                while (entry != null && count < 400) {
                    val name = entry.name
                    if (!entry.isDirectory && SafUriValidator.isSafeArchiveEntryName(name)) {
                        val lower = name.lowercase()
                        val isRelevant = lower == "meta-inf/container.xml" ||
                            lower.endsWith(".opf") ||
                            lower.endsWith(".ncx") ||
                            lower.endsWith(".xhtml") ||
                            lower.endsWith(".html") ||
                            lower.endsWith(".htm")
                        if (isRelevant) {
                            entries[name] = readBoundedBytes(zip, MAX_EPUB_ENTRY_BYTES)
                            count++
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }

        if (entries.isEmpty()) {
            throw IllegalStateException("EPUB archive contains no readable chapters.")
        }

        val opfPath = findOpfPath(entries["META-INF/container.xml"])
            ?: entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
        val opfData = if (opfPath != null) parseOpf(opfPath, entries[opfPath]) else null

        val orderedPaths = opfData?.spinePaths?.takeIf { it.isNotEmpty() }
            ?: entries.keys.filter {
                it.endsWith(".xhtml", ignoreCase = true) ||
                    it.endsWith(".html", ignoreCase = true) ||
                    it.endsWith(".htm", ignoreCase = true)
            }.sorted()

        val chapters = mutableListOf<BookChapter>()
        orderedPaths.take(MAX_EPUB_CHAPTERS).forEachIndexed { idx, path ->
            val rawBytes = entries[path]
                ?: entries.entries.firstOrNull { it.key.equals(path, ignoreCase = true) }?.value
            if (rawBytes != null) {
                val html = rawBytes.toString(StandardCharsets.UTF_8)
                val extractedTitle = extractHtmlTitle(html) ?: "Chapter ${idx + 1}"
                val paragraphs = extractParagraphsFromHtml(html)
                if (paragraphs.isNotEmpty()) {
                    chapters += BookChapter(
                        index = chapters.size,
                        title = extractedTitle,
                        paragraphs = paragraphs
                    )
                }
            }
        }

        if (chapters.isEmpty()) {
            throw IllegalStateException("No readable text chapters found inside this EPUB.")
        }

        return ParsedBookContent.Reflowable(
            title = opfData?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle.ifBlank { "Untitled EPUB" },
            author = opfData?.author?.takeIf { it.isNotBlank() } ?: "Unknown Author",
            chapters = chapters
        )
    }

    private fun parseTextDocument(
        uri: Uri,
        displayName: String,
        format: BookFormat
    ): ParsedBookContent.Reflowable {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open document stream.")
        val rawText = stream.use { readBoundedBytes(it, MAX_TEXT_FILE_BYTES).toString(StandardCharsets.UTF_8) }
        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { displayName }

        val paragraphs = when (format) {
            BookFormat.HTML -> extractParagraphsFromHtml(rawText)
            BookFormat.MD -> rawText
                .replace("\r\n", "\n")
                .split(Regex("\n{2,}"))
                .map { block ->
                    block.trim()
                        .replace(Regex("^#{1,6}\\s+"), "")
                        .replace(Regex("\\*\\*|__|`|~~"), "")
                }
                .filter { it.isNotBlank() }
            else -> rawText
                .replace("\r\n", "\n")
                .split(Regex("\n{2,}"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }

        val safeParagraphs = if (paragraphs.isEmpty()) {
            listOf("(This document is empty.)")
        } else {
            paragraphs
        }

        val chapters = safeParagraphs.chunked(PARAGRAPHS_PER_TEXT_CHAPTER).mapIndexed { index, chunk ->
            BookChapter(
                index = index,
                title = "Section ${index + 1}",
                paragraphs = chunk
            )
        }

        return ParsedBookContent.Reflowable(
            title = cleanTitle,
            author = format.label,
            chapters = chapters
        )
    }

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

    private fun findOpfPath(containerBytes: ByteArray?): String? {
        if (containerBytes == null) return null
        return runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(containerBytes.inputStream(), StandardCharsets.UTF_8.name())
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "rootfile") {
                    val fullPath = parser.getAttributeValue(null, "full-path")
                    if (!fullPath.isNullOrBlank() && SafUriValidator.isSafeArchiveEntryName(fullPath)) {
                        return@runCatching fullPath
                    }
                }
                event = parser.next()
            }
            null
        }.getOrNull()
    }

    private data class OpfMetadata(
        val title: String?,
        val author: String?,
        val spinePaths: List<String>
    )

    private fun parseOpf(opfPath: String, opfBytes: ByteArray?): OpfMetadata? {
        if (opfBytes == null) return null
        val baseDir = opfPath.substringBeforeLast('/', "")
        val manifest = HashMap<String, String>()
        val spineIds = mutableListOf<String>()
        var title: String? = null
        var author: String? = null

        return runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setInput(opfBytes.inputStream(), StandardCharsets.UTF_8.name())
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "title" -> if (title == null) title = runCatching { parser.nextText().trim() }.getOrNull()
                        "creator" -> if (author == null) author = runCatching { parser.nextText().trim() }.getOrNull()
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id")
                            val href = parser.getAttributeValue(null, "href")
                            val mediaType = parser.getAttributeValue(null, "media-type")
                            if (!id.isNullOrBlank() && !href.isNullOrBlank() &&
                                (mediaType == null || mediaType.contains("html", ignoreCase = true) || mediaType.contains("xml", ignoreCase = true))
                            ) {
                                val resolved = if (baseDir.isBlank()) href else "$baseDir/$href"
                                if (SafUriValidator.isSafeArchiveEntryName(resolved)) {
                                    manifest[id] = resolved
                                }
                            }
                        }
                        "itemref" -> {
                            val idref = parser.getAttributeValue(null, "idref")
                            if (!idref.isNullOrBlank()) spineIds += idref
                        }
                    }
                }
                event = parser.next()
            }
            val spinePaths = spineIds.mapNotNull { manifest[it] }
            OpfMetadata(title = title, author = author, spinePaths = spinePaths)
        }.getOrNull()
    }

    private fun extractHtmlTitle(html: String): String? {
        val heading = Regex("<h[1-3][^>]*>(.*?)</h[1-3]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)
        val raw = heading ?: Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)
        return raw?.let { decodeHtmlEntities(it.replace(Regex("<[^>]+>"), " ")).trim() }
            ?.takeIf { it.isNotBlank() && it.length <= 120 }
    }

    private fun extractParagraphsFromHtml(html: String): List<String> {
        val strippedScripts = html
            .replace(Regex("<(script|style|head)[^>]*>.*?</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("</?(p|div|h[1-6]|li|br|blockquote|section|article)[^>]*>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<[^>]+>"), " ")
        return decodeHtmlEntities(strippedScripts)
            .split(Regex("\n{2,}"))
            .map { line -> line.replace(Regex("[ \\t\\r\\n]+"), " ").trim() }
            .filter { it.isNotBlank() }
    }

    private fun decodeHtmlEntities(text: String): String = text
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
        .replace("&hellip;", "…")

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
