package `in`.satishyadav.epustak

import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.satishyadav.epustak.data.parser.PdfDocumentEngine
import `in`.satishyadav.epustak.domain.model.PdfWordBox
import `in`.satishyadav.epustak.presentation.components.KindleInteractableText
import `in`.satishyadav.epustak.presentation.components.extractWordAtOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WordInteractionTest {

    @Test
    fun `extractWordAtOffset resolves exact word boundaries`() {
        val sample = "Reading ePustak offline is remarkably fast."
        assertEquals("ePustak", extractWordAtOffset(sample, 10))
        assertEquals("offline", extractWordAtOffset(sample, 18))
        assertEquals("fast", extractWordAtOffset(sample, sample.length - 2))
        assertNull(extractWordAtOffset(sample, -1))
    }

    @Test
    fun `PDF normalized hit test finds word under finger`() {
        val boxes = listOf(
            PdfWordBox("Chapter", 0.10f, 0.10f, 0.22f, 0.13f),
            PdfWordBox("Sanctuary", 0.30f, 0.20f, 0.48f, 0.24f)
        )
        assertEquals("Sanctuary", PdfDocumentEngine.findWordAtNormalizedPoint(boxes, 0.38f, 0.22f))
        assertNull(PdfDocumentEngine.findWordAtNormalizedPoint(boxes, 0.90f, 0.90f))
    }

    @Test
    fun `drag selection inside SelectionContainer cancels 1500ms hold without triggering dictionary popup`() {
        val composeTestRule = createComposeRule()
        val description = Description.createTestDescription(
            WordInteractionTest::class.java,
            "drag selection inside SelectionContainer cancels 1500ms hold without triggering dictionary popup"
        )
        composeTestRule.apply(
            object : Statement() {
                override fun evaluate() {
                    var tapCount = 0
                    val heldWords = mutableListOf<String>()
                    val sampleText = "Reading books offline is remarkably fast"

                    composeTestRule.setContent {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                            SelectionContainer {
                                KindleInteractableText(
                                    text = AnnotatedString(sampleText),
                                    style = TextStyle(fontSize = 20.sp),
                                    onQuickTap = { tapCount++ },
                                    onWordHeld = { heldWords += it }
                                )
                            }
                        }
                    }

                    composeTestRule.onNodeWithText(sampleText).performTouchInput {
                        down(centerLeft)
                        advanceEventTime(450)
                        moveBy(Offset(140f, 0f))
                        advanceEventTime(1300)
                        up()
                    }
                    Shadows.shadowOf(Looper.getMainLooper()).idle()
                    composeTestRule.waitForIdle()
                    assertTrue("Dragging must not trigger dictionary popup", heldWords.isEmpty())
                    assertEquals(0, tapCount)
                }
            },
            description
        ).evaluate()
    }
}
