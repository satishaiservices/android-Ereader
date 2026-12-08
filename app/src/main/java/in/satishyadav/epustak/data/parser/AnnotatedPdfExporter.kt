package `in`.satishyadav.epustak.data.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import `in`.satishyadav.epustak.core.security.NormalizedStrokeSerializer
import `in`.satishyadav.epustak.core.security.SafUriValidator
import `in`.satishyadav.epustak.core.security.UriValidationResult
import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.AnnotationNote
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.DocumentBlock
import `in`.satishyadav.epustak.domain.model.Highlight
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Exports an annotated copy of any open document as a new PDF via SAF CreateDocument,
 * burning in highlights, freehand ink strokes, and margin notes without modifying the original file.
 */
class AnnotatedPdfExporter(private val context: Context) {

    suspend fun export(
        book: Book,
        content: ParsedBookContent,
        highlights: List<Highlight>,
        annotations: List<AnnotationNote>,
        outputUriString: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val outUri = Uri.parse(outputUriString)
            if (SafUriValidator.validateSafUri(outUri) is UriValidationResult.Invalid) {
                return@withContext Result.failure(SecurityException("Blocked unsafe export URI."))
            }

            val outStream = context.contentResolver.openOutputStream(outUri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file for PDF export."))

            val pdfDoc = PdfDocument()
            try {
                when (content) {
                    is ParsedBookContent.PdfDocument -> {
                        exportFromPdfSource(pdfDoc, book.uriString, highlights, annotations)
                    }
                    is ParsedBookContent.Reflowable -> {
                        exportFromReflowable(pdfDoc, book.title, content, highlights, annotations)
                    }
                    is ParsedBookContent.Presentation -> {
                        exportFromPresentation(pdfDoc, book.title, content, highlights, annotations)
                    }
                    is ParsedBookContent.Spreadsheet -> {
                        exportFromSpreadsheet(pdfDoc, book.title, content, highlights, annotations)
                    }
                }

                outStream.use { stream ->
                    pdfDoc.writeTo(stream)
                    stream.flush()
                }
            } finally {
                pdfDoc.close()
            }

            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Export failed: ${t.message}", t))
        }
    }

