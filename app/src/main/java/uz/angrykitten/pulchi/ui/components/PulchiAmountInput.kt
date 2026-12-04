package uz.angrykitten.pulchi.ui.components

import uz.angrykitten.pulchi.domain.model.Money
import java.math.BigDecimal

/**
 * Normalises what the user typed into an amount field to a raw "1250000.5" string
 * (display grouping comes from ThousandsSeparatorTransformation).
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

/** Plain "1250000" / "12.5" for pre-filling an amount field (never scientific notation). */
fun Money.toInputString(): String {
    if (minorUnits == 0L) return ""
    return BigDecimal(minorUnits).movePointLeft(2).stripTrailingZeros().toPlainString()
}
