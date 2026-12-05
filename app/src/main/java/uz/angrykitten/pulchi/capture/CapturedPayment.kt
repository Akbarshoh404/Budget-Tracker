package uz.angrykitten.pulchi.capture

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Money left the card (purchase / payment / write-off) or arrived on it (top-up / refund / transfer in). */
enum class CaptureDirection { DEBIT, CREDIT }

/** Where a captured payment is in the review flow. */
enum class CaptureStatus { PENDING, ADDED, IGNORED }

/**
 * One card payment read from a bank / payment-app notification (DB v7, "Private auto-capture").
 *
 * Privacy: ONLY these parsed fields are ever stored. The notification's own text is parsed in
 * memory and dropped; it is never written to the database, logs or backups.
 *
 * [amountMinor] is major × 100 in [currency] (a wallet-style symbol: "UZS", "$", "€", "₽" …).
 * Non-pending rows are kept for a while so a re-posted notification isn't captured twice.
 */
@Entity(
    tableName = "captured_payments",
    indices = [Index("status"), Index("dedupeHash")]
)
data class CapturedPayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val currency: String,
    /** Shop / sender as parsed ("KORZINKA SUPERMARKET"); may be blank when the format names none. */
    val merchant: String = "",
    /** Last four digits of the card when the notification shows them. */
    val cardLast4: String? = null,
    val direction: CaptureDirection = CaptureDirection.DEBIT,
    /** Package of the app that posted the notification. */
    val sourcePackage: String,
    /** When the payment notification was posted (epoch ms). */
    val postedAt: Long,
    /** When Pulchi stored it. */
    val capturedAt: Long = System.currentTimeMillis(),
    /** Hash of amount / currency / direction / merchant / card (see [CaptureDeduper.hashOf]). */
    val dedupeHash: String,
    val status: CaptureStatus = CaptureStatus.PENDING,
    /** The transaction created from it (status ADDED), if any. */
    val transactionId: Long? = null
)
