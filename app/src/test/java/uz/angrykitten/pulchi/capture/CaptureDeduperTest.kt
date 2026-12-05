package uz.angrykitten.pulchi.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureDeduperTest {

    private val t0 = 1_800_000_000_000L
    private fun parsed(amount: Long = 4_500_000, merchant: String = "Korzinka", card: String? = "1234",
                       dir: CaptureDirection = CaptureDirection.DEBIT, cur: String = "UZS") =
        ParsedPayment(amount, cur, merchant, card, dir)

    private fun stored(p: ParsedPayment, at: Long) = CapturedPayment(
        amountMinor = p.amountMinor, currency = p.currency, merchant = p.merchant, cardLast4 = p.cardLast4,
        direction = p.direction, sourcePackage = "x", postedAt = at, dedupeHash = CaptureDeduper.hashOf(p)
    )

    @Test fun `same payment within two minutes is a duplicate`() {
        val existing = listOf(stored(parsed(), t0))
        assertTrue(CaptureDeduper.isDuplicate(parsed(), t0 + 90_000, existing))
        assertTrue(CaptureDeduper.isDuplicate(parsed(merchant = "KORZINKA"), t0 - 60_000, existing))
    }

    @Test fun `app push and SMS of one payment collapse even when one has no merchant`() {
        val existing = listOf(stored(parsed(merchant = ""), t0))
        assertTrue(CaptureDeduper.isDuplicate(parsed(merchant = "KORZINKA SUPERMARKET"), t0 + 30_000, existing))
    }

    @Test fun `outside the window, other amount, merchant, card or direction is new`() {
        val existing = listOf(stored(parsed(), t0))
        assertFalse(CaptureDeduper.isDuplicate(parsed(), t0 + 121_000, existing))
        assertFalse(CaptureDeduper.isDuplicate(parsed(amount = 4_500_100), t0, existing))
        assertFalse(CaptureDeduper.isDuplicate(parsed(merchant = "Makro"), t0, existing))
        assertFalse(CaptureDeduper.isDuplicate(parsed(card = "9999"), t0, existing))
        assertFalse(CaptureDeduper.isDuplicate(parsed(dir = CaptureDirection.CREDIT), t0, existing))
        assertFalse(CaptureDeduper.isDuplicate(parsed(cur = "$"), t0, existing))
    }

    @Test fun `hash is stable and ignores merchant punctuation and case`() {
        assertEquals(CaptureDeduper.hashOf(parsed(merchant = "Korzinka")), CaptureDeduper.hashOf(parsed(merchant = "KORZINKA!")))
        assertNotEquals(CaptureDeduper.hashOf(parsed()), CaptureDeduper.hashOf(parsed(amount = 1)))
        assertEquals(24, CaptureDeduper.hashOf(parsed()).length)
    }
}
