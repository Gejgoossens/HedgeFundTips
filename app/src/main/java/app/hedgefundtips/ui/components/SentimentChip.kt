@file:Suppress("MatchingDeclarationName")

package app.hedgefundtips.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftColors

enum class Sentiment { Positive, Neutral, Negative }

/** The word for [sentiment], e.g. for "Was negative". */
fun sentimentLabel(sentiment: Sentiment): Int = when (sentiment) {
    Sentiment.Positive -> R.string.sentiment_positive
    Sentiment.Neutral -> R.string.sentiment_neutral
    Sentiment.Negative -> R.string.sentiment_negative
}

/** How Tom spoke about a stock. Readable without colour: a symbol and a word, not just a tint. */
@Composable
fun SentimentChip(sentiment: Sentiment, modifier: Modifier = Modifier) {
    val (symbol, label, tint) = when (sentiment) {
        Sentiment.Positive -> Triple("▲", R.string.sentiment_positive, HftColors.UpSoft)
        Sentiment.Neutral -> Triple("●", R.string.sentiment_neutral, HftColors.Divider)
        Sentiment.Negative -> Triple("▼", R.string.sentiment_negative, HftColors.DownSoft)
    }
    val shape = MaterialTheme.shapes.small
    Row(
        modifier
            .background(tint, shape)
            .border(1.dp, HftColors.Ink, shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(symbol, style = MaterialTheme.typography.labelMedium, color = HftColors.Ink)
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = HftColors.Ink)
    }
}

@Preview(showBackground = true)
@Composable
private fun SentimentChipPreview() {
    HedgeFundTipsTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Sentiment.entries.forEach { SentimentChip(it) }
        }
    }
}
