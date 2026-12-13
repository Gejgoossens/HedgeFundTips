package app.hedgefundtips.ui.stock

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.domain.insights.InsightsUseCase
import app.hedgefundtips.domain.market.MarketRepository
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.ui.components.ChartRange
import app.hedgefundtips.ui.today.toMarket
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The route argument; matches StockRoute's property name. */
const val STOCK_TICKER_ARG = "ticker"

@HiltViewModel
class StockViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val positions: PositionRepository,
    private val market: MarketRepository,
    private val insights: InsightsUseCase,
    private val clock: Clock,
) : ViewModel() {
    val ticker: String = savedStateHandle.get<String>(STOCK_TICKER_ARG).orEmpty()

    private val range = MutableStateFlow(ChartRange.Month)
    private val data = MutableStateFlow(StockData())
    private val loaded = MutableStateFlow(false)
    private val position = positions.observePositions().map { list -> list.firstOrNull { it.ticker == ticker } }

    val state: StateFlow<StockUiState> = combine(position, data, range, loaded) { p, d, r, isLoaded ->
        if (isLoaded) stockState(ticker, p, d, r, clock) else StockUiState(ticker)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StockUiState(ticker))

    init {
        // Reload only when the holding itself or its currency changes, not on every quantity edit.
        viewModelScope.launch {
            position.distinctUntilChangedBy { it?.id to it?.currency }.collectLatest { if (!deleting) load(it) }
        }
        viewModelScope.launch {
            range.collectLatest { r -> data.update { it.copy(chart = market.chart(ticker, r.toMarket()).value) } }
        }
    }

    fun selectRange(newRange: ChartRange) {
        range.value = newRange
    }

    /** The held position's id, set by [load]; null when the ticker is not (or no longer) held. */
    private var positionId: Long? = null

    /** Set by [delete]: the position going away must not trigger a reload just before the screen closes. */
    private var deleting = false

    /** Deletes the position, then [onDone] (leave the screen). */
    fun delete(onDone: () -> Unit) {
        val id = positionId ?: return
        deleting = true
        viewModelScope.launch {
            var deleted = false
            try {
                positions.delete(id)
                deleted = true
            } finally {
                // A failed delete keeps the screen open: let reloads run again.
                if (!deleted) deleting = false
            }
            onDone()
        }
    }

    /** Price first (fast, from cache), then key stats, Tom's words and news. Only the ticker goes out. */
    private suspend fun load(p: Position?) {
        positionId = p?.id
        val quote = market.quotes(listOf(ticker))
        val currencies = setOfNotNull(p?.currency) + quote.value.values.map { it.currency }
        val fx = market.eurRates(currencies).value
        data.update { it.copy(quote = quote, fx = fx) }
        loaded.value = true
        val stats = market.keyStats(ticker).value
        data.update { it.copy(stats = stats) }
        val stockInsights = if (p != null) insights.forStock(p) else insights.forTicker(ticker)
        data.update { it.copy(insights = stockInsights) }
        val news = market.news(ticker).value
        data.update { it.copy(news = news) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
