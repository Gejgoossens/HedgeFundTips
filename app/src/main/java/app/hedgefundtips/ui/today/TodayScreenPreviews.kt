package app.hedgefundtips.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import app.hedgefundtips.domain.portfolio.PortfolioTotals
import app.hedgefundtips.ui.components.HoldingRow
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import java.math.BigDecimal
import java.time.LocalDate

@Preview(showBackground = true, widthDp = 390, heightDp = 1400)
@Composable
private fun TodayScreenPreview() {
    val state = TodayUiState(
        greeting = Greeting.Morning,
        date = LocalDate.of(2026, 12, 11),
        hasPositions = true,
        totals = PortfolioTotals(
            value = BigDecimal("12345.67"),
            cost = BigDecimal("10000"),
            returnAbsolute = BigDecimal("2345.67"),
            returnPercent = BigDecimal("23.46"),
            dayChange = BigDecimal("-45.10"),
            dayChangePercent = BigDecimal("-0.36"),
            pricedCount = 3,
            noPriceCount = 0,
        ),
        mentionedCount = 1,
        stockCount = 2,
        etfCount = 1,
        chart = listOf(10f, 12f, 11f, 15f, 14f, 18f),
        latestEpisode = LatestEpisodeCard(
            102,
            LocalDate.of(2026, 12, 11),
            "Voorbeeldaflevering over chips",
            listOf("DEMO"),
        ),
        holdings = listOf(
            HoldingRow(1, "DEMO", "Demo Holding", BigDecimal("5000"), BigDecimal("12.5"), BigDecimal("8.1"), true),
            HoldingRow(2, "TEST.AS", "Test Company", BigDecimal("4000"), BigDecimal("-3"), BigDecimal("-2.4"), false),
            HoldingRow(3, "WRLD", "Demo World ETF", null, null, null, false),
        ),
    )
    HedgeFundTipsTheme {
        TodayScreen(state, onSelectRange = {}, onOpenEpisode = {}, onAddPosition = {}, onOpenStock = {})
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun TodayScreenEmptyPreview() {
    HedgeFundTipsTheme {
        TodayScreen(
            TodayUiState(date = LocalDate.of(2026, 12, 11)),
            onSelectRange = {},
            onOpenEpisode = {},
            onAddPosition = {},
            onOpenStock = {},
        )
    }
}
