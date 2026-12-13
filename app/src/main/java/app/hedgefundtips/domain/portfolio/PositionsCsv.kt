package app.hedgefundtips.domain.portfolio

/** One good row. [nameGiven] and [typeGiven] say whether the file had them, so an import can keep a held value. */
data class PositionRow(val position: Position, val nameGiven: Boolean, val typeGiven: Boolean)

/** What a positions file gave: the good [rows], and the 1-based line numbers that were skipped. */
data class PositionsCsvResult(val rows: List<PositionRow>, val skippedLines: List<Int>, val headerOk: Boolean = true) {
    val positions: List<Position> get() = rows.map { it.position }
}

/**
 * The app's own positions file (until the Saxo export is known, #9):
 * `ticker;name;exchange;type;quantity;average_price;currency`, separated by `;` or `,`.
 * Only ticker, quantity, average_price and currency are required; name defaults to the ticker, type to STOCK.
 * Amounts may use a decimal point, or a Dutch comma in a `;` file. There is no quoting: a row with more cells than
 * the header is skipped. A bad line is skipped and reported, the rest still import.
 */
object PositionsCsv {
    private val REQUIRED = listOf("ticker", "quantity", "average_price", "currency")

    fun parse(text: String): PositionsCsvResult {
        val lines = text.removePrefix("\uFEFF").lines().mapIndexed { i, line -> i + 1 to line.trim() }
            .filter { it.second.isNotEmpty() }
        val header = lines.firstOrNull()?.second.orEmpty()
        val separator = if (';' in header) ';' else ','
        val columns = header.split(separator).map { it.trim().lowercase() }
        if (!columns.containsAll(REQUIRED)) {
            return PositionsCsvResult(emptyList(), lines.drop(1).map { it.first }, headerOk = false)
        }
        val rows = mutableListOf<PositionRow>()
        val skipped = mutableListOf<Int>()
        for ((number, line) in lines.drop(1)) {
            val cells = line.split(separator).map { it.trim() }
            val row = if (cells.size > columns.size) null else toRow(columns.zip(cells).toMap())
            if (row == null) skipped += number else rows += row
        }
        return PositionsCsvResult(rows, skipped)
    }

    private fun toRow(row: Map<String, String>): PositionRow? {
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
        val name = row["name"]?.takeIf { it.isNotEmpty() }
        val position = Position(
            ticker = ticker,
            exchange = row["exchange"].orEmpty(),
            name = name ?: ticker,
            type = type,
            quantity = amounts.quantity,
            averageBuyPrice = amounts.averageBuyPrice,
            currency = amounts.currency,
        )
        return PositionRow(position, nameGiven = name != null, typeGiven = !row["type"].isNullOrEmpty())
    }
}
