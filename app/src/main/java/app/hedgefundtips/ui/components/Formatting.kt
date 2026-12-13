package app.hedgefundtips.ui.components

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private const val MINUS = '−'

/** Formats [value] with an explicit sign: "+1.25", "−0.40", "0.00" (a zero has no sign). Uses a real minus sign. */
fun formatSigned(value: BigDecimal, decimals: Int = 2, suffix: String = ""): String {
    val rounded = value.setScale(decimals, RoundingMode.HALF_UP)
    val sign = when (rounded.signum()) {
        1 -> "+"
        -1 -> MINUS.toString()
        else -> ""
    }
    return sign + rounded.abs().toPlainString() + suffix
}

/** Direction of a change, for colour and for the screen reader. */
enum class Direction { Up, Down, Flat }

fun directionOf(value: BigDecimal, decimals: Int = 2): Direction =
    when (value.setScale(decimals, RoundingMode.HALF_UP).signum()) {
        1 -> Direction.Up
        -1 -> Direction.Down
        else -> Direction.Flat
    }

private val DUTCH_SYMBOLS = DecimalFormatSymbols(Locale.forLanguageTag("nl-NL"))

/** Euro amount in Dutch formatting, as in the spec: "€ 48.210,40". */
fun formatEur(value: BigDecimal): String {
    val format = DecimalFormat("#,##0.00", DUTCH_SYMBOLS)
    val rounded = value.setScale(2, RoundingMode.HALF_UP)
    val sign = if (rounded.signum() < 0) MINUS.toString() else ""
    return "€ $sign" + format.format(rounded.abs())
}

/** Signed euro change: "+€ 12,30", "−€ 4,00". */
fun formatEurSigned(value: BigDecimal): String {
    val rounded = value.setScale(2, RoundingMode.HALF_UP)
    val sign = when (rounded.signum()) {
        1 -> "+"
        -1 -> MINUS.toString()
        else -> ""
    }
    return sign + formatEur(rounded.abs())
}

/** An amount in its own currency, Dutch formatting: "€ 48,10", "USD 1.234,56", "GBp 512,00". */
fun formatMoney(value: BigDecimal, currency: String): String {
    if (currency == "EUR") return formatEur(value)
    val format = DecimalFormat("#,##0.00", DUTCH_SYMBOLS)
    val rounded = value.setScale(2, RoundingMode.HALF_UP)
    val sign = if (rounded.signum() < 0) MINUS.toString() else ""
    return "$currency $sign" + format.format(rounded.abs())
}

private val THOUSAND = BigDecimal(1000)

private val COMPACT_STEPS = listOf(
    BigDecimal("1000000000000") to "T",
    BigDecimal("1000000000") to "B",
    BigDecimal("1000000") to "M",
)

/** A large amount shortened for key stats: "USD 123,5B". */
fun formatCompact(value: BigDecimal, currency: String?): String {
    // The largest step the value reaches, one step up when rounding would show 1.000 (999.96M -> "1B").
    val index = COMPACT_STEPS.indexOfFirst { value.abs() >= it.first }
    val bumpUp = index > 0 &&
        value.abs().divide(COMPACT_STEPS[index].first).setScale(1, RoundingMode.HALF_UP) >= THOUSAND
    val (step, suffix) = when {
        index < 0 -> BigDecimal.ONE to ""
        bumpUp -> COMPACT_STEPS[index - 1]
        else -> COMPACT_STEPS[index]
    }
    val format = DecimalFormat("#,##0.#", DUTCH_SYMBOLS)
    val prefix = currency?.let { if (it == "EUR") "€ " else "$it " }.orEmpty()
    val sign = if (value.signum() < 0) MINUS.toString() else ""
    return prefix + sign + format.format(value.abs().divide(step).setScale(1, RoundingMode.HALF_UP)) + suffix
}

/** A plain decimal in Dutch formatting, e.g. a P/E of "24,5" or a quantity of "12,5". */
fun formatDecimal(value: BigDecimal, maxDecimals: Int = 2): String {
    val pattern = if (maxDecimals > 0) "#,##0." + "#".repeat(maxDecimals) else "#,##0"
    val format = DecimalFormat(pattern, DUTCH_SYMBOLS)
    return format.format(value.setScale(maxDecimals, RoundingMode.HALF_UP))
}
