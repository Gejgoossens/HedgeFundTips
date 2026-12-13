package app.hedgefundtips.ui.positions

import android.database.SQLException
import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.market.InstrumentType
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PositionInputError
import app.hedgefundtips.domain.portfolio.PositionType
import app.hedgefundtips.domain.portfolio.formatAmountInput
import app.hedgefundtips.domain.portfolio.validatePositionInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Name of the navigation argument that holds the ticker to edit (see EditPositionRoute). Absent when adding. */
const val EDIT_TICKER_ARG = "ticker"

/**
 * Add or edit one position. Only the search query goes to Yahoo (ADR 0004); quantities and prices stay on the phone.
 */
@OptIn(FlowPreview::class)
@HiltViewModel
class PositionFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val positions: PositionRepository,
    private val market: MarketRepository,
) : ViewModel() {
    private val editTicker: String? = savedStateHandle.get<String>(EDIT_TICKER_ARG)
    private val query = MutableStateFlow("")
    private var editing: Position? = null
    private var saving = false
    private val mutableState =
        MutableStateFlow(PositionFormState(mode = if (editTicker == null) FormMode.Add else FormMode.Loading))
    val state: StateFlow<PositionFormState> = mutableState.asStateFlow()

    init {
        editTicker?.let { ticker -> viewModelScope.launch { loadForEdit(ticker) } }
        viewModelScope.launch {
            query.debounce(SEARCH_DEBOUNCE_MS).distinctUntilChanged().collectLatest { search(it) }
        }
    }

    fun onQueryChange(text: String) {
        mutableState.update { it.copy(query = text) }
        query.value = text.trim()
    }

    fun select(instrument: Instrument) {
        // Results stay in state (hidden while an instrument is selected), so "Change" shows them again.
        mutableState.update { it.copy(selected = instrument, errors = emptySet()) }
        viewModelScope.launch {
            // The quote tells the trading currency; the owner can still change it. A late answer for an
            // instrument that is no longer selected must not fill the form.
            val currency = market.quotes(listOf(instrument.symbol)).value[instrument.symbol]?.currency
            mutableState.update {
                if (currency != null && it.selected == instrument && it.currency.isBlank()) {
                    it.copy(currency = currency)
                } else {
                    it
                }
            }
        }
    }

    /** Only while adding: an existing position keeps its instrument (the stock screen it came from points at it). */
    fun clearSelection() = mutableState.update {
        if (it.mode == FormMode.Add) it.copy(selected = null, currency = "") else it
    }

    fun onQuantityChange(text: String) = mutableState.update { it.copy(quantity = text) }

    fun onPriceChange(text: String) = mutableState.update { it.copy(price = text) }

    fun onCurrencyChange(text: String) = mutableState.update { it.copy(currency = text) }

    fun save() {
        if (saving) return
        val current = mutableState.value
        val input = validatePositionInput(current.quantity, current.price, current.currency)
        val instrument = current.selected
        val amounts = input.amounts
        if (instrument == null || amounts == null) {
            val missing = if (instrument == null) setOf(PositionInputError.INSTRUMENT) else emptySet()
            mutableState.update { it.copy(errors = input.errors + missing) }
            return
        }
        val position = Position(
            id = editing?.id ?: 0,
            ticker = instrument.symbol,
            exchange = instrument.exchange,
            name = instrument.name,
            type = if (instrument.type == InstrumentType.ETF) PositionType.ETF else PositionType.STOCK,
            quantity = amounts.quantity,
            averageBuyPrice = amounts.averageBuyPrice,
            currency = amounts.currency,
        )
        saving = true
        viewModelScope.launch {
            try {
                // One position per ticker (the Yahoo symbol already names the listing). The stock screen and edit
                // look positions up by ticker, and the database's unique (ticker, exchange) refuses most duplicates.
                val held = positions.observePositions().first()
                    .any { it.ticker == position.ticker && it.id != position.id }
                if (held) {
                    mutableState.update { it.copy(errors = setOf(PositionInputError.ALREADY_HELD)) }
                } else {
                    if (editing == null) positions.add(position) else positions.update(position)
                    mutableState.update { it.copy(errors = emptySet(), done = true) }
                }
            } catch (ignored: SQLiteConstraintException) {
                mutableState.update { it.copy(errors = setOf(PositionInputError.ALREADY_HELD)) }
            } catch (ignored: SQLException) {
                mutableState.update { it.copy(errors = setOf(PositionInputError.STORAGE)) }
            } finally {
                saving = false
            }
        }
    }

    fun delete() {
        val position = editing ?: return
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                positions.delete(position.id)
                mutableState.update { it.copy(done = true) }
            } catch (ignored: SQLException) {
                mutableState.update { it.copy(errors = setOf(PositionInputError.STORAGE)) }
            } finally {
                saving = false
            }
        }
    }

    private suspend fun search(text: String) {
        if (text.length < MIN_QUERY_LENGTH) {
            mutableState.update { it.copy(results = emptyList(), searching = false, searchFailed = false) }
            return
        }
        mutableState.update { it.copy(searching = true, searchFailed = false) }
        val result = market.search(text)
        val found = result.getOrDefault(emptyList()).filter { it.type != InstrumentType.OTHER }
        mutableState.update { it.copy(searching = false, results = found, searchFailed = result.isFailure) }
    }

    private suspend fun loadForEdit(ticker: String) {
        val position = positions.observePositions().first().firstOrNull { it.ticker == ticker }
        editing = position
        mutableState.update { state ->
            if (position == null) {
                state.copy(mode = FormMode.NotFound)
            } else {
                state.copy(
                    mode = FormMode.Edit,
                    selected = Instrument(
                        symbol = position.ticker,
                        name = position.name,
                        exchange = position.exchange,
                        type = if (position.type == PositionType.ETF) InstrumentType.ETF else InstrumentType.STOCK,
                    ),
                    quantity = formatAmountInput(position.quantity),
                    price = formatAmountInput(position.averageBuyPrice),
                    currency = position.currency,
                )
            }
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 400L
        const val MIN_QUERY_LENGTH = 2
    }
}
