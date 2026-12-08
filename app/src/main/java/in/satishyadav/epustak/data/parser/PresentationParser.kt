package `in`.satishyadav.epustak.data.parser

import `in`.satishyadav.epustak.domain.model.DocumentBlock
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.model.PresentationSlide
import `in`.satishyadav.epustak.domain.model.StyledRun
import org.apache.poi.hslf.usermodel.HSLFPictureShape
import org.apache.poi.hslf.usermodel.HSLFSlideShow
import org.apache.poi.hslf.usermodel.HSLFTable
import org.apache.poi.hslf.usermodel.HSLFTextShape
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFPictureShape
import org.apache.poi.xslf.usermodel.XSLFTable
import org.apache.poi.xslf.usermodel.XSLFTextShape
import java.io.InputStream

/**
 * Apache POI PowerPoint parser for modern .pptx (XMLSlideShow) and legacy .ppt (HSLFSlideShow),
 * extracting slide titles, bullet runs, tables, embedded images, and speaker notes.
 */
object PresentationParser {

    fun parsePptx(inputStream: InputStream, fallbackTitle: String): ParsedBookContent.Presentation {
        val slides = mutableListOf<PresentationSlide>()

        XMLSlideShow(inputStream).use { show ->
            show.slides.forEachIndexed { idx, slide ->
                val title = slide.title?.trim().orEmpty().ifBlank { "Slide ${idx + 1}" }
                val blocks = mutableListOf<DocumentBlock>()
                val images = mutableListOf<ByteArray>()
                val bulletItems = mutableListOf<List<StyledRun>>()

                fun flushBullets() {
                    if (bulletItems.isNotEmpty()) {
                        blocks += DocumentBlock.BulletList(bulletItems.toList())
                        bulletItems.clear()
                    }
                }

                for (shape in slide.shapes) {
                    when (shape) {
                        is XSLFTextShape -> {
                            for (p in shape.textParagraphs) {
                                val runs = p.textRuns.mapNotNull { r ->
                                    val txt = r.rawText.orEmpty()
                                    if (txt.isEmpty()) null
                                    else StyledRun(txt, isBold = r.isBold, isItalic = r.isItalic)
                                }
                                val plain = runs.joinToString("") { it.text }.trim()
                                if (plain.isEmpty() || plain == title) continue

                                if (p.isBullet) {
                                    bulletItems += runs
                                } else {
                                    flushBullets()
                                    blocks += DocumentBlock.Paragraph(runs)
                                }
                            }
                        }
                        is XSLFTable -> {
                            flushBullets()
                            val tableRows = shape.rows.map { row ->
                                row.cells.map { it.text.trim() }
                            }.filter { r -> r.any { it.isNotBlank() } }
                            if (tableRows.isNotEmpty()) {
                                blocks += DocumentBlock.TableBlock(
                                    headers = tableRows.first(),
                                    rows = tableRows.drop(1)
                                )
                            }
                        }
                        is XSLFPictureShape -> {
                            runCatching { shape.pictureData?.data }.getOrNull()?.let { bytes ->
                                if (bytes.isNotEmpty()) images += bytes
                            }
                        }
                    }
                }
                flushBullets()

                val notesText = runCatching {
                    slide.notes?.shapes
                        ?.filterIsInstance<XSLFTextShape>()
                        ?.flatMap { it.textParagraphs }
                        ?.joinToString("\n") { p -> p.textRuns.joinToString("") { it.rawText.orEmpty() } }
                        ?.trim()
                        .orEmpty()
                }.getOrDefault("")

                slides += PresentationSlide(
                    index = idx,
                    title = title,
                    blocks = blocks,
                    images = images,
                    speakerNotes = notesText
                )
            }
        }

        return ParsedBookContent.Presentation(
            title = fallbackTitle.ifBlank { "Presentation" },
            slides = slides.ifEmpty {
                listOf(PresentationSlide(0, "Empty Presentation", emptyList(), emptyList(), ""))
            }
        )
    }

    fun parseLegacyPpt(inputStream: InputStream, fallbackTitle: String): ParsedBookContent.Presentation {
        val slides = mutableListOf<PresentationSlide>()

        HSLFSlideShow(inputStream).use { show ->
            show.slides.forEachIndexed { idx, slide ->
                val title = slide.title?.trim().orEmpty().ifBlank { "Slide ${idx + 1}" }
                val blocks = mutableListOf<DocumentBlock>()
                val images = mutableListOf<ByteArray>()
                val bulletItems = mutableListOf<List<StyledRun>>()

                fun flushBullets() {
                    if (bulletItems.isNotEmpty()) {
                        blocks += DocumentBlock.BulletList(bulletItems.toList())
                        bulletItems.clear()
                    }
                }

                for (shape in slide.shapes) {
                    when (shape) {
                        is HSLFTextShape -> {
                            for (p in shape.textParagraphs) {
                                val runs = p.textRuns.mapNotNull { r ->
                                    val txt = r.rawText.orEmpty().replace("\r", "")
                                    if (txt.isEmpty()) null
                                    else StyledRun(txt, isBold = r.isBold, isItalic = r.isItalic)
                                }
                                val plain = runs.joinToString("") { it.text }.trim()
                                if (plain.isEmpty() || plain == title) continue

                                if (p.isBullet) {
                                    bulletItems += runs
                                } else {
                                    flushBullets()
                                    blocks += DocumentBlock.Paragraph(runs)
                                }
                            }
                        }
                        is HSLFTable -> {
                            flushBullets()
                            val tableRows = (0 until shape.numberOfRows).map { r ->
                                (0 until shape.numberOfColumns).map { c ->
                                    shape.getCell(r, c)?.text?.trim().orEmpty()
                                }
                            }.filter { row -> row.any { it.isNotBlank() } }
                            if (tableRows.isNotEmpty()) {
                                blocks += DocumentBlock.TableBlock(
                                    headers = tableRows.first(),
                                    rows = tableRows.drop(1)
                                )
                            }
                        }
                        is HSLFPictureShape -> {
                            runCatching { shape.pictureData?.data }.getOrNull()?.let { bytes ->
                                if (bytes.isNotEmpty()) images += bytes
                            }
                        }
                    }
                }
                flushBullets()

                val notesText = runCatching {
                    slide.notes?.shapes
                        ?.filterIsInstance<XSLFTextShape>()
                        ?.flatMap { it.textParagraphs }
                        ?.joinToString("\n") { p -> p.textRuns.joinToString("") { it.rawText.orEmpty() } }
                        ?.trim()
                        .orEmpty()
                }.getOrDefault("")

                slides += PresentationSlide(
                    index = idx,
                    title = title,
                    blocks = blocks,
                    images = images,
                    speakerNotes = notesText
                )
            }
        }

        return ParsedBookContent.Presentation(
            title = fallbackTitle.ifBlank { "Legacy Presentation" },
            slides = slides.ifEmpty {
                listOf(PresentationSlide(0, "Empty Presentation", emptyList(), emptyList(), ""))
            }
        )
    }
}
