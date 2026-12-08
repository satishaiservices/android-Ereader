package `in`.satishyadav.epustak.presentation.components

import android.content.Context
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuData
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuItem
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.NativeClipboard
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import `in`.satishyadav.epustak.domain.model.Highlight
import `in`.satishyadav.epustak.domain.model.PdfWordBox
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private object HighlightContextMenuKey

/**
 * Wraps Compose's [SelectionContainer] so that whenever the user selects text,
 * an extra "Highlight" action is injected alongside system actions ("Copy",
 * "Select all", "Read aloud", etc.).
 *
 * Choosing "Highlight" captures the exact currently selected text silently
 * without modifying the device's system clipboard.
 */
@Composable
fun HighlightableSelectionContainer(
    modifier: Modifier = Modifier,
    highlightEnabled: Boolean = true,
    onHighlightSelectedText: (String) -> Unit,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val delegateClipboard = LocalClipboard.current
    @Suppress("DEPRECATION")
    val delegateLegacyClipboard = LocalClipboardManager.current
    val delegateToolbarProvider = LocalTextContextMenuToolbarProvider.current
    val delegateDropdownProvider = LocalTextContextMenuDropdownProvider.current
    val coroutineScope = rememberCoroutineScope()

    val pendingCapture = remember { AtomicBoolean(false) }
    val copyItemRef = remember { AtomicReference<TextContextMenuItem?>(null) }

    val interceptingClipboard = remember(delegateClipboard, context) {
        object : Clipboard {
            @Suppress("DEPRECATION")
            override val nativeClipboard: NativeClipboard
                get() = delegateClipboard.nativeClipboard

            override suspend fun getClipEntry(): ClipEntry? = delegateClipboard.getClipEntry()

            override suspend fun setClipEntry(clipEntry: ClipEntry?) {
                if (pendingCapture.compareAndSet(true, false)) {
                    val captured = extractPlainTextFromClipEntry(context, clipEntry)
                    if (captured.isNotBlank()) {
                        onHighlightSelectedText(captured)
                    }
                    return
                }
                delegateClipboard.setClipEntry(clipEntry)
            }
        }
    }

    @Suppress("DEPRECATION")
    val interceptingLegacyClipboard = remember(delegateLegacyClipboard) {
        object : ClipboardManager {
            override fun getText(): AnnotatedString? = delegateLegacyClipboard.getText()

            override fun setText(annotatedString: AnnotatedString) {
                if (pendingCapture.compareAndSet(true, false)) {
                    val captured = annotatedString.text
                    if (captured.isNotBlank()) {
                        onHighlightSelectedText(captured)
                    }
                    return
                }
                delegateLegacyClipboard.setText(annotatedString)
            }
        }
    }

    val spyToolbarProvider = remember(delegateToolbarProvider) {
        delegateToolbarProvider?.let { delegate ->
            wrapContextMenuProviderCapturingCopy(delegate, copyItemRef)
        }
    }

    val spyDropdownProvider = remember(delegateDropdownProvider) {
        delegateDropdownProvider?.let { delegate ->
            wrapContextMenuProviderCapturingCopy(delegate, copyItemRef)
        }
    }

    @Suppress("DEPRECATION")
    CompositionLocalProvider(
        LocalClipboard provides interceptingClipboard,
        LocalClipboardManager provides interceptingLegacyClipboard,
        LocalTextContextMenuToolbarProvider provides spyToolbarProvider,
        LocalTextContextMenuDropdownProvider provides spyDropdownProvider
    ) {
        SelectionContainer(
            modifier = modifier.appendTextContextMenuComponents {
                if (highlightEnabled) {
                    item(
                        key = HighlightContextMenuKey,
                        label = "Highlight"
                    ) {
                        val copyItem = copyItemRef.get()
                        if (copyItem != null) {
                            pendingCapture.set(true)
                            coroutineScope.launch {
                                delay(600L)
                                pendingCapture.set(false)
                            }
                            copyItem.onClick(this)
                        }
                        close()
                    }
                }
            },
            content = content
        )
    }
}

private fun wrapContextMenuProviderCapturingCopy(
    delegate: TextContextMenuProvider,
    copyItemRef: AtomicReference<TextContextMenuItem?>
): TextContextMenuProvider = object : TextContextMenuProvider {
    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) {
        val spyProvider = object : TextContextMenuDataProvider {
            override fun position(destinationCoordinates: LayoutCoordinates): Offset =
                dataProvider.position(destinationCoordinates)

            override fun contentBounds(destinationCoordinates: LayoutCoordinates): Rect =
                dataProvider.contentBounds(destinationCoordinates)

            override fun data(): TextContextMenuData {
                val original = dataProvider.data()
                val copyItem = original.components
                    .filterIsInstance<TextContextMenuItem>()
                    .firstOrNull { it.key == TextContextMenuKeys.CopyKey }
                if (copyItem != null) {
                    copyItemRef.set(copyItem)
                }
                return original
            }
        }
        delegate.showTextContextMenu(spyProvider)
    }
}

