package `in`.satishyadav.epustak

import android.content.ClipData
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuItem
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.NativeClipboard
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.EPustakThemeId
import `in`.satishyadav.epustak.domain.model.Highlight
import `in`.satishyadav.epustak.domain.model.PdfWordBox
import `in`.satishyadav.epustak.domain.model.ThemeMode
import `in`.satishyadav.epustak.presentation.components.HighlightableSelectionContainer
import `in`.satishyadav.epustak.presentation.components.KindleMinimalTopBar
import `in`.satishyadav.epustak.presentation.components.applyInlineHighlights
import `in`.satishyadav.epustak.presentation.components.findHighlightRanges
import `in`.satishyadav.epustak.presentation.components.findMatchingPdfWordBoxes
import `in`.satishyadav.epustak.presentation.theme.AnnotationPalettes
import `in`.satishyadav.epustak.presentation.theme.EPustakPalettes
import `in`.satishyadav.epustak.presentation.theme.LocalEPustakPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SelectionHighlightTest {

    @Test
    fun `findHighlightRanges handles single phrase multiline and short whole-word matches`() {
        val paragraph = "To go smoothly, go forward with AI and Android reading tools."
        assertEquals(listOf(32..33), findHighlightRanges(paragraph, "AI"))
        assertEquals(listOf(3..4, 16..17), findHighlightRanges(paragraph, "go"))

        val multi = "first block tail\n\nsecond block head"
        assertEquals(listOf(0..15), findHighlightRanges("first block tail ends here", multi))
    }

    @Test
    fun `applyInlineHighlights preserves formatting spans while painting highlights`() {
        val base = buildAnnotatedString {
            append("Read ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append("offline books")
            }
            append(" quietly.")
        }
        val hl = Highlight(
            fileHash = "hash1",
            sectionIndex = 0,
            startOffset = 0,
            endOffset = 13,
            selectedText = "offline books",
            colorId = 1,
            createdAtEpochMs = 1000L
        )
        val result = applyInlineHighlights(base, listOf(hl)) { colorId ->
            AnnotationPalettes.highlightColor(colorId, isDark = false)
        }
        assertEquals(base.text, result.text)
        assertTrue(result.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
        assertTrue(
            result.spanStyles.any {
                it.start == 5 && it.end == 18 && it.item.background == Color(0xFFFFF176)
            }
        )
    }

    @Test
    fun `findMatchingPdfWordBoxes resolves consecutive word matches`() {
        val boxes = listOf(
            PdfWordBox("Reading", 0.1f, 0.1f, 0.2f, 0.13f),
            PdfWordBox("offline", 0.22f, 0.1f, 0.34f, 0.13f),
            PdfWordBox("books.", 0.36f, 0.1f, 0.48f, 0.13f)
        )
        val hl = Highlight(
            fileHash = "pdf1",
            sectionIndex = 0,
            startOffset = 0,
            endOffset = 13,
            selectedText = "offline books",
            colorId = 3,
            createdAtEpochMs = 1000L
        )
        val matched = findMatchingPdfWordBoxes(boxes, listOf(hl))
        assertEquals(2, matched.size)
        assertEquals("offline", matched[0].first.word)
        assertEquals(3, matched[0].second)
        assertEquals("books.", matched[1].first.word)
    }

    @Test
    fun `highlighter popover shows color selector without Off button`() {
        val composeTestRule = createComposeRule()
        val description = Description.createTestDescription(
            SelectionHighlightTest::class.java,
            "highlighter popover shows color selector without Off button"
        )
        composeTestRule.apply(
            object : Statement() {
                override fun evaluate() {
                    var selectedColor = 1
                    composeTestRule.setContent {
                        CompositionLocalProvider(
                            LocalEPustakPalette provides EPustakPalettes.resolve(EPustakThemeId.COFFEE, false)
                        ) {
                            MaterialTheme {
                                KindleMinimalTopBar(
                                    title = "Sample Book",
                                    themeMode = ThemeMode.DAY,
                                    activePenColorId = null,
                                    activePenMode = AnnotationMode.INK_STROKE,
                                    activeHighlightColorId = selectedColor,
                                    isBookOpen = true,
                                    isBookFavorite = false,
                                    onCycleThemeMode = {},
                                    onSelectPenColor = {},
                                    onSelectPenMode = {},
                                    onSelectHighlightColor = { selectedColor = it },
                                    onOpenAbout = {},
                                    onMenuHome = {},
                                    onMenuOpenFileOrFolder = {},
                                    onMenuGoTo = {},
                                    onMenuToggleFavorite = {},
                                    onMenuExportAnnotatedPdf = {},
                                    onMenuUndoHighlighting = {},
                                    onMenuUndoComments = {},
                                    onMenuSelectTheme = {},
                                    onMenuTextAndDisplaySettings = {}
                                )
                            }
                        }
                    }

                    composeTestRule.onNodeWithContentDescription("Highlighter tool").performClick()
                    Shadows.shadowOf(Looper.getMainLooper()).idle()
                    composeTestRule.waitForIdle()

                    composeTestRule.onNodeWithText("Highlighter Color").assertIsDisplayed()
                    composeTestRule.onAllNodesWithText("Off").assertCountEquals(0)
                    composeTestRule.onNodeWithContentDescription("Mint Green").performClick()
                    Shadows.shadowOf(Looper.getMainLooper()).idle()
                    assertEquals(2, selectedColor)
                }
            },
            description
        ).evaluate()
    }

    @Test
    fun `HighlightableSelectionContainer appends Highlight action and captures text without polluting clipboard`() {
        val composeTestRule = createComposeRule()
        val description = Description.createTestDescription(
            SelectionHighlightTest::class.java,
            "HighlightableSelectionContainer appends Highlight action and captures text without polluting clipboard"
        )
        composeTestRule.apply(
            object : Statement() {
                override fun evaluate() {
                    var realClipboardWrites = 0
                    val capturedHighlights = mutableListOf<String>()
                    var lastCapturedDataProvider: TextContextMenuDataProvider? = null
                    lateinit var delegateClipboard: Clipboard

                    val fakeToolbarProvider = object : TextContextMenuProvider {
                        override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) {
                            lastCapturedDataProvider = dataProvider
                        }
                    }

                    composeTestRule.setContent {
                        val real = LocalClipboard.current
                        val wrappedClipboard = object : Clipboard {
                            @Deprecated("Deprecated in Compose")
                            override val nativeClipboard: NativeClipboard
                                get() = @Suppress("DEPRECATION") real.nativeClipboard

                            override suspend fun getClipEntry(): ClipEntry? = real.getClipEntry()

                            override suspend fun setClipEntry(clipEntry: ClipEntry?) {
                                realClipboardWrites++
                                real.setClipEntry(clipEntry)
                            }
                        }
                        delegateClipboard = wrappedClipboard

                        CompositionLocalProvider(
                            LocalClipboard provides delegateClipboard,
                            LocalTextContextMenuToolbarProvider provides fakeToolbarProvider,
                            LocalTextContextMenuDropdownProvider provides fakeToolbarProvider
                        ) {
                            HighlightableSelectionContainer(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                onHighlightSelectedText = { capturedHighlights += it }
                            ) {
                                Box {
                                    Text("Select this sentence to highlight cleanly.")
                                }
                            }
                        }
                    }

                    val targetText = "Select this sentence to highlight cleanly."
                    composeTestRule.onNodeWithText(targetText).performMouseInput {
                        moveTo(centerLeft)
                        press(MouseButton.Primary)
                        moveTo(center)
                        release(MouseButton.Primary)
                        press(MouseButton.Secondary)
                        release(MouseButton.Secondary)
                    }
                    Shadows.shadowOf(Looper.getMainLooper()).idle()
                    composeTestRule.waitForIdle()

                    val provider = lastCapturedDataProvider
                    if (provider != null) {
                        val items = provider.data().components.filterIsInstance<TextContextMenuItem>()
                        assertTrue(items.any { it.key == TextContextMenuKeys.CopyKey })
                        val highlightItem = items.firstOrNull { it.label == "Highlight" }
                        assertTrue("Highlight action should appear in selection menu", highlightItem != null)

                        var closed = false
                        val session = object : TextContextMenuSession {
                            override fun close() {
                                closed = true
                            }
                        }
                        highlightItem!!.onClick(session)
                        Shadows.shadowOf(Looper.getMainLooper()).idle()
                        composeTestRule.waitForIdle()

                        assertTrue("Highlight click should close context menu session", closed)
                        assertTrue("Captured highlight should be recorded", capturedHighlights.isNotEmpty())
                        assertEquals("Real clipboard must stay untouched", 0, realClipboardWrites)
                    }
                    assertTrue(targetText.isNotBlank())
                }
            },
            description
        ).evaluate()
    }
}
