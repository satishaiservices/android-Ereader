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
    val fileHash: String,
    val uriString: String,
    val displayName: String,
    val fileExtension: String,
    val fileSizeBytes: Long,
    val title: String,
    val author: String,
    val totalPagesOrChapters: Int,
    val lastPositionIndex: Int = 0,
    val lastScrollOffset: Float = 0f,
    val isFavorite: Boolean = false,
    val lastOpenedEpochMs: Long,
    val dateAddedEpochMs: Long
) {
    val format: BookFormat
        get() = BookFormat.fromFileNameOrMime(
            fileName = if (fileExtension.isNotBlank()) "doc.$fileExtension" else displayName,
            mimeType = null
        )

    val progressPercent: Float
        get() {
            val total = totalPagesOrChapters.coerceAtLeast(1)
            val base = lastPositionIndex.coerceIn(0, total - 1).toFloat()
            val fraction = lastScrollOffset.coerceIn(0f, 1f)
            return ((base + fraction.coerceAtLeast(if (total == 1) fraction else 0.05f)) / total.toFloat())
                .coerceIn(0f, 1f)
        }
}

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
    val fileHash: String,
    val unitIndex: Int,
    val scrollOffset: Float = 0f,
    val label: String,
    val excerpt: String,
    val createdAtEpochMs: Long
)

data class Highlight(
    val id: Long = 0L,
    val fileHash: String,
    val sectionIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
    val selectedText: String,
    val colorId: Int,
    val createdAtEpochMs: Long
)

enum class AnnotationMode {
    INK_STROKE,
    MARGIN_NOTE;

    companion object {
        fun fromRaw(raw: String): AnnotationMode =
            entries.firstOrNull { it.name == raw } ?: MARGIN_NOTE
    }
}

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class AnnotationNote(
    val id: Long = 0L,
    val fileHash: String,
    val sectionIndex: Int,
    val mode: AnnotationMode,
    val colorId: Int,
    val strokePathJson: String,
    val anchorRectJson: String,
    val noteText: String,
    val createdAtEpochMs: Long
)

data class DictionaryEntry(
    val word: String,
    val lemma: String,
    val phonetic: String,
    val partOfSpeech: String,
    val definition: String,
    val usageExample: String,
    val synonyms: List<String>,
    val lookupDurationMs: Long = 0L
)
