package app.hedgefundtips.ui.episodes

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.HeaderBlock
import app.hedgefundtips.ui.components.OutlinedBlock
import app.hedgefundtips.ui.components.Sentiment
import app.hedgefundtips.ui.components.SentimentChip
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftColors
import java.time.LocalDate

/** One episode: summary, what Tom said about the owner's holdings, new ideas. Reports what Tom said; no advice. */
@Composable
fun EpisodeScreen(
    state: EpisodeDetailState,
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenMention: (Int, String) -> Unit = { _, _ -> },
) {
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
        item {
            TextButton(onClick = onBack, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(stringResource(R.string.back_arrow), color = HftColors.Ink)
            }
        }
        when (state) {
            EpisodeDetailState.Loading -> Unit
            EpisodeDetailState.NotFound -> item {
                OutlinedBlock(Modifier.fillMaxWidth()) { Text(stringResource(R.string.episode_not_found)) }
            }
            is EpisodeDetailState.Loaded -> detail(state.detail, onOpenLink, onOpenMention)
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

private fun LazyListScope.detail(
    detail: EpisodeDetail,
    onOpenLink: (String) -> Unit,
    onOpenMention: (Int, String) -> Unit,
) {
    item {
        HeaderBlock {
            Text(
                stringResource(R.string.episode_number, detail.number) + " · " + detail.date.format(episodeDateFormat),
                style = MaterialTheme.typography.labelMedium,
                color = HftColors.Ink,
            )
            Text(detail.title, style = MaterialTheme.typography.headlineSmall, color = HftColors.Ink)
            if (detail.url.isNotBlank()) {
                TextButton(
                    onClick = { onOpenLink(detail.url) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(stringResource(R.string.episode_show_notes) + " ↗", color = HftColors.Ink)
                }
            }
        }
    }
    item {
        Section(stringResource(R.string.episode_summary)) {
            detail.summary.forEach { point ->
                Row {
                    Text("•  ", style = MaterialTheme.typography.bodyLarge)
                    Text(point, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
    if (detail.yourHoldings.isNotEmpty()) {
        item { Text(stringResource(R.string.holdings_title), style = MaterialTheme.typography.titleLarge) }
        items(detail.yourHoldings, key = { "held-" + it.ticker }) { row ->
            MentionItem(row) { onOpenMention(detail.number, it) }
        }
    }
    // "View changed" and sector signals arrive with #14.
    if (detail.newIdeas.isNotEmpty()) {
        item { Text(stringResource(R.string.episode_new_ideas), style = MaterialTheme.typography.titleLarge) }
        items(detail.newIdeas, key = { "idea-" + it.ticker }) { row ->
            MentionItem(row) { onOpenMention(detail.number, it) }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    OutlinedBlock(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = HftColors.Ink)
            content()
        }
    }
}

@Composable
private fun MentionItem(row: MentionRow, onOpen: (String) -> Unit) {
    OutlinedBlock(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(row.ticker) }) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(row.ticker, style = MaterialTheme.typography.titleMedium, color = HftColors.Ink)
                    row.name?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = HftColors.InkSoft) }
                }
                SentimentChip(row.sentiment)
            }
            Text(row.note, style = MaterialTheme.typography.bodyMedium, color = HftColors.Ink)
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 1200)
@Composable
private fun EpisodeScreenPreview() {
    val detail = EpisodeDetail(
        number = 102,
        date = LocalDate.of(2026, 12, 11),
        title = "Voorbeeldaflevering over chips",
        url = "https://example.com/demo-episode-102/",
        summary = listOf("Punt een.", "Punt twee.", "Punt drie."),
        yourHoldings = listOf(MentionRow("DEMO", "Demo Holding", Sentiment.Positive, "Blijft positief.")),
        newIdeas = listOf(MentionRow("TEST.AS", null, Sentiment.Negative, "Voorzichtig na een zwak kwartaal.")),
    )
    HedgeFundTipsTheme {
        EpisodeScreen(EpisodeDetailState.Loaded(detail), onBack = {}, onOpenLink = {})
    }
}
