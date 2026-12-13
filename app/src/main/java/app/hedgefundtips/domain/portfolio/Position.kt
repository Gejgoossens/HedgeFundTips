package app.hedgefundtips.domain.portfolio

import java.math.BigDecimal

enum class PositionType { STOCK, ETF }

/** A holding. Lives on the phone only (ADR 0004). [currency] is the currency of [averageBuyPrice]. */
data class Position(
    val id: Long = 0,
    val ticker: String,
    val exchange: String,
    val name: String,
    val type: PositionType,
    val quantity: BigDecimal,
    val averageBuyPrice: BigDecimal,
    val currency: String,
)
