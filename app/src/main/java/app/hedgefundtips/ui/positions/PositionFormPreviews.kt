package app.hedgefundtips.ui.positions

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.InstrumentType
import app.hedgefundtips.domain.portfolio.PositionInputError
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme

// Made-up instruments only (public repo).
private val demo = Instrument("DEMO.AS", "Demo Holdings NV", "AMS", InstrumentType.STOCK)

@Composable
private fun Form(state: PositionFormState) {
    HedgeFundTipsTheme { PositionFormScreen(state, PositionFormActions(), onBack = {}, onDone = {}) }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun SearchPreview() = Form(
    PositionFormState(
        query = "demo",
        results = listOf(demo, Instrument("DEMO", "Demo Index ETF", "NYSEArca", InstrumentType.ETF)),
    ),
)

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun AddWithErrorsPreview() = Form(
    PositionFormState(
        selected = demo,
        quantity = "0",
        price = "48,20",
        currency = "EU",
        errors = setOf(PositionInputError.QUANTITY, PositionInputError.CURRENCY),
    ),
)

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun EditPreview() = Form(
    PositionFormState(mode = FormMode.Edit, selected = demo, quantity = "12,5", price = "48,2", currency = "EUR"),
)
