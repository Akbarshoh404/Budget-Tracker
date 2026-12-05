package uz.angrykitten.pulchi.ui.util

import uz.angrykitten.pulchi.domain.model.Money
import java.math.BigDecimal

/*
 * The one home for amount-field text helpers. Fields keep a raw "1250000.5" string; display
 * grouping comes from ThousandsSeparatorTransformation, formatting of saved money from MoneyFormatter.
 */

/**
 * Normalises what the user typed into an amount field to a raw "1250000.5" string.
 * Commas are treated as grouping, except a trailing ",5" / ",50" typed on a comma-decimal keyboard.
 */
fun cleanAmountInput(raw: String, maxLength: Int = 15): String {
    var s = raw.filter { it.isDigit() || it == '.' || it == ',' }
    s = if (!s.contains('.') && s.count { it == ',' } == 1 && s.substringAfter(',').length <= 2) {
        // A decimal key typed as a comma ("12,5").
        s.replace(',', '.')
    } else {
        s.replace(",", "")
    }
    // Keep only the first decimal point and at most two decimals.
    val dot = s.indexOf('.')
    if (dot >= 0) {
        val intPart = s.substring(0, dot)
        val frac = s.substring(dot + 1).replace(".", "").take(2)
        s = "$intPart.$frac"
    }
    return s.take(maxLength)
}

/** Parses a cleaned amount string to minor units (0 when blank / invalid). */
fun parseAmountMinor(raw: String): Long = Money.fromMajorString(raw.replace(",", "")).minorUnits

/** Plain "1250000" / "12.5" for pre-filling an amount field (never scientific notation); "" for zero. */
fun plainAmount(minor: Long): String =
    if (minor == 0L) "" else BigDecimal.valueOf(minor).movePointLeft(2).stripTrailingZeros().toPlainString()

/** [plainAmount] for a [Money]. */
fun Money.toInputString(): String = plainAmount(minorUnits)

/** Raw amount text that may be negative (balances can be overdrawn): "-1250000.5". */
fun cleanSignedAmountInput(raw: String): String {
    val negative = raw.trimStart().startsWith("-")
    val body = cleanAmountInput(raw)
    return if (negative) "-$body" else body
}

/** Pre-fill text for a (possibly negative) minor amount; blank for zero so the placeholder shows. */
fun signedPlainAmount(minor: Long): String =
    if (minor < 0) "-" + plainAmount(-minor) else plainAmount(minor)

/** Parses [cleanSignedAmountInput] text to minor units ("-" alone or blank → 0). */
fun parseSignedAmountMinor(raw: String): Long {
    val t = raw.trim()
    if (t == "-" || t.isEmpty()) return 0L
    return parseAmountMinor(t)
}
