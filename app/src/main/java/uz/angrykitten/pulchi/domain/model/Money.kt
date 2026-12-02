package uz.angrykitten.pulchi.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@JvmInline
value class Money(val minorUnits: Long) : Comparable<Money> {

    operator fun plus(other: Money): Money = Money(minorUnits + other.minorUnits)
    operator fun minus(other: Money): Money = Money(minorUnits - other.minorUnits)
    operator fun unaryMinus(): Money = Money(-minorUnits)

    fun abs(): Money = Money(kotlin.math.abs(minorUnits))
    fun toMajorDouble(): Double = minorUnits / 100.0
    fun toBigDecimal(): BigDecimal = BigDecimal(minorUnits).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)

    val isZero: Boolean get() = minorUnits == 0L
    val isPositive: Boolean get() = minorUnits > 0L
    val isNegative: Boolean get() = minorUnits < 0L

    override fun compareTo(other: Money): Int = minorUnits.compareTo(other.minorUnits)

    companion object {
        val ZERO = Money(0L)

        fun fromMajor(amount: Double): Money {
            if (amount.isNaN() || amount.isInfinite()) return ZERO
            return Money(BigDecimal.valueOf(amount).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong())
        }

        fun fromMajorString(raw: String): Money {
            val cleaned = raw.replace(" ", "").replace(",", ".").trim()
            val bd = cleaned.toBigDecimalOrNull() ?: return ZERO
            return Money(bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong())
        }
    }
}

data class CurrencySpec(
    val symbol: String,
    val decimals: Int,
    val prefixSymbol: Boolean,
    val groupingSeparator: Char
)

object MoneyFormatter {

    fun specFor(currencySymbol: String): CurrencySpec = when (currencySymbol.uppercase(Locale.ROOT)) {
        "UZS" -> CurrencySpec("UZS", decimals = 0, prefixSymbol = false, groupingSeparator = ' ')
        "₸" -> CurrencySpec("₸", decimals = 0, prefixSymbol = false, groupingSeparator = ' ')
        "₩" -> CurrencySpec("₩", decimals = 0, prefixSymbol = true, groupingSeparator = ',')
        "¥" -> CurrencySpec("¥", decimals = 0, prefixSymbol = true, groupingSeparator = ',')
        "€" -> CurrencySpec("€", decimals = 2, prefixSymbol = true, groupingSeparator = ',')
        "£" -> CurrencySpec("£", decimals = 2, prefixSymbol = true, groupingSeparator = ',')
        else -> CurrencySpec(currencySymbol, decimals = 2, prefixSymbol = true, groupingSeparator = ',')
    }

    fun format(money: Money, currencySymbol: String, showPlus: Boolean = false): String {
        val spec = specFor(currencySymbol)
        val sign = when {
            money.minorUnits < 0L -> "-"
            showPlus && money.minorUnits > 0L -> "+"
            else -> ""
        }
        val absMajor = money.abs().toBigDecimal()
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = spec.groupingSeparator
            decimalSeparator = '.'
        }
        val pattern = if (spec.decimals == 0) "#,##0" else "#,##0.00"
        val df = DecimalFormat(pattern, symbols).apply {
            roundingMode = RoundingMode.HALF_UP
        }
        val numberStr = df.format(absMajor)
        return if (spec.prefixSymbol) {
            "$sign${spec.symbol}$numberStr"
        } else {
            "$sign$numberStr ${spec.symbol}"
        }
    }

    fun splitParts(money: Money, currencySymbol: String): FormattedMoneyParts {
        val spec = specFor(currencySymbol)
        val absMajor = money.abs().toBigDecimal()
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = spec.groupingSeparator
            decimalSeparator = '.'
        }
        val integerPart = DecimalFormat("#,##0", symbols).apply {
            roundingMode = RoundingMode.DOWN
        }.format(absMajor.setScale(0, RoundingMode.DOWN))

        val fractionPart = if (spec.decimals > 0) {
            val frac = (abs(money.minorUnits) % 100L).toString().padStart(2, '0')
            ".$frac"
        } else {
            ""
        }

        val sign = if (money.minorUnits < 0L) "-" else ""
        return FormattedMoneyParts(
            sign = sign,
            symbol = spec.symbol,
            integer = integerPart,
            fraction = fractionPart,
            prefixSymbol = spec.prefixSymbol
        )
    }
}

data class FormattedMoneyParts(
    val sign: String,
    val symbol: String,
    val integer: String,
    val fraction: String,
    val prefixSymbol: Boolean
)
