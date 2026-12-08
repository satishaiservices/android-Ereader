package `in`.satishyadav.epustak.domain.model

enum class BookFormat(val label: String) {
    EPUB("EPUB"),
    PDF("PDF"),
    TXT("TXT"),
    MD("Markdown"),
    HTML("HTML"),
    UNKNOWN("Document");

    companion object {
        fun fromFileNameOrMime(fileName: String, mimeType: String?): BookFormat {
            val lowerName = fileName.lowercase()
            return when {
                lowerName.endsWith(".epub") || mimeType == "application/epub+zip" -> EPUB
                lowerName.endsWith(".pdf") || mimeType == "application/pdf" -> PDF
                lowerName.endsWith(".md") || lowerName.endsWith(".markdown") || mimeType == "text/markdown" -> MD
                lowerName.endsWith(".html") || lowerName.endsWith(".htm") || mimeType == "text/html" -> HTML
                lowerName.endsWith(".txt") || mimeType?.startsWith("text/plain") == true -> TXT
                else -> UNKNOWN
            }
        }
    }
}

data class Book(
    val id: Long = 0L,
    val title: String,
    val author: String,
    val uriString: String,
    val format: BookFormat,
    val fileSizeBytes: Long,
    val totalUnits: Int,
    val currentUnitIndex: Int = 0,
    val scrollOffset: Int = 0,
    val progressPercent: Float = 0f,
    val addedAtEpochMs: Long,
    val lastOpenedAtEpochMs: Long
)

data class BookChapter(
    val index: Int,
    val title: String,
    val paragraphs: List<String>
)

sealed interface ParsedBookContent {
    data class Reflowable(
        val title: String,
        val author: String,
        val chapters: List<BookChapter>
    ) : ParsedBookContent

    data class PdfDocument(
        val title: String,
        val pageCount: Int,
        val uriString: String
    ) : ParsedBookContent
}

data class Bookmark(
    val id: Long = 0L,
    val bookId: Long,
    val unitIndex: Int,
    val label: String,
    val excerpt: String,
    val createdAtEpochMs: Long
)
