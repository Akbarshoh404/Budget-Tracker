package uz.angrykitten.pulchi.capture

import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

/**
 * The same payment often arrives twice (bank app push + SMS, or a re-posted notification).
 * Two captures are the same payment when they have the same amount, currency and direction,
 * the same merchant (or one of them has none) and were posted within [WINDOW_MS] of each other.
 */
object CaptureDeduper {

    const val WINDOW_MS: Long = 2 * 60 * 1000L

    fun merchantKey(merchant: String): String = merchant
        .lowercase(Locale.ROOT)
        .replace('ё', 'е')
        .replace(Regex("[ʻʼ’‘`´]"), "'")
        .replace(Regex("[^\\p{L}\\p{N}]+"), "")

    /** Stable hash of the identifying fields (no raw notification text). */
    fun hashOf(p: ParsedPayment): String {
        val key = listOf(p.amountMinor, p.currency, p.direction.name, merchantKey(p.merchant), p.cardLast4.orEmpty())
            .joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun isSame(p: ParsedPayment, postedAt: Long, existing: CapturedPayment): Boolean {
        if (abs(existing.postedAt - postedAt) > WINDOW_MS) return false
        if (existing.amountMinor != p.amountMinor || existing.currency != p.currency) return false
        if (existing.direction != p.direction) return false
        if (p.cardLast4 != null && existing.cardLast4 != null && p.cardLast4 != existing.cardLast4) return false
        val a = merchantKey(p.merchant)
        val b = merchantKey(existing.merchant)
        return a.isEmpty() || b.isEmpty() || a == b || a.contains(b) || b.contains(a)
    }

    fun isDuplicate(p: ParsedPayment, postedAt: Long, recent: List<CapturedPayment>): Boolean =
        recent.any { isSame(p, postedAt, it) }
}
