package app.hedgefundtips.domain.portfolio

/** What a positions file gave: the [positions] read, and the 1-based line numbers that were skipped. */
data class PositionsCsvResult(val positions: List<Position>, val skippedLines: List<Int>, val headerOk: Boolean = true)

/**
 * The app's own positions file (until the Saxo export is known, #9):
 * `ticker;name;exchange;type;quantity;average_price;currency`, separated by `;` or `,`.
 * Only ticker, quantity, average_price and currency are required; name defaults to the ticker, type to STOCK.
 * Amounts may use a decimal point or a Dutch comma. A bad line is skipped and reported, the rest still import.
 */
object PositionsCsv {
    private val REQUIRED = listOf("ticker", "quantity", "average_price", "currency")

    fun parse(text: String): PositionsCsvResult {
        val lines = text.removePrefix("﻿").lines().mapIndexed { i, line -> i + 1 to line.trim() }
            .filter { it.second.isNotEmpty() }
        val header = lines.firstOrNull()?.second.orEmpty()
        val separator = if (';' in header) ';' else ','
        val columns = header.split(separator).map { it.trim().lowercase() }
        if (!columns.containsAll(REQUIRED)) {
            return PositionsCsvResult(emptyList(), lines.drop(1).map { it.first }, headerOk = false)
        }
        val positions = mutableListOf<Position>()
        val skipped = mutableListOf<Int>()
        for ((number, line) in lines.drop(1)) {
            val cells = line.split(separator).map { it.trim() }
            val row = columns.zip(cells).toMap()
            val position = toPosition(row)
            if (position == null) skipped += number else positions += position
        }
        return PositionsCsvResult(positions, skipped)
    }

    private fun toPosition(row: Map<String, String>): Position? {
        val ticker = row["ticker"]?.uppercase()?.takeIf { it.isNotEmpty() }
        val amounts = validatePositionInput(
            row["quantity"].orEmpty(),
            row["average_price"].orEmpty(),
            row["currency"].orEmpty(),
        ).amounts
        val type = when (row["type"]?.uppercase()) {
            null, "", "STOCK" -> PositionType.STOCK
            "ETF" -> PositionType.ETF
            else -> null
        }
        if (ticker == null || amounts == null || type == null) return null
        return Position(
            ticker = ticker,
            exchange = row["exchange"].orEmpty(),
            name = row["name"]?.takeIf { it.isNotEmpty() } ?: ticker,
            type = type,
            quantity = amounts.quantity,
            averageBuyPrice = amounts.averageBuyPrice,
            currency = amounts.currency,
        )
    }
}
