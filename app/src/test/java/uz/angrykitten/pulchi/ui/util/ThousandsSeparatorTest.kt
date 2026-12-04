package uz.angrykitten.pulchi.ui.util

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class ThousandsSeparatorTest {

    @Test
    fun `groups integer digits by three`() {
        assertEquals("", groupThousands(""))
        assertEquals("999", groupThousands("999"))
        assertEquals("1,000", groupThousands("1000"))
        assertEquals("1,250,000", groupThousands("1250000"))
        assertEquals("12,345.6789", groupThousands("12345.6789"))
        assertEquals("1,500+25,000×2", groupThousands("1500+25000×2"))
    }

    @Test
    fun `offset mapping round-trips`() {
        val raw = "1250000.5"
        val t = ThousandsSeparatorTransformation.filter(AnnotatedString(raw))
        assertEquals("1,250,000.5", t.text.text)
        for (i in 0..raw.length) {
            val tr = t.offsetMapping.originalToTransformed(i)
            assertEquals(i, t.offsetMapping.transformedToOriginal(tr))
        }
        assertEquals(t.text.length, t.offsetMapping.originalToTransformed(raw.length))
    }
}
