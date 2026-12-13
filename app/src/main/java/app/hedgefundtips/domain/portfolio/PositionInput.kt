package app.hedgefundtips.domain.portfolio

import java.math.BigDecimal

/** Which field of the add/edit position form is wrong. */
enum class PositionInputError { INSTRUMENT, ALREADY_HELD, QUANTITY, PRICE, CURRENCY, STORAGE }

/** Valid form input, ready to become a [Position]. */
data class PositionAmounts(val quantity: BigDecimal, val averageBuyPrice: BigDecimal, val currency: String)

/** [amounts] is set only when [errors] is empty. */
data class PositionInputResult(val amounts: PositionAmounts?, val errors: Set<PositionInputError>)

private val PLAIN_NUMBER = Regex("""\d+(\.\d+)?""")
private val CURRENCY_CODE = Regex("[A-Za-z]{3}")
private val DUTCH_COMMA = Regex("""\d+,\d+|\d{1,3}(\.\d{3})+,\d+""")
private val AMBIGUOUS_DOT = Regex("""[1-9]\d{0,2}(\.\d{3})+""") // a leading 0 is never a thousands group

/**
 * An amount as the owner types it: a Dutch decimal comma ("12,5"), Dutch thousands dots with a comma ("1.234,56")
 * or a plain dot ("12.5"). A dot without a comma is a decimal point, except "1.000"-style input, which is
 * ambiguous. Null for that and anything else, including negatives and English formatting such as "1,234.56".
 */
fun parseAmount(text: String): BigDecimal? {
    val compact = text.filterNot { it.isWhitespace() || it == '\u00A0' }
    // Refuse what can't be read safely rather than guess: a comma form whose dots are not real thousands groups
    // ("1.5,3", "1,234.56"), or a lone dot followed by exactly three digits ("1.000"), which may mean a thousand.
    val badComma = ',' in compact && !DUTCH_COMMA.matches(compact)
    val thousandsDot = ',' !in compact && AMBIGUOUS_DOT.matches(compact)
    if (badComma || thousandsDot) return null
    val plain = if (',' in compact) compact.replace(".", "").replace(',', '.') else compact
    return if (PLAIN_NUMBER.matches(plain)) BigDecimal(plain) else null
}

/** A three-letter currency code in upper case, except Yahoo's pence codes, which keep their case. Null if invalid. */
fun parseCurrency(text: String): String? {
    val code = text.trim()
    return when {
        code in PENCE_CODES -> code
        CURRENCY_CODE.matches(code) -> code.uppercase()
        else -> null
    }
}

/** Rules: quantity > 0, average price ≥ 0, a valid currency code. */
fun validatePositionInput(quantity: String, price: String, currency: String): PositionInputResult {
    val qty = parseAmount(quantity)?.takeIf { it.signum() > 0 }
    val avg = parseAmount(price)
    val code = parseCurrency(currency)
    val errors = buildSet {
        if (qty == null) add(PositionInputError.QUANTITY)
        if (avg == null) add(PositionInputError.PRICE)
        if (code == null) add(PositionInputError.CURRENCY)
    }
    val amounts = if (qty != null && avg != null && code != null) PositionAmounts(qty, avg, code) else null
    return PositionInputResult(amounts, errors)
}

/** An amount shown back in the form, with a Dutch decimal comma: 12.50 becomes "12,5". */
fun formatAmountInput(value: BigDecimal): String = value.stripTrailingZeros().toPlainString().replace('.', ',')