private fun extractPlainTextFromClipEntry(context: Context, clipEntry: ClipEntry?): String {
    val clipData = clipEntry?.clipData ?: return ""
    if (clipData.itemCount <= 0) return ""
    return (0 until clipData.itemCount)
        .mapNotNull { index ->
            val item = clipData.getItemAt(index)
            (item.text ?: item.coerceToText(context))?.toString()
        }
        .joinToString("\n")
}

/**
 * Computes exact character ranges in [text] covered by [selectedText].
 * Supports single-line phrases, whole-word matching for short (<= 3 char) tokens,
 * and multi-line selections spanning adjacent blocks.
 */
fun findHighlightRanges(text: String, selectedText: String): List<IntRange> {
    if (text.isEmpty() || selectedText.isBlank()) return emptyList()

    val candidate = selectedText.trim()
    val ranges = mutableListOf<IntRange>()

    val exactMatches = findSegmentRanges(text, candidate)
    if (exactMatches.isNotEmpty()) {
        ranges += exactMatches
        return ranges
    }

    if (candidate.contains('\n')) {
        val segments = candidate.lines()
            .map { it.trim() }
            .filter { it.length >= 3 || it == text.trim() }
        for (seg in segments) {
            ranges += findSegmentRanges(text, seg)
        }
    }

    return ranges
}

private fun findSegmentRanges(text: String, segment: String): List<IntRange> {
    if (segment.isEmpty() || segment.length > text.length) return emptyList()
    val enforceWordBounds = segment.length <= 3 && segment.all { it.isLetterOrDigit() }
    val out = mutableListOf<IntRange>()
    var searchFrom = 0
    while (searchFrom <= text.length - segment.length) {
        val idx = text.indexOf(segment, startIndex = searchFrom)
        if (idx < 0) break
        val endExclusive = idx + segment.length
        val validBounds = if (!enforceWordBounds) {
            true
        } else {
            val leftOk = idx == 0 || !text[idx - 1].isLetterOrDigit()
            val rightOk = endExclusive == text.length || !text[endExclusive].isLetterOrDigit()
            leftOk && rightOk
        }
        if (validBounds) {
            out += idx until endExclusive
        }
        searchFrom = (idx + segment.length).coerceAtLeast(searchFrom + 1)
    }
    return out
}

/**
 * Applies inline [SpanStyle] background highlights to [source] while preserving
 * existing bold, italic, and monospace styles.
 */
fun applyInlineHighlights(
    source: AnnotatedString,
    highlights: List<Highlight>,
    resolveColor: (Int) -> Color
): AnnotatedString {
    if (highlights.isEmpty() || source.text.isEmpty()) return source

    val pendingSpans = mutableListOf<Triple<Int, Int, Color>>()
    for (hl in highlights) {
        val ranges = findHighlightRanges(source.text, hl.selectedText)
        if (ranges.isNotEmpty()) {
            val color = resolveColor(hl.colorId)
            for (range in ranges) {
                pendingSpans += Triple(range.first, range.last + 1, color)
            }
        }
    }
    if (pendingSpans.isEmpty()) return source

    return buildAnnotatedString {
        append(source)
        for ((start, endExclusive, color) in pendingSpans) {
            if (start in 0 until endExclusive && endExclusive <= source.text.length) {
                addStyle(SpanStyle(background = color), start = start, end = endExclusive)
            }
        }
    }
}

/**
 * Matches saved [Highlight] snippets against extracted [PdfWordBox] tokens
 * on the current PDF page so highlights render directly over the page bitmap.
 */
fun findMatchingPdfWordBoxes(
    wordBoxes: List<PdfWordBox>,
    highlights: List<Highlight>
): List<Pair<PdfWordBox, Int>> {
    if (wordBoxes.isEmpty() || highlights.isEmpty()) return emptyList()

    val normalizedWords = wordBoxes.map { normalizeWordToken(it.word) }
    val matched = mutableListOf<Pair<PdfWordBox, Int>>()

    for (hl in highlights) {
        val queryTokens = hl.selectedText
            .split(Regex("\\s+"))
            .map { normalizeWordToken(it) }
            .filter { it.isNotEmpty() }
        if (queryTokens.isEmpty()) continue

        if (queryTokens.size > wordBoxes.size) continue
        for (startIdx in 0..(wordBoxes.size - queryTokens.size)) {
            var allMatch = true
            for (offset in queryTokens.indices) {
                if (normalizedWords[startIdx + offset] != queryTokens[offset]) {
                    allMatch = false
                    break
                }
            }
            if (allMatch) {
                for (offset in queryTokens.indices) {
                    matched += wordBoxes[startIdx + offset] to hl.colorId
                }
            }
        }
    }
    return matched
}

private fun normalizeWordToken(raw: String): String =
    raw.trim { !it.isLetterOrDigit() }.lowercase()
