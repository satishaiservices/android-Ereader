package `in`.satishyadav.epustak

import `in`.satishyadav.epustak.data.parser.SpreadsheetParser
import `in`.satishyadav.epustak.data.parser.TextMarkupParser
import `in`.satishyadav.epustak.domain.model.BookFormat
import `in`.satishyadav.epustak.domain.model.DocumentBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class MultiFormatParserTest {

    @Test
    fun `BookFormat recognizes all 14 supported extensions`() {
        val expected = mapOf(
            "novel.epub" to BookFormat.EPUB,
            "paper.pdf" to BookFormat.PDF,
            "report.docx" to BookFormat.DOCX,
            "legacy.doc" to BookFormat.DOC,
            "sheet.xlsx" to BookFormat.XLSX,
            "legacy.xls" to BookFormat.XLS,
            "slides.pptx" to BookFormat.PPTX,
            "legacy.ppt" to BookFormat.PPT,
            "notes.txt" to BookFormat.TXT,
            "readme.md" to BookFormat.MD,
            "page.html" to BookFormat.HTML,
            "data.csv" to BookFormat.CSV,
            "letter.rtf" to BookFormat.RTF
        )
        for ((name, fmt) in expected) {
            assertEquals(fmt, BookFormat.fromFileNameOrMime(name, null))
        }
    }

    @Test
    fun `streaming CSV parser handles quoted commas and escaped quotes`() {
        val csv = "Title,Author,Notes\n\"Book, Vol 1\",Alice,\"She said \"\"Hello\"\"\"\n"
        val sheet = SpreadsheetParser.parseCsv(
            ByteArrayInputStream(csv.toByteArray(StandardCharsets.UTF_8)),
            "Books"
        ).sheets.first()

        assertEquals(listOf("Title", "Author", "Notes"), sheet.headers)
        assertEquals(1, sheet.rows.size)
        assertEquals("Book, Vol 1", sheet.rows[0][0])
        assertEquals("Alice", sheet.rows[0][1])
        assertEquals("She said \"Hello\"", sheet.rows[0][2])
    }

    @Test
    fun `RTF parser extracts styled bold and italic runs while stripping headers`() {
        val rtf = "{\\rtf1\\ansi{\\fonttbl{\\f0 Arial;}}Hello \\b bold\\b0  and \\i italic\\i0 !\\par Second line.}"
        val blocks = TextMarkupParser.parseRtfBlocks(rtf)

        assertEquals(2, blocks.size)
        val first = blocks[0] as DocumentBlock.Paragraph
        assertEquals("Hello bold and italic!", first.plainText)
        assertTrue(first.runs.any { it.text == "bold" && it.isBold })
        assertTrue(first.runs.any { it.text == "italic" && it.isItalic })
        val second = blocks[1] as DocumentBlock.Paragraph
        assertEquals("Second line.", second.plainText)
    }

    @Test
    fun `Markdown parser parses headings, lists, tables, and inline formatting`() {
        val md = """
            # Chapter One
            This has **bold** and *italic*.

            - First item
            - Second item

            | Key | Value |
            | --- | --- |
            | A | 1 |
        """.trimIndent()

        val blocks = TextMarkupParser.parseMarkdownBlocks(md)
        assertTrue(blocks[0] is DocumentBlock.Heading)
        assertTrue(blocks[1] is DocumentBlock.Paragraph)
        assertTrue(blocks[2] is DocumentBlock.BulletList)
        assertTrue(blocks[3] is DocumentBlock.TableBlock)
    }
}
