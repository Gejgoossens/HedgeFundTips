package app.hedgefundtips.ui.portfolio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.EmptyCard
import app.hedgefundtips.ui.components.HeaderBlock
import app.hedgefundtips.ui.components.HoldingCard
import app.hedgefundtips.ui.components.HoldingRow
import app.hedgefundtips.ui.components.PortfolioTotalsRow
import app.hedgefundtips.ui.components.PricesLine
import app.hedgefundtips.ui.components.formatEur
import app.hedgefundtips.ui.theme.HftColors

/** Bottom padding so the last row clears the floating navigation pill. */
private val NavigationClearance = 112.dp

/** The Portfolio tab: totals, then holdings split into stocks and ETFs. Pull down to refresh prices. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortfolioScreen(
    state: PortfolioUiState,
    onRefresh: () -> Unit,
    onSelectFilter: (HoldingFilter) -> Unit,
    onOpenStock: (String) -> Unit,
    onAddPosition: () -> Unit,
    modifier: Modifier = Modifier,
    importOutcome: ImportOutcome? = null,
    onImport: () -> Unit = {},
    onSelectView: (PortfolioView) -> Unit = {},
    onOpenEpisode: (Int) -> Unit = {},
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = insets.calculateTopPadding() + 16.dp,
                bottom = insets.calculateBottomPadding() + NavigationClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { PortfolioHeader(state) }
            item { ImportRow(importOutcome, onImport) }
            if (!state.hasPositions) {
                item { EmptyCard(stringResource(R.string.empty_positions)) }
                item {
                    Text(
                        stringResource(R.string.add_first_position),
                        style = MaterialTheme.typography.titleMedium,
                        color = HftColors.BlueInk,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(role = Role.Button, onClick = onAddPosition)
                            .padding(vertical = 12.dp),
                    )
                }
            } else {
                item { ViewChips(state.view, onSelectView) }
                if (state.view == PortfolioView.Overview) {
                    overview(state.overview, onOpenStock, onOpenEpisode)
                } else {
                    item { FilterChips(state.filter, onSelectFilter) }
                    if (state.showStocks) section(R.string.tile_stocks, state.stocks, onOpenStock)
                    if (state.showEtfs) section(R.string.tile_etfs, state.etfs, onOpenStock)
                }
            }
            item {
                Text(
                    stringResource(R.string.not_investment_advice),
                    style = MaterialTheme.typography.bodySmall,
                    color = HftColors.InkSoft,
                )
            }
        }
    }
}

private fun LazyListScope.section(title: Int, rows: List<HoldingRow>, onOpenStock: (String) -> Unit) {
    item(key = "title-$title") {
        Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
    }
    items(rows, key = { it.id }) { HoldingCard(it, onOpenStock) }
}

@Composable
private fun PortfolioHeader(state: PortfolioUiState) {
    HeaderBlock {
        Text(stringResource(R.string.tab_portfolio), style = MaterialTheme.typography.headlineSmall)
        val totals = state.totals
        if (totals != null) {
            Text(
                stringResource(R.string.total_value),
                style = MaterialTheme.typography.labelMedium,
                color = HftColors.Ink,
            )
            Text(formatEur(totals.value), style = MaterialTheme.typography.displaySmall, color = HftColors.Ink)
            PortfolioTotalsRow(totals)
            PricesLine(state.pricesAt, state.pricesStale, totals.noPriceCount)
        }
    }
}

@Composable
private fun ImportRow(outcome: ImportOutcome?, onImport: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.import_file),
            style = MaterialTheme.typography.titleMedium,
            color = HftColors.BlueInk,
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clickable(role = Role.Button, onClick = onImport)
                .padding(vertical = 12.dp),
        )
        val message = when (outcome) {
            null -> null
            ImportOutcome.Unreadable -> stringResource(R.string.import_unreadable)
            is ImportOutcome.Imported -> buildString {
                append(stringResource(R.string.import_done, outcome.count))
                if (outcome.skippedLines.isNotEmpty()) {
                    append(' ')
                    append(stringResource(R.string.import_skipped, outcome.skippedLines.joinToString(", ")))
                }
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = HftColors.Ink) }
    }
}

@Composable
private fun ViewChips(selected: PortfolioView, onSelect: (PortfolioView) -> Unit) {
    Chips(
        options = PortfolioView.entries.map { view ->
            view to if (view == PortfolioView.Positions) R.string.view_positions else R.string.view_overview
        },
        selected = selected,
        onSelect = onSelect,
    )
}

@Composable
private fun FilterChips(selected: HoldingFilter, onSelect: (HoldingFilter) -> Unit) {
    Chips(
        options = HoldingFilter.entries.map { filter ->
            filter to when (filter) {
                HoldingFilter.All -> R.string.filter_all
                HoldingFilter.Stocks -> R.string.tile_stocks
                HoldingFilter.Etfs -> R.string.tile_etfs
            }
        },
        selected = selected,
        onSelect = onSelect,
    )
}

@Composable
private fun <T> Chips(options: List<Pair<T, Int>>, selected: T, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (filter, label) ->
            val isSelected = filter == selected
            Box(
                Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { this.selected = isSelected }
                    .clickable(role = Role.Tab) { onSelect(filter) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) HftColors.Paper else HftColors.Ink,
                    modifier = Modifier
                        .background(
                            if (isSelected) HftColors.BlueInk else HftColors.BlueSoft,
                            MaterialTheme.shapes.small,
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}
