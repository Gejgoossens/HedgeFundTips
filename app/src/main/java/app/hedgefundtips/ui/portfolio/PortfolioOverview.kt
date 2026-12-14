package app.hedgefundtips.ui.portfolio

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.EmptyCard
import app.hedgefundtips.ui.components.GainLossText
import app.hedgefundtips.ui.components.OutlinedBlock
import app.hedgefundtips.ui.components.Sentiment
import app.hedgefundtips.ui.components.SentimentChip
import app.hedgefundtips.ui.components.TickerTile
import app.hedgefundtips.ui.theme.HftColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val overviewDateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/** Tom's overview: a summary, holdings grouped by his latest view (negative first), then his new ideas. */
fun LazyListScope.overview(state: OverviewUiState, onOpenStock: (String) -> Unit, onOpenEpisode: (Int) -> Unit) {
    item(key = "overview-summary") { OverviewSummary(state) }
    group("negative", R.string.overview_negative, state.negative, onOpenStock)
    group("positive", R.string.overview_positive, state.positive, onOpenStock)
    group("neutral", R.string.overview_neutral, state.neutral, onOpenStock)
    group("none", R.string.overview_not_mentioned, state.notMentioned, onOpenStock)
    item(key = "ideas-title") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.overview_ideas), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.overview_ideas_hint),
                style = MaterialTheme.typography.bodySmall,
                color = HftColors.InkSoft,
            )
        }
    }
    if (state.ideas.isEmpty()) {
        item(key = "ideas-none") { EmptyCard(stringResource(R.string.overview_ideas_none)) }
    }
    itemsIndexed(
        state.ideas,
        key = { i, idea -> "idea-$i-${idea.ticker}" },
    ) { _, idea -> IdeaCard(idea, onOpenEpisode) }
}

private fun LazyListScope.group(
    key: String,
    @StringRes title: Int,
    rows: List<OverviewRow>,
    onOpenStock: (String) -> Unit,
) {
    if (rows.isEmpty()) return
    item(key = "group-$key") {
        Text("${stringResource(title)} (${rows.size})", style = MaterialTheme.typography.titleLarge)
    }
    itemsIndexed(rows, key = { i, row -> "$key-$i-${row.ticker}" }) { _, row -> OverviewCard(row, onOpenStock) }
}

@Composable
private fun OverviewSummary(state: OverviewUiState) {
    val text = if (state.hasHoldings) {
        stringResource(
            R.string.overview_summary,
            state.positive.size,
            state.negative.size,
            state.neutral.size,
            state.notMentioned.size,
        )
    } else {
        stringResource(R.string.empty_positions)
    }
    Text(text, style = MaterialTheme.typography.bodyLarge, color = HftColors.Ink)
}

@Composable
private fun OverviewCard(row: OverviewRow, onOpenStock: (String) -> Unit) {
    OutlinedBlock(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenStock(row.ticker) }) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TickerTile(row.ticker)
                Column(Modifier.weight(1f)) {
                    Text(row.name, style = MaterialTheme.typography.titleMedium, color = HftColors.Ink)
                    Text(row.ticker, style = MaterialTheme.typography.labelMedium, color = HftColors.InkSoft)
                }
                row.returnPercent?.let { GainLossText(it, suffix = "%") }
            }
            if (row.sentiment != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SentimentChip(row.sentiment)
                    row.wasSentiment?.let {
                        Text(
                            stringResource(R.string.stock_view_changed, sentimentWord(it)),
                            style = MaterialTheme.typography.labelMedium,
                            color = HftColors.Ink,
                        )
                    }
                }
                EpisodeLine(row.episodeNumber, row.date)
                row.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@Composable
private fun IdeaCard(idea: IdeaRow, onOpenEpisode: (Int) -> Unit) {
    OutlinedBlock(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenEpisode(idea.episodeNumber) }) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TickerTile(idea.ticker)
                Text(idea.ticker, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.overview_idea_times, idea.times),
                    style = MaterialTheme.typography.labelMedium,
                    color = HftColors.InkSoft,
                )
            }
            SentimentChip(Sentiment.Positive)
            EpisodeLine(idea.episodeNumber, idea.date)
            Text(idea.note, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun EpisodeLine(number: Int?, date: LocalDate?) {
    if (number == null) return
    val label = stringResource(R.string.episode_number, number) + (
        date?.let {
            " · " + it.format(overviewDateFormat)
        } ?: ""
        )
    Text(label, style = MaterialTheme.typography.labelMedium, color = HftColors.InkSoft)
}

@Composable
private fun sentimentWord(sentiment: Sentiment): String = stringResource(
    when (sentiment) {
        Sentiment.Positive -> R.string.sentiment_positive
        Sentiment.Neutral -> R.string.sentiment_neutral
        Sentiment.Negative -> R.string.sentiment_negative
    },
).lowercase(Locale.getDefault())
