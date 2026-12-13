package app.hedgefundtips.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.ChartRange
import app.hedgefundtips.ui.components.EmptyCard
import app.hedgefundtips.ui.components.GradientButton
import app.hedgefundtips.ui.components.GradientLineChart
import app.hedgefundtips.ui.components.HeaderBlock
import app.hedgefundtips.ui.components.HoldingCard
import app.hedgefundtips.ui.components.OutlinedBlock
import app.hedgefundtips.ui.components.PortfolioTotalsRow
import app.hedgefundtips.ui.components.PricesLine
import app.hedgefundtips.ui.components.RangeChips
import app.hedgefundtips.ui.components.StatTile
import app.hedgefundtips.ui.components.formatEur
import app.hedgefundtips.ui.theme.HftBrushes
import app.hedgefundtips.ui.theme.HftColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)

/** Bottom space so the last item scrolls clear of the floating navigation. */
private val NavigationClearance = 112.dp

@Composable
fun TodayScreen(
    state: TodayUiState,
    onSelectRange: (ChartRange) -> Unit,
    onOpenEpisode: (Int) -> Unit,
    onAddPosition: () -> Unit,
    onOpenStock: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = insets.calculateTopPadding() + 16.dp,
            bottom = insets.calculateBottomPadding() + NavigationClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { TodayHeader(state, onOpenSettings) }
        if (state.hasPositions) {
            item { Tiles(state) }
            item { PortfolioChart(state, onSelectRange) }
        }
        item {
            val episode = state.latestEpisode
            if (episode == null) {
                EmptyCard(
                    stringResource(R.string.empty_episodes),
                )
            } else {
                EpisodeCard(episode, onOpenEpisode)
            }
        }
        if (state.hasPositions) {
            item {
                Text(stringResource(R.string.holdings_title), style = MaterialTheme.typography.titleLarge)
            }
            items(state.holdings, key = { it.id }) { row -> HoldingCard(row, onOpenStock) }
        } else {
            item { EmptyPositions(onAddPosition) }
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

@Composable
private fun TodayHeader(state: TodayUiState, onOpenSettings: () -> Unit) {
    HeaderBlock {
        val greeting = when (state.greeting) {
            Greeting.Morning -> R.string.greeting_morning
            Greeting.Afternoon -> R.string.greeting_afternoon
            Greeting.Evening -> R.string.greeting_evening
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(greeting),
                style = MaterialTheme.typography.headlineSmall,
                color = HftColors.Ink,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenSettings, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(stringResource(R.string.settings), color = HftColors.Ink)
            }
        }
        if (state.date != LocalDate.MIN) {
            Text(state.date.format(dateFormat), style = MaterialTheme.typography.bodyMedium, color = HftColors.Ink)
        }
        val totals = state.totals
        if (totals != null) {
            Spacer(Modifier.padding(top = 8.dp))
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
private fun Tiles(state: TodayUiState) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(
            state.mentionedCount.toString(),
            stringResource(R.string.tile_mentioned),
            Modifier.weight(1f),
            HftBrushes.OrangeTile,
        )
        StatTile(
            state.stockCount.toString(),
            stringResource(R.string.tile_stocks),
            Modifier.weight(1f),
            HftBrushes.PurpleTile,
        )
        StatTile(
            state.etfCount.toString(),
            stringResource(R.string.tile_etfs),
            Modifier.weight(1f),
            HftBrushes.TealTile,
        )
    }
}

@Composable
private fun PortfolioChart(state: TodayUiState, onSelectRange: (ChartRange) -> Unit) {
    OutlinedBlock(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RangeChips(state.range, onSelectRange)
            if (state.chart.size >= 2) {
                GradientLineChart(state.chart, stringResource(R.string.portfolio_chart_cd))
            } else {
                Text(stringResource(R.string.chart_empty), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun EpisodeCard(episode: LatestEpisodeCard, onOpenEpisode: (Int) -> Unit) {
    val shape = MaterialTheme.shapes.large
    Column(
        Modifier
            .fillMaxWidth()
            .background(HftColors.Night, shape)
            .border(2.dp, HftColors.Orange, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.new_episode) + " · " +
                stringResource(R.string.episode_number, episode.number) + " · " + episode.date.format(dateFormat),
            style = MaterialTheme.typography.labelMedium,
            color = HftColors.OrangeLight,
        )
        Text(episode.title, style = MaterialTheme.typography.titleLarge, color = HftColors.Paper)
        val mentionLine = if (episode.mentionedTickers.isEmpty()) {
            stringResource(R.string.episode_mentions_none)
        } else {
            stringResource(R.string.episode_mentions_holdings, episode.mentionedTickers.joinToString(", "))
        }
        Text(mentionLine, style = MaterialTheme.typography.bodyMedium, color = HftColors.Paper)
        GradientButton(stringResource(R.string.read_summary), onClick = { onOpenEpisode(episode.number) })
    }
}

@Composable
private fun EmptyPositions(onAddPosition: () -> Unit) {
    OutlinedBlock(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.empty_positions), style = MaterialTheme.typography.bodyLarge)
            GradientButton(stringResource(R.string.add_first_position), onClick = onAddPosition)
        }
    }
}
