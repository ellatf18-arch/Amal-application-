package com.example

import com.example.core.AmalLocalization
import com.example.core.QrCodeEncoder
import com.example.data.model.toUrlSlug
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeEncoderTest {

    @Test
    fun qrCode_encodesAmalPublicMenuUrl_withValidFindersAndDarkModule() {
        val url = "https://amal.et/m/kaffa-buna-jimma?v=1"
        val matrix = QrCodeEncoder.encode(url)
        val n = matrix.size
        assertTrue("Expected valid QR version matrix size >= 29, got $n", n >= 29)

        // Top-left finder outer ring (0,0) -> (0,6) should be dark
        for (c in 0..6) {
            assertTrue("Top-left finder top edge missing at col $c", matrix.modules[0][c])
        }
        // Dark module invariant at (n - 8, 8)
        assertTrue("Mandatory QR dark module missing", matrix.modules[n - 8][8])
    }

    @Test
    fun urlSlug_sanitizesBusinessNameCorrectly() {
        assertEquals("kaffa-buna-house", "Kaffa Buna House!".toUrlSlug())
        assertEquals("jimma-juice-bar-1", "  Jimma Juice Bar #1  ".toUrlSlug())
    }

    @Test
    fun localizationHelpers_formatEtbAndAddisAbabaDayKey() {
        assertEquals("ETB 125.50", AmalLocalization.formatEtb(125.5))
        val key = AmalLocalization.addisAbabaQuotaDayKey(1_700_000_000_000L)
        assertEquals(10, key.length)
        assertTrue(key.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
    }
}
