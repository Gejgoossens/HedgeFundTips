package app.hedgefundtips.ui.stock

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.ChartRange
import app.hedgefundtips.ui.components.GainLossText
import app.hedgefundtips.ui.components.GradientLineChart
import app.hedgefundtips.ui.components.HeaderBlock
import app.hedgefundtips.ui.components.OutlinedBlock
import app.hedgefundtips.ui.components.PricesLine
import app.hedgefundtips.ui.components.RangeChips
import app.hedgefundtips.ui.components.SentimentChip
import app.hedgefundtips.ui.components.SignedEurText
import app.hedgefundtips.ui.components.formatDecimal
import app.hedgefundtips.ui.components.formatEur
import app.hedgefundtips.ui.components.formatMoney
import app.hedgefundtips.ui.theme.HftColors
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val QUANTITY_DECIMALS = 4

internal val stockDateFormat: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/** What the stock screen can ask of its host. */
data class StockActions(
    val onBack: () -> Unit = {},
    val onSelectRange: (ChartRange) -> Unit = {},
    val onEdit: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onOpenEpisode: (Int) -> Unit = {},
    val onOpenLink: (String) -> Unit = {},
)

/** Stock detail (#12): price, chart, the position, key stats, what Tom said, sector signals and news. */
@Composable
fun StockScreen(state: StockUiState, actions: StockActions, modifier: Modifier = Modifier) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = insets.calculateTopPadding() + 8.dp,
            bottom = insets.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { TopActions(state, actions) { confirmDelete = true } }
        item { PriceHeader(state) }
        item { ChartBlock(state, actions.onSelectRange) }
        state.position?.let { item { PositionBlock(it) } }
        state.stats?.takeIf { it.hasAnyShown() }?.let { item { KeyStatsBlock(it, state.earningsDate) } }
        tomSaid(state, actions.onOpenEpisode)
        news(state, actions.onOpenLink)
        item {
            Text(
                stringResource(R.string.not_investment_advice),
                style = MaterialTheme.typography.bodySmall,
                color = HftColors.InkSoft,
            )
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text(stringResource(R.string.position_delete_confirm, state.ticker)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    actions.onDelete()
                }) { Text(stringResource(R.string.position_delete_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun TopActions(state: StockUiState, actions: StockActions, onAskDelete: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = actions.onBack, modifier = Modifier.defaultMinSize(minHeight = 48.dp).weight(1f)) {
            Text(stringResource(R.string.back_arrow), color = HftColors.Ink, modifier = Modifier.fillMaxWidth())
        }
        if (state.position != null) {
            TextButton(onClick = actions.onEdit, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(stringResource(R.string.position_edit_title), color = HftColors.Ink)
            }
            TextButton(onClick = onAskDelete, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(stringResource(R.string.position_delete_yes), color = HftColors.Down)
            }
        }
    }
}

@Composable
private fun PriceHeader(state: StockUiState) {
    HeaderBlock {
        Text(state.ticker, style = MaterialTheme.typography.headlineSmall, color = HftColors.Ink)
        state.name?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = HftColors.Ink) }
        val price = state.price
        val currency = state.currency
        if (price != null && currency != null) {
            Text(formatMoney(price, currency), style = MaterialTheme.typography.displaySmall, color = HftColors.Ink)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.dayChange?.let { GainLossText(it, suffix = " $currency") }
                state.dayChangePercent?.let { GainLossText(it, suffix = "%") }
            }
        } else if (!state.loading) {
            Text(stringResource(R.string.no_price), style = MaterialTheme.typography.bodyLarge, color = HftColors.Ink)
        }
        PricesLine(state.pricesAt, state.stale, 0)
    }
}

