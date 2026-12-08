package `in`.satishyadav.epustak.data.parser

import `in`.satishyadav.epustak.domain.model.DocumentBlock
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.model.ReflowableSection
import `in`.satishyadav.epustak.domain.model.StyledRun
import `in`.satishyadav.epustak.domain.model.TocEntry
import org.apache.poi.hwpf.HWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable
import java.io.InputStream

/**
 * Apache POI parser for modern Word (.docx via XWPFDocument) and legacy binary (.doc via HWPFDocument).
 */
object WordDocumentParser {

    private const val BLOCKS_PER_SECTION = 45

    fun parseDocx(inputStream: InputStream, fallbackTitle: String): ParsedBookContent.Reflowable {
        val blocks = mutableListOf<DocumentBlock>()
        val pendingBullets = mutableListOf<List<StyledRun>>()

        fun flushBullets() {
            if (pendingBullets.isNotEmpty()) {
                blocks += DocumentBlock.BulletList(pendingBullets.toList())
                pendingBullets.clear()
            }
        }

        XWPFDocument(inputStream).use { doc ->
            for (element in doc.bodyElements) {
                when (element) {
                    is XWPFParagraph -> {
                        val runs = element.runs.flatMap { run ->
                            val pictureBlocks = run.embeddedPictures.mapNotNull { pic ->
                                pic.pictureData?.data?.let { DocumentBlock.ImageBlock(it) }
                            }
                            pictureBlocks.forEach { img ->
                                flushBullets()
                                blocks += img
                            }
                            val text = run.text().orEmpty()
                            if (text.isNotEmpty()) {
                                listOf(
                                    StyledRun(
                                        text = text,
                                        isBold = run.isBold,
                                        isItalic = run.isItalic
                                    )
                                )
                            } else emptyList()
                        }

                        val plain = runs.joinToString("") { it.text }.trim()
                        if (plain.isEmpty()) continue

                        val styleName = element.style.orEmpty().lowercase()
                        val headingLevel = when {
                            styleName.contains("title") -> 1
                            styleName.contains("heading1") || styleName.contains("heading 1") -> 1
                            styleName.contains("heading2") || styleName.contains("heading 2") -> 2
                            styleName.contains("heading3") || styleName.contains("heading 3") -> 3
                            styleName.contains("heading") -> 2
                            else -> 0
                        }

                        when {
                            headingLevel > 0 -> {
                                flushBullets()
                                blocks += DocumentBlock.Heading(headingLevel, plain)
                            }
                            element.numID != null -> {
                                pendingBullets += runs
                            }
                            else -> {
                                flushBullets()
                                blocks += DocumentBlock.Paragraph(runs)
                            }
                        }
                    }

                    is XWPFTable -> {
                        flushBullets()
                        val allRows = element.rows.map { row ->
                            row.tableCells.map { cell -> cell.text.trim() }
                        }.filter { r -> r.any { it.isNotBlank() } }

                        if (allRows.isNotEmpty()) {
                            blocks += DocumentBlock.TableBlock(
                                headers = allRows.first(),
                                rows = allRows.drop(1)
                            )
                        }
                    }
                }
            }
            flushBullets()
        }

        return chunkBlocksIntoReflowable(
            title = fallbackTitle.ifBlank { "Word Document" },
            author = "Word (.docx)",
            blocks = blocks
        )
    }

    fun parseLegacyDoc(inputStream: InputStream, fallbackTitle: String): ParsedBookContent.Reflowable {
        val blocks = mutableListOf<DocumentBlock>()
        val pendingTableRows = mutableListOf<List<String>>()

        fun flushTable() {
            if (pendingTableRows.isNotEmpty()) {
                blocks += DocumentBlock.TableBlock(
                    headers = pendingTableRows.first(),
                    rows = pendingTableRows.drop(1)
                )
                pendingTableRows.clear()
            }
        }

        HWPFDocument(inputStream).use { doc ->
            val range = doc.range
            for (i in 0 until range.numParagraphs()) {
                val p = range.getParagraph(i)
                if (p.isInTable) {
                    val raw = p.text().replace("\r", "").trimEnd('\u0007')
                    val cells = raw.split('\u0007').map { it.trim() }
                    if (cells.any { it.isNotBlank() }) {
                        pendingTableRows += cells
                    }
                    continue
                } else {
                    flushTable()
                }

                val runs = mutableListOf<StyledRun>()
                for (j in 0 until p.numCharacterRuns()) {
                    val cr = p.getCharacterRun(j)
                    val txt = cr.text().replace("\r", "").replace("\u0007", "")
                    if (txt.isNotEmpty()) {
                        runs += StyledRun(text = txt, isBold = cr.isBold, isItalic = cr.isItalic)
                    }
                }

                val plain = runs.joinToString("") { it.text }.trim()
                if (plain.isNotEmpty()) {
                    if (p.lvl in 0..2 && runs.all { it.isBold } && plain.length <= 90) {
                        blocks += DocumentBlock.Heading(level = (p.lvl + 1).coerceIn(1, 3), text = plain)
                    } else {
                        blocks += DocumentBlock.Paragraph(runs)
                    }
                }
            }
            flushTable()

            runCatching {
                doc.picturesTable?.allPictures?.forEach { pic ->
                    val bytes = pic.content
                    if (bytes != null && bytes.isNotEmpty()) {
                        blocks += DocumentBlock.ImageBlock(bytes)
                    }
                }
            }
        }

        return chunkBlocksIntoReflowable(
            title = fallbackTitle.ifBlank { "Legacy Word Document" },
            author = "Word (.doc)",
            blocks = blocks
        )
    }

    private fun chunkBlocksIntoReflowable(
        title: String,
        author: String,
        blocks: List<DocumentBlock>
    ): ParsedBookContent.Reflowable {
        val safeBlocks = blocks.ifEmpty {
            listOf(DocumentBlock.Paragraph(listOf(StyledRun("(Document contains no readable content.)"))))
        }
        val sections = safeBlocks.chunked(BLOCKS_PER_SECTION).mapIndexed { index, chunk ->
            val sectionTitle = chunk.filterIsInstance<DocumentBlock.Heading>().firstOrNull()?.text
                ?: "Section ${index + 1}"
            ReflowableSection(index = index, title = sectionTitle, blocks = chunk)
        }
        val toc = sections.map { TocEntry(it.title, it.index) }
        return ParsedBookContent.Reflowable(
            title = title,
            author = author,
            tocEntries = toc,
            sections = sections
        )
    }
}
