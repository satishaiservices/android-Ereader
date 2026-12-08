package `in`.satishyadav.epustak.data.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.LruCache
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import `in`.satishyadav.epustak.core.security.SafUriValidator
import `in`.satishyadav.epustak.core.security.UriValidationResult
import `in`.satishyadav.epustak.domain.model.PdfPageTextData
import `in`.satishyadav.epustak.domain.model.PdfSearchMatch
import `in`.satishyadav.epustak.domain.model.PdfWordBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Combines Android native PdfRenderer (with LRU tile caching keyed by screen width + zoom)
 * and pdfbox-android for text extraction, normalized word selection coordinates, and search.
 */
class PdfDocumentEngine(private val context: Context) {

    private val tileCache: LruCache<String, Bitmap> by lazy {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxKb / 6).coerceIn(8 * 1024, 64 * 1024)
        object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                return value.allocationByteCount / 1024
            }
        }
    }

    suspend fun readPageCount(uriString: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            if (SafUriValidator.validateSafUri(uri) is UriValidationResult.Invalid) {
                return@withContext Result.failure(SecurityException("Blocked unsafe PDF URI."))
            }
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext Result.failure(IllegalStateException("Unable to open PDF descriptor."))
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    Result.success(renderer.pageCount.coerceAtLeast(1))
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Failed to inspect PDF: ${t.message}", t))
        }
    }

    suspend fun renderTile(
        fileHash: String,
        uriString: String,
        pageIndex: Int,
        screenWidthPx: Int,
        zoomScale: Float
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val clampedZoom = zoomScale.coerceIn(1.0f, 3.0f)
            val zoomBucket = (clampedZoom * 4f).roundToInt()
            val targetWidth = (screenWidthPx * clampedZoom).roundToInt().coerceIn(420, 2600)
            val cacheKey = "$fileHash:$pageIndex:$screenWidthPx:$zoomBucket"

            tileCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) {
                    return@withContext Result.success(cached)
                }
            }

            val uri = Uri.parse(uriString)
            if (SafUriValidator.validateSafUri(uri) is UriValidationResult.Invalid) {
                return@withContext Result.failure(SecurityException("Blocked unsafe PDF URI."))
            }

            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext Result.failure(IllegalStateException("Cannot open PDF descriptor."))

            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount <= 0) {
                        return@withContext Result.failure(IllegalStateException("PDF has no pages."))
                    }
                    val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIndex).use { page ->
                        val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val height = (targetWidth * ratio).roundToInt().coerceIn(420, 3800)
                        val bitmap = Bitmap.createBitmap(targetWidth, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        tileCache.put(cacheKey, bitmap)
                        Result.success(bitmap)
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Failed to render PDF tile: ${t.message}", t))
        }
    }

    suspend fun extractPageTextAndWordBoxes(
        uriString: String,
        pageIndex: Int
    ): Result<PdfPageTextData> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            if (SafUriValidator.validateSafUri(uri) is UriValidationResult.Invalid) {
                return@withContext Result.failure(SecurityException("Blocked unsafe PDF URI."))
            }

            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Cannot open PDF stream."))

            stream.use { input ->
                PDDocument.load(input).use { doc ->
                    val pageNumber1Based = (pageIndex + 1).coerceIn(1, doc.numberOfPages.coerceAtLeast(1))
                    val cropBox = doc.getPage(pageNumber1Based - 1).cropBox
                    val pageW = cropBox.width.coerceAtLeast(1f)
                    val pageH = cropBox.height.coerceAtLeast(1f)

                    val wordBoxes = mutableListOf<PdfWordBox>()
                    val stripper = object : PDFTextStripper() {
                        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
                            super.writeString(text, textPositions)
                            if (text.isNullOrBlank() || textPositions.isNullOrEmpty()) return

                            var currentWord = StringBuilder()
                            var minX = Float.MAX_VALUE
                            var minY = Float.MAX_VALUE
                            var maxX = 0f
                            var maxY = 0f

                            fun flushWord() {
                                val cleaned = currentWord.toString()
                                    .trim { !it.isLetterOrDigit() && it != '-' }
                                if (cleaned.isNotEmpty() && maxX > minX) {
                                    wordBoxes += PdfWordBox(
                                        word = cleaned,
                                        normLeft = (minX / pageW).coerceIn(0f, 1f),
                                        normTop = (minY / pageH).coerceIn(0f, 1f),
                                        normRight = (maxX / pageW).coerceIn(0f, 1f),
                                        normBottom = (maxY / pageH).coerceIn(0f, 1f)
                                    )
                                }
                                currentWord = StringBuilder()
                                minX = Float.MAX_VALUE
                                minY = Float.MAX_VALUE
                                maxX = 0f
                                maxY = 0f
                            }

                            for (pos in textPositions) {
                                val ch = pos.unicode ?: ""
                                if (ch.isBlank()) {
                                    flushWord()
                                } else {
                                    currentWord.append(ch)
                                    val x = pos.xDirAdj
                                    val yTop = (pos.yDirAdj - pos.heightDir).coerceAtLeast(0f)
                                    val yBottom = pos.yDirAdj
                                    val xRight = pos.xDirAdj + pos.widthDirAdj
                                    if (x < minX) minX = x
                                    if (yTop < minY) minY = yTop
                                    if (xRight > maxX) maxX = xRight
                                    if (yBottom > maxY) maxY = yBottom
                                }
                            }
                            flushWord()
                        }
                    }

                    stripper.sortByPosition = true
                    stripper.startPage = pageNumber1Based
                    stripper.endPage = pageNumber1Based
                    val fullText = stripper.getText(doc).trim()

                    Result.success(
                        PdfPageTextData(
                            pageIndex = pageIndex,
                            fullText = fullText,
                            wordBoxes = wordBoxes
                        )
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("PDF text extraction failed: ${t.message}", t))
        }
    }

    suspend fun searchText(
        uriString: String,
        query: String,
        maxResults: Int = 40
    ): Result<List<PdfSearchMatch>> = withContext(Dispatchers.IO) {
        try {
            val cleanQuery = query.trim()
            if (cleanQuery.length < 2) return@withContext Result.success(emptyList())

            val uri = Uri.parse(uriString)
            if (SafUriValidator.validateSafUri(uri) is UriValidationResult.Invalid) {
                return@withContext Result.failure(SecurityException("Blocked unsafe PDF URI."))
            }

            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Cannot open PDF stream."))

            stream.use { input ->
                PDDocument.load(input).use { doc ->
                    val matches = mutableListOf<PdfSearchMatch>()
                    val stripper = PDFTextStripper()
                    val total = doc.numberOfPages.coerceAtMost(400)
                    for (pageNum in 1..total) {
                        if (matches.size >= maxResults) break
                        stripper.startPage = pageNum
                        stripper.endPage = pageNum
                        val text = stripper.getText(doc)
                        val hitIdx = text.indexOf(cleanQuery, ignoreCase = true)
                        if (hitIdx >= 0) {
                            val start = (hitIdx - 40).coerceAtLeast(0)
                            val end = (hitIdx + cleanQuery.length + 60).coerceAtMost(text.length)
                            val snippet = text.substring(start, end)
                                .replace(Regex("\\s+"), " ")
                                .trim()
                            matches += PdfSearchMatch(
                                pageIndex = pageNum - 1,
                                snippet = snippet
                            )
                        }
                    }
                    Result.success(matches)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("PDF search failed: ${t.message}", t))
        }
    }

    companion object {
        fun findWordAtNormalizedPoint(
            wordBoxes: List<PdfWordBox>,
            normX: Float,
            normY: Float
        ): String? {
            val exact = wordBoxes.firstOrNull { box ->
                normX in (box.normLeft - 0.015f)..(box.normRight + 0.015f) &&
                    normY in (box.normTop - 0.015f)..(box.normBottom + 0.015f)
            }
            if (exact != null) return exact.word

            // Nearest word within small tolerance
            return wordBoxes.minByOrNull { box ->
                val cx = (box.normLeft + box.normRight) / 2f
                val cy = (box.normTop + box.normBottom) / 2f
                val dx = cx - normX
                val dy = cy - normY
                dx * dx + dy * dy
            }?.takeIf { box ->
                val cx = (box.normLeft + box.normRight) / 2f
                val cy = (box.normTop + box.normBottom) / 2f
                val distSq = (cx - normX) * (cx - normX) + (cy - normY) * (cy - normY)
                distSq <= 0.0025f
            }?.word
        }
    }
}