    private fun exportFromPdfSource(
        pdfDoc: PdfDocument,
        sourceUriString: String,
        highlights: List<Highlight>,
        annotations: List<AnnotationNote>
    ) {
        val srcUri = Uri.parse(sourceUriString)
        val pfd = context.contentResolver.openFileDescriptor(srcUri, "r")
            ?: throw IllegalStateException("Cannot open source PDF for export.")

        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                for (pageIndex in 0 until renderer.pageCount) {
                    renderer.openPage(pageIndex).use { srcPage ->
                        val pageW = srcPage.width.coerceIn(300, 1400)
                        val pageH = srcPage.height.coerceIn(300, 2000)

                        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex + 1).create()
                        val page = pdfDoc.startPage(pageInfo)
                        val canvas = page.canvas

                        val bitmap = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        canvas.drawBitmap(bitmap, 0f, 0f, null)
                        bitmap.recycle()

                        val pageHighlights = highlights.filter { it.sectionIndex == pageIndex }
                        val pageAnnotations = annotations.filter { it.sectionIndex == pageIndex }

                        burnSectionOverlays(canvas, pageW.toFloat(), pageH.toFloat(), pageHighlights, pageAnnotations)
                        pdfDoc.finishPage(page)
                    }
                }
            }
        }
    }

    private fun exportFromReflowable(
        pdfDoc: PdfDocument,
        title: String,
        content: ParsedBookContent.Reflowable,
        highlights: List<Highlight>,
        annotations: List<AnnotationNote>
    ) {
        val pageW = 595
        val pageH = 842
        val margin = 44f
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(92, 52, 30)
            textSize = 15f
            isFakeBoldText = true
        }

        var pageNum = 1
        content.sections.forEach { section ->
            var pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create()
            var page = pdfDoc.startPage(pageInfo)
            var canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var y = margin
            val contentWidth = (pageW - margin * 2).toInt()
            canvas.drawText("${title.take(40)} — ${section.title.take(40)}", margin, y, headingPaint)
            y += 24f

            val sectionHighlights = highlights.filter { it.sectionIndex == section.index }
            val sectionAnnotations = annotations.filter { it.sectionIndex == section.index }

            section.blocks.forEachIndexed { blkIdx, block ->
                val text = when (block) {
                    is DocumentBlock.Heading -> block.text
                    is DocumentBlock.Paragraph -> block.plainText
                    is DocumentBlock.BulletList -> block.items.joinToString("\n") { runs ->
                        "• " + runs.joinToString("") { it.text }
                    }
                    is DocumentBlock.TableBlock -> (listOf(block.headers) + block.rows)
                        .joinToString("\n") { row -> row.joinToString(" | ") }
                    is DocumentBlock.ImageBlock -> "[Embedded Image]"
                }
                if (text.isBlank()) return@forEachIndexed

                val layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, contentWidth)
                    .setLineSpacing(2f, 1.15f)
                    .build()

                if (y + layout.height > pageH - margin) {
                    burnSectionOverlays(canvas, pageW.toFloat(), pageH.toFloat(), emptyList(), sectionAnnotations)
                    pdfDoc.finishPage(page)
                    pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create()
                    page = pdfDoc.startPage(pageInfo)
                    canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    y = margin
                }

                val matchedHighlight = sectionHighlights.firstOrNull { hl ->
                    val snippet = hl.selectedText.trim()
                    (snippet.isNotEmpty() && text.contains(snippet)) ||
                        (hl.startOffset == blkIdx && hl.endOffset == blkIdx + 1)
                }
                matchedHighlight?.let { hl ->
                    val hlPaint = Paint().apply {
                        color = argbHighlightDayColor(hl.colorId)
                        alpha = 110
                    }
                    canvas.drawRect(margin - 4f, y - 2f, pageW - margin + 4f, y + layout.height + 2f, hlPaint)
                }

                canvas.save()
                canvas.translate(margin, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 10f
            }

            burnSectionOverlays(canvas, pageW.toFloat(), pageH.toFloat(), emptyList(), sectionAnnotations)
            pdfDoc.finishPage(page)
        }
    }

    private fun exportFromPresentation(
        pdfDoc: PdfDocument,
        title: String,
        content: ParsedBookContent.Presentation,
        highlights: List<Highlight>,
        annotations: List<AnnotationNote>
    ) {
        val pageW = 842
        val pageH = 595
        val margin = 40f
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 12f
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(92, 52, 30)
            textSize = 16f
            isFakeBoldText = true
        }

        content.slides.forEachIndexed { idx, slide ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
            val page = pdfDoc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var y = margin
            canvas.drawText("$title — Slide ${idx + 1}: ${slide.title}", margin, y, headingPaint)
            y += 26f

            val bodyText = buildString {
                slide.blocks.forEach { block ->
                    when (block) {
                        is DocumentBlock.Heading -> appendLine(block.text)
                        is DocumentBlock.Paragraph -> appendLine(block.plainText)
                        is DocumentBlock.BulletList -> block.items.forEach { runs ->
                            appendLine("• ${runs.joinToString("") { it.text }}")
                        }
                        is DocumentBlock.TableBlock -> (listOf(block.headers) + block.rows).forEach {
                            appendLine(it.joinToString(" | "))
                        }
                        is DocumentBlock.ImageBlock -> appendLine("[Image]")
                    }
                }
                if (slide.speakerNotes.isNotBlank()) {
                    appendLine()
                    appendLine("Notes: ${slide.speakerNotes}")
                }
            }

            if (bodyText.isNotBlank()) {
                val layout = StaticLayout.Builder.obtain(
                    bodyText,
                    0,
                    bodyText.length,
                    textPaint,
                    (pageW - margin * 2).toInt()
                ).build()
                canvas.save()
                canvas.translate(margin, y)
                layout.draw(canvas)
                canvas.restore()
            }

            val slideAnnotations = annotations.filter { it.sectionIndex == idx }
            val slideHighlights = highlights.filter { it.sectionIndex == idx }
            burnSectionOverlays(canvas, pageW.toFloat(), pageH.toFloat(), slideHighlights, slideAnnotations)
            pdfDoc.finishPage(page)
        }
    }

    private fun exportFromSpreadsheet(
        pdfDoc: PdfDocument,
        title: String,
        content: ParsedBookContent.Spreadsheet,
        highlights: List<Highlight>,
        annotations: List<AnnotationNote>
    ) {
        val pageW = 842
        val pageH = 595
        val margin = 36f
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10f
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(92, 52, 30)
            textSize = 14f
            isFakeBoldText = true
        }

        content.sheets.forEachIndexed { idx, sheet ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
            val page = pdfDoc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            canvas.drawText("$title — ${sheet.name}", margin, margin, headingPaint)
            val previewText = (listOf(sheet.headers) + sheet.rows.take(40))
                .joinToString("\n") { it.joinToString("  |  ") }

            val layout = StaticLayout.Builder.obtain(
                previewText,
                0,
                previewText.length,
                textPaint,
                (pageW - margin * 2).toInt()
            ).build()
            canvas.save()
            canvas.translate(margin, margin + 22f)
            layout.draw(canvas)
            canvas.restore()

            burnSectionOverlays(
                canvas,
                pageW.toFloat(),
                pageH.toFloat(),
                highlights.filter { it.sectionIndex == idx },
                annotations.filter { it.sectionIndex == idx }
            )
            pdfDoc.finishPage(page)
        }
    }

    private fun burnSectionOverlays(
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        highlights: List<Highlight>,
        annotations: List<AnnotationNote>
    ) {
        // Burn ink strokes (normalized 0..1)
        for (note in annotations) {
            if (note.mode == AnnotationMode.INK_STROKE) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = argbPenDayColor(note.colorId)
                    alpha = 210
                    style = Paint.Style.STROKE
                    strokeWidth = 3.2f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val strokes = NormalizedStrokeSerializer.decodeStrokes(note.strokePathJson)
                for (pts in strokes) {
                    if (pts.size < 2) continue
                    val path = Path().apply {
                        moveTo(pts.first().x * pageW, pts.first().y * pageH)
                        for (i in 1 until pts.size) {
                            lineTo(pts[i].x * pageW, pts[i].y * pageH)
                        }
                    }
                    canvas.drawPath(path, paint)
                }
            }
        }

        // Burn margin notes and highlight notes summary box at bottom
        val textNotes = annotations.filter { it.mode == AnnotationMode.MARGIN_NOTE && it.noteText.isNotBlank() }
        val noteLines = buildList {
            highlights.forEach { add("Highlight: ${it.selectedText.take(80)}") }
            textNotes.forEach { add("Note: ${it.noteText.take(100)}") }
        }
        if (noteLines.isNotEmpty()) {
            val boxTop = (pageH - 20f - noteLines.size.coerceAtMost(5) * 16f).coerceAtLeast(pageH * 0.65f)
            val bgPaint = Paint().apply {
                color = Color.rgb(250, 244, 238)
                alpha = 230
            }
            val borderPaint = Paint().apply {
                color = Color.rgb(92, 52, 30)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val rect = RectF(24f, boxTop, pageW - 24f, pageH - 16f)
            canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
            canvas.drawRoundRect(rect, 8f, 8f, borderPaint)

            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(35, 21, 13)
                textSize = 9.5f
            }
            var ny = boxTop + 14f
            for (line in noteLines.take(5)) {
                canvas.drawText(line, 32f, ny, notePaint)
                ny += 14f
            }
        }
    }

    private fun argbHighlightDayColor(colorId: Int): Int = when (colorId) {
        1 -> Color.rgb(0xFF, 0xF1, 0x76)
        2 -> Color.rgb(0xA5, 0xD6, 0xA7)
        3 -> Color.rgb(0x81, 0xD4, 0xFA)
        4 -> Color.rgb(0xF4, 0x8F, 0xB1)
        else -> Color.rgb(0xFF, 0xCC, 0x80)
    }

    private fun argbPenDayColor(colorId: Int): Int = when (colorId) {
        1 -> Color.rgb(0xC6, 0x28, 0x28)
        2 -> Color.rgb(0x15, 0x65, 0xC0)
        3 -> Color.rgb(0x00, 0x69, 0x5C)
        4 -> Color.rgb(0x2E, 0x7D, 0x32)
        else -> Color.rgb(0x1A, 0x1A, 0x1A)
    }
}
