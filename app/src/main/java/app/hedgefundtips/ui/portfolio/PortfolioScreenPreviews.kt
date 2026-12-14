package app.hedgefundtips.ui.portfolio

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import app.hedgefundtips.domain.portfolio.PortfolioTotals
import app.hedgefundtips.ui.components.HoldingRow
import app.hedgefundtips.ui.components.Sentiment
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

// Made-up data only.
private val previewState = PortfolioUiState(
    hasPositions = true,
    totals = PortfolioTotals(
        value = BigDecimal("12500.00"),
        cost = BigDecimal("11000.00"),
        returnAbsolute = BigDecimal("1500.00"),
        returnPercent = BigDecimal("13.64"),
        dayChange = BigDecimal("-42.10"),
        dayChangePercent = BigDecimal("-0.34"),
        pricedCount = 3,
        noPriceCount = 0,
    ),
    pricesAt = Instant.parse("2026-12-11T15:30:00Z"),
    stocks = listOf(
        HoldingRow(1, "DEMO", "Demo Holding", BigDecimal("5000"), BigDecimal("12.5"), BigDecimal("8.1"), true),
        HoldingRow(2, "TEST.AS", "Test Company", BigDecimal("4000"), BigDecimal("-3"), BigDecimal("-2.4"), false),
    ),
    etfs = listOf(
        HoldingRow(3, "DEMW.DE", "Demo World ETF", BigDecimal("3500"), BigDecimal("1.2"), BigDecimal("4.0"), false),
    ),
)

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PortfolioScreenPreview() {
    HedgeFundTipsTheme { PortfolioScreen(previewState, {}, {}, {}, {}) }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PortfolioScreenEmptyPreview() {
    HedgeFundTipsTheme { PortfolioScreen(PortfolioUiState(), {}, {}, {}, {}) }
}

private val previewOverview = previewState.copy(
    view = PortfolioView.Overview,
    overview = OverviewUiState(
        negative = listOf(
            OverviewRow(
                "TEST.AS",
                "Test Company",
                BigDecimal("-2.4"),
                Sentiment.Negative,
                "Voorbeeldnotitie: marges staan onder druk.",
                12,
                LocalDate.of(2026, 12, 10),
                Sentiment.Positive,
            ),
        ),
        positive = listOf(
            OverviewRow(
                "DEMO",
                "Demo Holding",
                BigDecimal("8.1"),
                Sentiment.Positive,
                "Voorbeeldnotitie: sterke vraag.",
                12,
                LocalDate.of(2026, 12, 10),
                null,
            ),
        ),
        notMentioned = listOf(
            OverviewRow("DEMW.DE", "Demo World ETF", BigDecimal("4.0"), null, null, null, null, null),
        ),
        ideas = listOf(IdeaRow("IDEA", "Voorbeeldnotitie: nieuw idee.", 12, LocalDate.of(2026, 12, 10), 2)),
    ),
)

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PortfolioOverviewPreview() {
    HedgeFundTipsTheme { PortfolioScreen(previewOverview, {}, {}, {}, {}) }
}
