package `in`.satishyadav.epustak

import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.satishyadav.epustak.core.security.NormalizedStrokeSerializer
import `in`.satishyadav.epustak.domain.model.NormalizedPoint
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class NormalizedStrokeSerializerTest {

    @Test
    fun `encode and decode preserves clamped normalized coordinates`() {
        val original = listOf(
            listOf(
                NormalizedPoint(0.1f, 0.25f),
                NormalizedPoint(0.5f, 0.75f),
                NormalizedPoint(1.5f, -0.2f)
            )
        )
        val json = NormalizedStrokeSerializer.encodeStrokes(original)
        val decoded = NormalizedStrokeSerializer.decodeStrokes(json)

        assertEquals(1, decoded.size)
        assertEquals(3, decoded[0].size)
        assertEquals(0.1f, decoded[0][0].x, 0.0001f)
        assertEquals(0.25f, decoded[0][0].y, 0.0001f)
        assertEquals(1.0f, decoded[0][2].x, 0.0001f)
        assertEquals(0.0f, decoded[0][2].y, 0.0001f)
    }
}
