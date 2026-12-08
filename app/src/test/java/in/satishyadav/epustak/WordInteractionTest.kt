package `in`.satishyadav.epustak

import `in`.satishyadav.epustak.data.parser.PdfDocumentEngine
import `in`.satishyadav.epustak.domain.model.PdfWordBox
import `in`.satishyadav.epustak.presentation.components.extractWordAtOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
}
