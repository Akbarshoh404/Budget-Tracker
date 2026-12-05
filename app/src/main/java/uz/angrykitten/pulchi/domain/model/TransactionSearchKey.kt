package uz.angrykitten.pulchi.domain.model

import java.util.Locale

/**
 * The normalized text Search matches against ([Transaction.searchKey]). SQLite's LIKE only folds
 * ASCII case, so payee + note are lowercased here in Kotlin (Cyrillic included) and query tokens
 * go through the same [normalize] before `searchKey LIKE`.
 */
object TransactionSearchKey {

    /** Apostrophe look-alikes used in Uzbek Latin (o‘, g‘, so'm) → a plain ASCII apostrophe. */
    private val Apostrophes = Regex("[‘’ʻʼ`´′]")

    /** Lowercase (locale-independent), ё → е, apostrophe variants → '. */
    fun normalize(text: String): String =
        text.lowercase(Locale.ROOT).replace('ё', 'е').replace(Apostrophes, "'")

    /**
     * Key for a row. Payee and note are joined by a newline: query tokens never contain
     * whitespace, so a match can't straddle the two fields. Nullable so legacy NULL columns
     * (read by the migration cursor) are safe.
     */
    fun of(payee: String?, note: String?): String = normalize(payee.orEmpty() + "\n" + note.orEmpty())
}

/** This transaction with an up-to-date [Transaction.searchKey] (every DAO write goes through this). */
fun Transaction.withSearchKey(): Transaction =
    copy().also { it.searchKey = TransactionSearchKey.of(payee, note) }
