package uz.angrykitten.pulchi.ui.screens.search

import androidx.compose.runtime.Immutable
import androidx.sqlite.db.SimpleSQLiteQuery
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionSearchKey
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet

/** Everything the Search screen filters on. Drill-down filters come from the nav route. */
@Immutable
data class SearchCriteria(
    val query: String = "",
    val type: TransactionType? = null,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val dateRange: SearchDateRange = SearchDateRange.ALL,
    /** Exact payee label (payee, or the note when payee is blank — as on the Stats payee list). */
    val payee: String? = null,
    /** Inclusive start (epoch ms) of a drill-down range. */
    val fromMs: Long? = null,
    /** Exclusive end (epoch ms) of a drill-down range. */
    val toMs: Long? = null
)

/**
 * Builds the SQL behind Search (agent "perf"): the same rules as
 * [SearchViewModel.filterTransactions], evaluated by SQLite with LIMIT paging so only the
 * visible page is loaded and converted.
 *
 * Text tokens: `>100` / `<50` amount bounds, `#word` note contains, a number = exact amount
 * (numbers read by [SearchAmountToken]: "12,5" = 12.50, "12,500" = 12,500.00),
 * otherwise note / payee / category name / wallet name contains. Category and wallet names
 * are matched in Kotlin (few rows) and passed as id lists — against both the stored name and
 * the displayed (localized) name, since built-in categories are stored in English but shown
 * translated ("Food" is found by "Еда" / "Oziq"). SQLite's LIKE folds case for ASCII
 * only, so note / payee are matched through the pre-normalized `searchKey` column
 * (payee + newline + note, see [TransactionSearchKey]) against the token normalized the same way.
 */
class SearchSql private constructor(private val where: String, private val args: List<Any>) {

    fun page(limit: Int): SimpleSQLiteQuery = SimpleSQLiteQuery(
        "SELECT * FROM transactions WHERE $where ORDER BY date DESC, createdAt DESC, id DESC LIMIT ?",
        (args + limit).toTypedArray()
    )

    fun summary(): SimpleSQLiteQuery = SimpleSQLiteQuery(
        "SELECT walletId, type, SUM(amountMinor) AS totalMinor, SUM(transferFeeMinor) AS feeMinor, COUNT(*) AS count " +
            "FROM transactions WHERE $where GROUP BY walletId, type",
        args.toTypedArray()
    )

    /** For tests / debugging. */
    override fun toString(): String = "WHERE $where $args"

    companion object {
        /** Null when there are no criteria at all (Search then shows its start state). */
        fun build(
            c: SearchCriteria,
            categories: List<Category>,
            wallets: List<Wallet>,
            nowMs: Long = System.currentTimeMillis(),
            /** Displayed (localized) category name, or null when it is shown as stored. */
            categoryLabel: (Category) -> String? = { null },
            /** Displayed (localized) wallet name, or null when it is shown as stored. */
            walletLabel: (Wallet) -> String? = { null }
        ): SearchSql? {
            val tokens = c.query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val cutoff = c.dateRange.days?.let { nowMs - it * 24L * 60L * 60L * 1000L }
            if (tokens.isEmpty() && c.type == null && c.categoryId == null && c.walletId == null &&
                cutoff == null && c.payee.isNullOrBlank() && c.fromMs == null && c.toMs == null
            ) return null

            val clauses = ArrayList<String>()
            val args = ArrayList<Any>()
            c.type?.let { clauses += "type = ?"; args += it.name }
            c.categoryId?.let { clauses += "categoryId = ?"; args += it }
            c.walletId?.let { clauses += "walletId = ?"; args += it }
            cutoff?.let { clauses += "date >= ?"; args += it }
            c.fromMs?.let { clauses += "date >= ?"; args += it }
            c.toMs?.let { clauses += "date < ?"; args += it }
            c.payee?.trim()?.takeIf { it.isNotEmpty() }?.let {
                clauses += "TRIM(CASE WHEN TRIM(payee) = '' THEN note ELSE payee END) = ?"
                args += it
            }

            for (token in tokens) {
                when {
                    token.startsWith(">") || token.startsWith("<") -> {
                        val (greater, minor) = SearchAmountToken.parseBound(token) ?: continue
                        clauses += if (greater) "amountMinor > ?" else "amountMinor < ?"
                        args += minor
                    }
                    token.startsWith("#") -> {
                        val word = token.drop(1)
                        if (word.isBlank()) continue
                        // The note is the part of searchKey after the payee's newline.
                        clauses += "searchKey LIKE ? ESCAPE '\\'"
                        args += "%\n%" + escapeLike(TransactionSearchKey.normalize(word)) + "%"
                    }
                    else -> {
                        val lower = TransactionSearchKey.normalize(token)
                        val ors = ArrayList<String>()
                        SearchAmountToken.parseMinor(token)?.let { minor ->
                            ors += "amountMinor = ?"; args += minor
                        }
                        ors += "searchKey LIKE ? ESCAPE '\\'"; args += likePattern(token)
                        val catIds = categories.filter { nameMatches(it.name, categoryLabel(it), lower) }.map { it.id }
                        if (catIds.isNotEmpty()) {
                            ors += "categoryId IN (${catIds.joinToString(",") { "?" }})"; args.addAll(catIds)
                        }
                        val walletIds = wallets.filter { nameMatches(it.name, walletLabel(it), lower) }.map { it.id }
                        if (walletIds.isNotEmpty()) {
                            ors += "walletId IN (${walletIds.joinToString(",") { "?" }})"; args.addAll(walletIds)
                        }
                        clauses += ors.joinToString(" OR ", "(", ")")
                    }
                }
            }
            return SearchSql(if (clauses.isEmpty()) "1 = 1" else clauses.joinToString(" AND "), args)
        }

        /**
         * True when [normalizedToken] (already [TransactionSearchKey.normalize]d) is contained in the
         * stored [rawName] or in the displayed [displayName] (e.g. "Food" shown as "Еда").
         */
        internal fun nameMatches(rawName: String, displayName: String?, normalizedToken: String): Boolean =
            TransactionSearchKey.normalize(rawName).contains(normalizedToken) ||
                (displayName != null && TransactionSearchKey.normalize(displayName).contains(normalizedToken))

        /** `%word%` LIKE pattern (escaped) over `searchKey`, normalized like the column. */
        internal fun likePattern(word: String): String = "%" + escapeLike(TransactionSearchKey.normalize(word)) + "%"

        private fun escapeLike(s: String): String =
            s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    }
}