@Composable
private fun ChartBlock(state: StockUiState, onSelectRange: (ChartRange) -> Unit) {
    OutlinedBlock(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RangeChips(state.range, onSelectRange)
            if (state.chart.size >= 2) {
                GradientLineChart(state.chart, stringResource(R.string.stock_chart_cd, state.ticker))
            } else {
                Text(stringResource(R.string.chart_empty), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun PositionBlock(position: PositionPart) {
    Block(stringResource(R.string.stock_position)) {
        LabelValue(stringResource(R.string.stock_quantity), formatDecimal(position.quantity, QUANTITY_DECIMALS))
        LabelValue(stringResource(R.string.stock_average_price), formatMoney(position.averagePrice, position.currency))
        position.valueEur?.let { LabelValue(stringResource(R.string.stock_value), formatEur(it)) }
        position.returnEur?.let { gain ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.total_return),
                    style = MaterialTheme.typography.bodyMedium,
                    color = HftColors.InkSoft,
                    modifier = Modifier.weight(1f),
                )
                SignedEurText(gain)
                position.returnPercent?.let { GainLossText(it, suffix = "%") }
            }
        }
    }
}

private fun LazyListScope.tomSaid(state: StockUiState, onOpenEpisode: (Int) -> Unit) {
    item { Text(stringResource(R.string.stock_tom_said), style = MaterialTheme.typography.titleLarge) }
    if (state.tomLoaded && state.tomSaid.isEmpty() && state.sectorNotes.isEmpty()) {
        item { Text(stringResource(R.string.stock_tom_said_none), style = MaterialTheme.typography.bodyMedium) }
    }
    // Keys carry the index too, so a repeated row can never crash the list.
    itemsIndexed(state.tomSaid, key = { i, said -> "tom-$i-${said.episodeNumber}" }) { _, said ->
        OutlinedBlock(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenEpisode(said.episodeNumber) }) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.episode_number, said.episodeNumber) + " · " +
                        said.date.format(stockDateFormat),
                    style = MaterialTheme.typography.labelMedium,
                    color = HftColors.InkSoft,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SentimentChip(said.sentiment)
                    said.wasSentiment?.let {
                        Text(
                            stringResource(
                                R.string.stock_view_changed,
                                stringResource(sentimentLabel(it)).lowercase(Locale.getDefault()),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = HftColors.Ink,
                        )
                    }
                }
                Text(said.note, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    itemsIndexed(state.sectorNotes, key = { i, note -> "sector-$i-${note.episodeNumber}" }) { _, note ->
        OutlinedBlock(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenEpisode(note.episodeNumber) }) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.episode_number, note.episodeNumber) + " · " +
                        stringResource(R.string.stock_sector_signal, note.sector.replaceFirstChar { it.uppercase() }),
                    style = MaterialTheme.typography.labelMedium,
                    color = HftColors.InkSoft,
                )
                SentimentChip(note.sentiment)
                Text(note.note, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun LazyListScope.news(state: StockUiState, onOpenLink: (String) -> Unit) {
    item { Text(stringResource(R.string.stock_news), style = MaterialTheme.typography.titleLarge) }
    if (state.news.isEmpty()) {
        item { Text(stringResource(R.string.stock_news_none), style = MaterialTheme.typography.bodyMedium) }
    }
    itemsIndexed(state.news, key = { i, news -> "news-$i-${news.link}" }) { _, item ->
        OutlinedBlock(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenLink(item.link) }) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text(item.publisher, style = MaterialTheme.typography.bodySmall, color = HftColors.InkSoft)
            }
        }
    }
}

@Composable
internal fun Block(title: String, content: @Composable () -> Unit) {
    OutlinedBlock(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
internal fun LabelValue(label: String, value: String) {
    Row {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = HftColors.InkSoft,
            modifier = Modifier.weight(1f),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, color = HftColors.Ink)
    }
}

private fun sentimentLabel(sentiment: app.hedgefundtips.ui.components.Sentiment): Int = when (sentiment) {
    app.hedgefundtips.ui.components.Sentiment.Positive -> R.string.sentiment_positive
    app.hedgefundtips.ui.components.Sentiment.Neutral -> R.string.sentiment_neutral
    app.hedgefundtips.ui.components.Sentiment.Negative -> R.string.sentiment_negative
}
