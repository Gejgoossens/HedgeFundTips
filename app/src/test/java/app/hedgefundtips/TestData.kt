package app.hedgefundtips

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.SectorSignal
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.episodes.TickerMention
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PositionType
import java.math.BigDecimal
import java.time.LocalDate

/** Made-up test data. Never real holdings (public repo). */
object TestData {
    fun position(
        id: Long,
        ticker: String,
        type: PositionType = PositionType.STOCK,
        qty: String = "10",
        currency: String = "EUR",
    ) = Position(id, ticker, "X", "Name $ticker", type, BigDecimal(qty), BigDecimal("1"), currency)

    fun episode(number: Int, vararg tickers: Pair<String, Sentiment>) = Episode(
        number = number,
        date = LocalDate.of(2026, 12, 1).plusDays(number.toLong()),
        url = "https://example.com/$number/",
        titleNl = "Aflevering $number",
        summaryNl = listOf("Een.", "Twee.", "Drie."),
        tickers = tickers.map { (t, s) -> TickerMention(t, s, "Notitie $t") },
        sectors = listOf(SectorSignal("semiconductors", Sentiment.NEGATIVE, "Trager.")),
    )
}
