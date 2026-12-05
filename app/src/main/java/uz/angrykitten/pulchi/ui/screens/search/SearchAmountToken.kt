package uz.angrykitten.pulchi.ui.screens.search

import uz.angrykitten.pulchi.data.backup.CsvImportParser

/**
 * Amount tokens in Search ("12,5", "12,500", "1,234.56", ">12,5", "<1 000") — shared by [SearchSql]
 * and [SearchViewModel.filterTransactions] so SQL and in-memory search always agree.
 *
 * A token counts as an amount only when it is made of digits and separators (',' '.', NBSP /
 * narrow / thin spaces, apostrophes, underscores; optional leading '-'). It is then read with the app's
 * one amount rule set ([CsvImportParser.parseAmountMinor]): the last separator followed by 1–2
 * digits is the decimal mark; a single separator followed by exactly 3 digits is grouping
 * ("12,500" → 12,500.00, "12,5" → 12.50, "1.234,56" → 1,234.56).
 */
internal object SearchAmountToken {

    private val AMOUNT = Regex("^-?[0-9.,\u00A0\u202F\u2009'_]*[0-9][0-9.,\u00A0\u202F\u2009'_]*$")

    /** Minor units of [token] when it is a plain amount, else null (then it is a text token). */
    fun parseMinor(token: String): Long? {
        val t = token.trim()
        if (!AMOUNT.matches(t)) return null
        return CsvImportParser.parseAmountMinor(t)
    }

    /** `>x` / `<x` bound: (isGreater, minor), or null when [token] is not a valid bound. */
    fun parseBound(token: String): Pair<Boolean, Long>? {
        if (token.length < 2 || (token[0] != '>' && token[0] != '<')) return null
        val minor = parseMinor(token.substring(1)) ?: return null
        return (token[0] == '>') to minor
    }
}
