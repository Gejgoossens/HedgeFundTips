package app.hedgefundtips.domain.portfolio

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Yahoo's codes for prices in pence; [Money.normalized] turns them into pounds. Case matters: "GBP" is pounds. */
val PENCE_CODES = setOf("GBp", "GBX")

/** An exact amount in a currency. Pence codes (GBp, GBX) are converted to pounds by [normalized]. */
data class Money(val amount: BigDecimal, val currency: String) {
    /** Pence become pounds (divide by 100), so "GBp" 250 is "GBP" 2.50. Other currencies are unchanged. */
    fun normalized(): Money = if (currency in PENCE_CODES) {
        Money(amount.divide(HUNDRED, MathContext.DECIMAL128), "GBP")
    } else {
        Money(amount, currency.uppercase())
    }

    private companion object {
        val HUNDRED = BigDecimal(100)
    }
}

/** Latest price info for one ticker, in the currency Yahoo quotes it in (may be pence). */
data class Quote(
    val price: BigDecimal,
    val previousClose: BigDecimal?,
    val currency: String,
)

/** Units of EUR for one unit of each (normalized) currency. EUR is always 1. */
class FxRates(private val eurPerUnit: Map<String, BigDecimal>) {
    fun toEur(money: Money): BigDecimal? {
        val m = money.normalized()
        val rate = if (m.currency == "EUR") BigDecimal.ONE else eurPerUnit[m.currency]
        return rate?.let { m.amount.multiply(it, MathContext.DECIMAL128) }
    }
}

internal fun BigDecimal.eur(): BigDecimal = setScale(2, RoundingMode.HALF_UP)
