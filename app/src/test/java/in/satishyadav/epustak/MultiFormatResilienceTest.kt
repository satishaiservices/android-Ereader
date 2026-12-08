package `in`.satishyadav.epustak

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import `in`.satishyadav.epustak.data.parser.DocumentParserEngine
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.BookFormat
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import kotlinx.coroutines.test.runTest
import org.apache.poi.hslf.usermodel.HSLFSlideShow
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class MultiFormatResilienceTest {

    class ResilienceSafProvider : ContentProvider() {
        companion object {
            const val AUTHORITY = "in.satishyadav.epustak.testsaf.resilience"
            val files = LinkedHashMap<String, Pair<String, ByteArray>>()
        }

        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor {
            val key = uri.lastPathSegment.orEmpty()
            val entry = files[key]
            val cursor = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
            if (entry != null) {
                cursor.addRow(arrayOf<Any>(entry.first, entry.second.size.toLong()))
            }
            return cursor
        }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val key = uri.lastPathSegment.orEmpty()
            val entry = files[key] ?: throw java.io.FileNotFoundException(uri.toString())
            val tmp = File(context!!.cacheDir, "res_${key.hashCode()}_${entry.first}")
            tmp.writeBytes(entry.second)
            return ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    @Test
    fun `valid empty truncated and corrupt files across all 13 formats never crash`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Robolectric.setupContentProvider(ResilienceSafProvider::class.java, ResilienceSafProvider.AUTHORITY)
        val engine = DocumentParserEngine(context)

        val validPayloads = linkedMapOf(
            "epub" to buildValidEpub(),
            "pdf" to buildValidPdf(),
            "docx" to buildValidDocx(),
            "xlsx" to buildValidXlsx(),
            "xls" to buildValidXls(),
            "pptx" to buildValidPptx(),
            "ppt" to buildValidPpt(),
            "txt" to "Hello plain text\n\nSecond paragraph.".toByteArray(StandardCharsets.UTF_8),
            "md" to "# Heading\n\n**Bold** and *italic*".toByteArray(StandardCharsets.UTF_8),
            "html" to "<html><body><h1>Title</h1><p>Paragraph</p></body></html>".toByteArray(StandardCharsets.UTF_8),
            "csv" to "ColA,ColB\n1,2\n3,4".toByteArray(StandardCharsets.UTF_8),
            "rtf" to "{\\rtf1\\ansi Hello \\b RTF\\b0 !}".toByteArray(StandardCharsets.UTF_8)
        )

        // Verify valid parsing succeeds for every generated format
        for ((ext, bytes) in validPayloads) {
            val key = "valid.$ext"
            ResilienceSafProvider.files[key] = key to bytes
            val uri = "content://${ResilienceSafProvider.AUTHORITY}/$key"

            val format = BookFormat.fromFileNameOrMime(key, null)
            val book = Book(
                fileHash = "hash_$ext",
                uriString = uri,
                displayName = key,
                fileExtension = ext,
                fileSizeBytes = bytes.size.toLong(),
                title = "Valid $ext",
                author = "QA",
                totalPagesOrChapters = 1,
                lastOpenedEpochMs = 0L,
                dateAddedEpochMs = 0L
            )
            // Note: PDF PdfRenderer may fail in pure JVM Robolectric shadow, which must still return safe Result
            val result = engine.parseBookContent(book)
            if (format != BookFormat.PDF) {
                assertTrue("Expected valid $ext to parse cleanly: ${result.exceptionOrNull()}", result.isSuccess)
            } else {
                // Verify pdfbox-android text/search handles valid PDF cleanly
                assertTrue(engine.extractPdfPageText(uri, 0).isSuccess)
            }
        }

        // Verify 0-byte, truncated, and corrupt files across ALL 13 formats never throw uncaught exceptions
        val allExtensions = listOf("epub", "pdf", "docx", "doc", "xlsx", "xls", "pptx", "ppt", "txt", "md", "html", "csv", "rtf")
        val corruptBytes = "CORRUPT_GARBAGE_PAYLOAD_!@#$%^&*()_0123456789".toByteArray(StandardCharsets.UTF_8)

        for (ext in allExtensions) {
            val valid = validPayloads[ext] ?: byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte())
            val cases = listOf(
                "empty.$ext" to ByteArray(0),
                "trunc.$ext" to valid.copyOf(minOf(12, valid.size)),
                "corrupt.$ext" to corruptBytes
            )
            for ((name, payload) in cases) {
                ResilienceSafProvider.files[name] = name to payload
                val uri = "content://${ResilienceSafProvider.AUTHORITY}/$name"
                val inspectResult = engine.inspectForImport(uri)
                // Must return Result.success or Result.failure without crashing
                assertTrue(inspectResult.isSuccess || inspectResult.isFailure)

                val dummyBook = Book(
                    fileHash = "res_${name.hashCode()}",
                    uriString = uri,
                    displayName = name,
                    fileExtension = ext,
                    fileSizeBytes = payload.size.toLong(),
                    title = name,
                    author = "QA",
                    totalPagesOrChapters = 1,
                    lastOpenedEpochMs = 0L,
                    dateAddedEpochMs = 0L
                )
                val parseResult = engine.parseBookContent(dummyBook)
                assertTrue(parseResult.isSuccess || parseResult.isFailure)
                if (parseResult.isSuccess && ext in listOf("txt", "md", "html", "rtf")) {
                    assertTrue(parseResult.getOrNull() is ParsedBookContent.Reflowable)
                }
            }
        }
    }

    private fun buildValidEpub(): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("META-INF/container.xml"))
            zip.write(
                """<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""".toByteArray()
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("OEBPS/content.opf"))
            zip.write(
                """<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="2.0"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>Test EPUB</dc:title><dc:creator>QA</dc:creator></metadata><manifest><item id="ch1" href="ch1.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="ch1"/></spine></package>""".toByteArray()
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("OEBPS/ch1.xhtml"))
            zip.write("<html><body><h1>Chapter 1</h1><p>EPUB test paragraph.</p></body></html>".toByteArray())
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    private fun buildValidPdf(): ByteArray {
        val out = ByteArrayOutputStream()
        PDDocument().use { doc ->
            doc.addPage(PDPage())
            doc.save(out)
        }
        return out.toByteArray()
    }

    private fun buildValidDocx(): ByteArray {
        val out = ByteArrayOutputStream()
        XWPFDocument().use { doc ->
            doc.createParagraph().createRun().setText("Word DOCX QA paragraph")
            doc.write(out)
        }
        return out.toByteArray()
    }

    private fun buildValidXlsx(): ByteArray {
        val out = ByteArrayOutputStream()
        XSSFWorkbook().use { wb ->
            val sheet = wb.createSheet("Data")
            sheet.createRow(0).createCell(0).setCellValue("Header")
            sheet.createRow(1).createCell(0).setCellValue("Value")
            wb.write(out)
        }
        return out.toByteArray()
    }

    private fun buildValidXls(): ByteArray {
        val out = ByteArrayOutputStream()
        HSSFWorkbook().use { wb ->
            val sheet = wb.createSheet("Legacy")
            sheet.createRow(0).createCell(0).setCellValue("Header")
            sheet.createRow(1).createCell(0).setCellValue("Value")
            wb.write(out)
        }
        return out.toByteArray()
    }

    private fun buildValidPptx(): ByteArray {
        val out = ByteArrayOutputStream()
        XMLSlideShow().use { show ->
            val slide = show.createSlide()
            slide.createTextBox().setText("Slide PPTX QA")
            show.write(out)
        }
        return out.toByteArray()
    }

    private fun buildValidPpt(): ByteArray {
        val out = ByteArrayOutputStream()
        HSLFSlideShow().use { show ->
            val slide = show.createSlide()
            slide.createTextBox().setText("Legacy PPT QA")
            show.write(out)
        }
        return out.toByteArray()
    }
}
