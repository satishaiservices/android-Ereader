package `in`.satishyadav.epustak.domain.model

enum class BookFormat(val label: String) {
    EPUB("EPUB"),
    PDF("PDF"),
    DOCX("DOCX"),
    DOC("DOC"),
    XLSX("XLSX"),
    XLS("XLS"),
    PPTX("PPTX"),
    PPT("PPT"),
    TXT("TXT"),
    MD("Markdown"),
    HTML("HTML"),
    CSV("CSV"),
    RTF("RTF"),
    UNKNOWN("Document");

    companion object {
        fun fromFileNameOrMime(fileName: String, mimeType: String?): BookFormat {
            val lowerName = fileName.lowercase()
            return when {
                lowerName.endsWith(".epub") || mimeType == "application/epub+zip" -> EPUB
                lowerName.endsWith(".pdf") || mimeType == "application/pdf" -> PDF
                lowerName.endsWith(".docx") || mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> DOCX
                lowerName.endsWith(".doc") || mimeType == "application/msword" -> DOC
                lowerName.endsWith(".xlsx") || mimeType == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> XLSX
                lowerName.endsWith(".xls") || mimeType == "application/vnd.ms-excel" -> XLS
                lowerName.endsWith(".pptx") || mimeType == "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> PPTX
                lowerName.endsWith(".ppt") || mimeType == "application/vnd.ms-powerpoint" -> PPT
                lowerName.endsWith(".csv") || mimeType == "text/csv" || mimeType == "text/comma-separated-values" -> CSV
                lowerName.endsWith(".rtf") || mimeType == "application/rtf" || mimeType == "text/rtf" -> RTF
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

data class StyledRun(
    val text: String,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isCode: Boolean = false
)

sealed interface DocumentBlock {
    data class Heading(val level: Int, val text: String) : DocumentBlock
    data class Paragraph(val runs: List<StyledRun>) : DocumentBlock {
        val plainText: String get() = runs.joinToString("") { it.text }
    }
    data class BulletList(val items: List<List<StyledRun>>) : DocumentBlock
    data class TableBlock(val headers: List<String>, val rows: List<List<String>>) : DocumentBlock
    data class ImageBlock(val imageBytes: ByteArray, val caption: String = "") : DocumentBlock
}

data class TocEntry(
    val title: String,
    val sectionIndex: Int
)

data class ReflowableSection(
    val index: Int,
    val title: String,
    val blocks: List<DocumentBlock>
)

data class SpreadsheetSheet(
    val name: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

data class PresentationSlide(
    val index: Int,
    val title: String,
    val blocks: List<DocumentBlock>,
    val images: List<ByteArray>,
    val speakerNotes: String
)

data class PdfWordBox(
    val word: String,
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float
)

data class PdfPageTextData(
    val pageIndex: Int,
    val fullText: String,
    val wordBoxes: List<PdfWordBox>
)

data class PdfSearchMatch(
    val pageIndex: Int,
    val snippet: String
)

sealed interface ParsedBookContent {
    data class Reflowable(
        val title: String,
        val author: String,
        val tocEntries: List<TocEntry>,
        val sections: List<ReflowableSection>
    ) : ParsedBookContent

    data class Spreadsheet(
        val title: String,
        val sheets: List<SpreadsheetSheet>
    ) : ParsedBookContent

    data class Presentation(
        val title: String,
        val slides: List<PresentationSlide>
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
