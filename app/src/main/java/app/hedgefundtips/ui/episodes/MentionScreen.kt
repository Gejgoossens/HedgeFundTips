@file:Suppress("MatchingDeclarationName")

package app.hedgefundtips.ui.episodes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.HeaderBlock
import app.hedgefundtips.ui.components.OutlinedBlock
import app.hedgefundtips.ui.components.Sentiment
import app.hedgefundtips.ui.components.SentimentChip
import app.hedgefundtips.ui.components.sentimentLabel
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftColors
import java.time.LocalDate
import java.util.Locale

/** What the mention screen can ask of its host. */
data class MentionActions(
    val onBack: () -> Unit = {},
    val onOpenEpisode: (Int) -> Unit = {},
    val onOpenLink: (String) -> Unit = {},
)

/**
 * What Tom said about one ticker in one episode (#38): the short note, then the fuller detail, his own words and
 * where in the video, when the episode has them. Reports what Tom said; never advice.
 */
@Composable
fun MentionScreen(state: MentionState, actions: MentionActions, modifier: Modifier = Modifier) {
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
            TextButton(onClick = actions.onBack, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(stringResource(R.string.back_arrow), color = HftColors.Ink)
            }
        }
        when (state) {
            MentionState.Loading -> Unit
            MentionState.NotFound -> item {
                OutlinedBlock(Modifier.fillMaxWidth()) { Text(stringResource(R.string.mention_not_found)) }
            }
            is MentionState.Loaded -> mention(state.detail, actions)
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

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.mention(detail: MentionDetail, actions: MentionActions) {
    item { MentionHeader(detail) }
    item { ViewBlock(detail) }
    detail.detail?.let { text ->
        item { TextSection(stringResource(R.string.mention_detail_title), text) }
    }
    detail.quote?.let { quote ->
        item { TextSection(stringResource(R.string.mention_quote_title), "“$quote”", italic = true) }
    }
    detail.timestamp?.let { time ->
        item { Text(stringResource(R.string.mention_timestamp, time), style = MaterialTheme.typography.bodyMedium) }
    }
    if (!detail.hasMore) {
        item {
            Text(
                stringResource(R.string.mention_no_detail),
                style = MaterialTheme.typography.bodyMedium,
                color = HftColors.InkSoft,
            )
        }
    }
    item {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = { actions.onOpenEpisode(detail.episodeNumber) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(stringResource(R.string.mention_open_episode) + " →", color = HftColors.Ink)
            }
            detail.videoLink?.let { link ->
                TextButton(
                    onClick = { actions.onOpenLink(link) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    val label = detail.timestamp?.let { stringResource(R.string.mention_watch_from, it) }
                        ?: stringResource(R.string.mention_watch)
                    Text("$label ↗", color = HftColors.Ink)
                }
            }
            if (detail.url.isNotBlank()) {
                TextButton(
                    onClick = { actions.onOpenLink(detail.url) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(stringResource(R.string.episode_show_notes) + " ↗", color = HftColors.Ink)
                }
            }
        }
    }
}

@Composable
private fun MentionHeader(detail: MentionDetail) {
    HeaderBlock {
        Text(
            stringResource(R.string.episode_number, detail.episodeNumber) + " · " +
                detail.date.format(episodeDateFormat),
            style = MaterialTheme.typography.labelMedium,
            color = HftColors.Ink,
        )
        Text(detail.ticker, style = MaterialTheme.typography.headlineSmall, color = HftColors.Ink)
        detail.name?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = HftColors.Ink) }
        Text(detail.episodeTitle, style = MaterialTheme.typography.bodySmall, color = HftColors.Ink)
    }
}

@Composable
private fun ViewBlock(detail: MentionDetail) {
    OutlinedBlock(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SentimentChip(detail.sentiment)
                detail.wasSentiment?.let {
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
            Text(detail.note, style = MaterialTheme.typography.bodyLarge, color = HftColors.Ink)
        }
    }
}

@Composable
private fun TextSection(title: String, text: String, italic: Boolean = false) {
    OutlinedBlock(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = HftColors.Ink)
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = if (italic) FontStyle.Italic else null,
                color = HftColors.Ink,
            )
        }
    }
}

private val previewDetail = MentionDetail(
    episodeNumber = 102,
    date = LocalDate.of(2026, 12, 11),
    episodeTitle = "Voorbeeldaflevering over chips",
    url = "https://example.com/demo-episode-102/",
    ticker = "DEMO",
    name = "Demo Holding",
    sentiment = Sentiment.Negative,
    wasSentiment = Sentiment.Neutral,
    note = "Voorzichtig na een zwak kwartaal.",
    detail = "Tom ziet de marges onder druk staan en verwacht pas in 2027 herstel. Hij noemde een steun rond $40.",
    quote = "Margins are the story here.",
    timestamp = "12:34",
    videoLink = "https://www.youtube.com/watch?v=AAAAAAAAAAA&t=754s",
)

@Preview(showBackground = true, widthDp = 390, heightDp = 1000)
@Composable
private fun MentionScreenPreview() {
    HedgeFundTipsTheme { MentionScreen(MentionState.Loaded(previewDetail), MentionActions()) }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 700)
@Composable
private fun MentionScreenWithoutDetailPreview() {
    val bare = previewDetail.copy(wasSentiment = null, detail = null, quote = null, timestamp = null)
    HedgeFundTipsTheme { MentionScreen(MentionState.Loaded(bare), MentionActions()) }
}
