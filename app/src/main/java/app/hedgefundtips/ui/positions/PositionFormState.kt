package app.hedgefundtips.ui.positions

import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.portfolio.PositionInputError

enum class FormMode { Add, Loading, Edit, NotFound }

/**
 * The add/edit position form. In [FormMode.Add] the owner searches ([query], [results]) and picks a [selected]
 * instrument; in [FormMode.Edit] the instrument is fixed. [done] tells the screen to close.
 */
data class PositionFormState(
    val mode: FormMode = FormMode.Add,
    val query: String = "",
    val searching: Boolean = false,
    val searchFailed: Boolean = false,
    val results: List<Instrument> = emptyList(),
    val selected: Instrument? = null,
    val quantity: String = "",
    val price: String = "",
    val currency: String = "",
    val errors: Set<PositionInputError> = emptySet(),
    val done: Boolean = false,
)

/** What the add/edit form can ask the ViewModel to do. */
data class PositionFormActions(
    val onQueryChange: (String) -> Unit = {},
    val onSelect: (Instrument) -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onQuantityChange: (String) -> Unit = {},
    val onPriceChange: (String) -> Unit = {},
    val onCurrencyChange: (String) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
)
