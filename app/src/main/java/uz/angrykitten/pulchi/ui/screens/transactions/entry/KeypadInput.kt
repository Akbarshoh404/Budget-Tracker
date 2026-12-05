package uz.angrykitten.pulchi.ui.screens.transactions.entry

import uz.angrykitten.pulchi.ui.util.plainAmount
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.ui.components.CalculatorEvaluator
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure rules for what the calculator keypad does to an amount expression. [decimals] is the
 * entry currency's display precision (FxCurrencies.decimals): 0 for UZS / KRW / JPY, where the
 * "." key is disabled and results are rounded to whole units.
 */
object KeypadInput {
    const val MAX_LENGTH = 18

    private val operatorChars = setOf('+', '−', '×', '÷', '-', '*', '/')
    private val operatorTokens = setOf("+", "−", "×", "÷")

    fun isOperator(c: Char): Boolean = c in operatorChars

    /** The number currently being typed (everything after the last operator). */
    fun currentNumber(expr: String): String {
        val i = expr.indexOfLast { isOperator(it) }
        return if (i < 0) expr else expr.substring(i + 1)
    }

    /** Whether the "." key does anything for a currency with [decimals] display decimals. */
    fun decimalAllowed(decimals: Int): Boolean = decimals > 0

    /** [expr] after pressing [token] ("0".."9", "000", ".", "+", "−", "×", "÷"). */
    fun append(expr: String, token: String, decimals: Int): String {
        val maxFraction = decimals.coerceIn(0, 2)
        val cur = currentNumber(expr)
        val next = when {
            token == "." -> {
                if (!decimalAllowed(maxFraction) || '.' in cur) return expr
                if (cur.isEmpty()) expr + "0." else "$expr."
            }
            token.isNotEmpty() && token.all { it == '0' } && token.length > 1 -> {
                // "000": pointless on an empty / zero number; inside a fraction, only as many as fit.
                if (cur.isEmpty() || cur == "0") return expr
                if ('.' in cur) {
                    val room = maxFraction - cur.substringAfter('.').length
                    if (room <= 0) return expr
                    expr + "0".repeat(minOf(room, token.length))
                } else {
                    expr + token
                }
            }
            token in operatorTokens -> {
                if (expr.isEmpty()) return expr
                val last = expr.last()
                when {
                    isOperator(last) || last == '.' -> expr.dropLast(1) + token
                    else -> expr + token
                }
            }
            token.length == 1 && token[0].isDigit() -> {
                if ('.' in cur && cur.substringAfter('.').length >= maxFraction) return expr
                if (cur == "0") expr.dropLast(1) + token else expr + token
            }
            else -> return expr
        }
        return if (next.length > MAX_LENGTH) expr else next
    }

    /** Backspace. */
    fun backspace(expr: String): String = expr.dropLast(1)

    /** "=": evaluates and writes the result back as keypad input, rounded to [decimals]. */
    fun equals(expr: String, decimals: Int): String {
        if (expr.isEmpty()) return expr
        val minor = evaluateMinor(expr, decimals)
        return plain(minor)
    }

    /**
     * Re-fits an existing expression to a currency with [decimals] (e.g. switching the entry
     * currency from $ to UZS turns "12.5" into "13"). Returns [expr] unchanged when it already fits.
     */
    fun fitToDecimals(expr: String, decimals: Int): String {
        if (expr.isEmpty()) return expr
        val maxFraction = decimals.coerceIn(0, 2)
        val tooPrecise = Regex("""\.(\d*)""").findAll(expr).any { it.groupValues[1].length > maxFraction }
        if (!tooPrecise) return expr
        return plain(evaluateMinor(expr, decimals))
    }

    /** The expression's value in minor units (×100), rounded to the currency's [decimals]. */
    fun evaluateMinor(expr: String, decimals: Int): Long {
        if (expr.isEmpty()) return 0L
        return roundMinor(Money.fromMajor(CalculatorEvaluator.evaluate(expr)).minorUnits, decimals)
    }

    /** Rounds minor units (always ×100) half-up to [decimals] display decimals. */
    fun roundMinor(minor: Long, decimals: Int): Long {
        val d = decimals.coerceIn(0, 2)
        if (d >= 2) return minor
        val factor = if (d == 1) 10L else 100L
        return BigDecimal.valueOf(minor)
            .divide(BigDecimal.valueOf(factor), 0, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(factor))
            .toLong()
    }

    /** Calculator-ready text for minor units: "12700000", "19.5" — never scientific notation. */
    fun plain(minor: Long): String = plainAmount(minor)

    fun hasOperator(expr: String): Boolean = CalculatorEvaluator.hasOperator(expr)
}
