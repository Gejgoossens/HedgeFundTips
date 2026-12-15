package app.hedgefundtips.ui.stock

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import app.hedgefundtips.domain.market.KeyStats
import app.hedgefundtips.domain.market.NewsItem
import app.hedgefundtips.ui.components.Sentiment
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

// Made-up data only.
private val previewStock = StockUiState(
    tomLoaded = true,
    ticker = "DEMO",
    loading = false,
    name = "Demo Holding",
    position = PositionPart(
        BigDecimal("12"),
        BigDecimal("98.50"),
        "USD",
        BigDecimal("1250.40"),
        BigDecimal("160.20"),
        BigDecimal("14.69"),
    ),
    price = BigDecimal("112.35"),
    currency = "USD",
    dayChange = BigDecimal("-1.20"),
    dayChangePercent = BigDecimal("-1.06"),
    pricesAt = Instant.parse("2026-12-11T15:30:00Z"),
    chart = listOf(100f, 104f, 101f, 108f, 110f, 109f, 112f),
    stats = KeyStats(
        symbol = "DEMO",
        currency = "USD",
        marketCap = BigDecimal("123456789012"),
        peRatio = BigDecimal("24.5"),
        dividendYield = BigDecimal("0.0123"),
        low52 = BigDecimal("81.5"),
        high52 = BigDecimal("142.25"),
        nextEarnings = Instant.parse("2027-02-03T21:00:00Z"),
        sector = "Technology",
        industry = "Semiconductors",
    ),
    tomSaid = listOf(
        TomSaid(
            102,
            "DEMO",
            LocalDate.of(2026, 12, 10),
            Sentiment.Negative,
            "Voorzichtig na een zwak kwartaal.",
            Sentiment.Positive,
        ),
        TomSaid(95, "DEMO", LocalDate.of(2026, 11, 20), Sentiment.Positive, "Sterke marges.", null),
    ),
    sectorNotes = listOf(SectorNote(102, "semiconductors", Sentiment.Negative, "Trager jaar verwacht.")),
    news = listOf(NewsItem("Demo Holding beats estimates", "Demo Wire", Instant.EPOCH, "https://example.com/a")),
)

@Preview(showBackground = true, widthDp = 390, heightDp = 1600)
@Composable
private fun StockScreenPreview() {
    HedgeFundTipsTheme { StockScreen(previewStock, StockActions()) }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun StockScreenOfflineEtfPreview() {
    val etf = previewStock.copy(
        ticker = "DEMW.DE",
        name = "Demo World ETF",
        stale = true,
        stats = KeyStats("DEMW.DE", currency = "EUR", dividendYield = BigDecimal("0.0185")),
        tomSaid = emptyList(),
        sectorNotes = emptyList(),
        news = emptyList(),
    )
    HedgeFundTipsTheme { StockScreen(etf, StockActions()) }
}
