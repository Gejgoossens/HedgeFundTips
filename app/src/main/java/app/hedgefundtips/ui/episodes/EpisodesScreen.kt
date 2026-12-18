package app.hedgefundtips.ui.episodes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.EmptyCard
import app.hedgefundtips.ui.components.HeaderBlock
import app.hedgefundtips.ui.components.OutlinedBlock
import app.hedgefundtips.ui.components.TomBadge
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal val episodeDateFormat: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)

/** Bottom space so the last item scrolls clear of the floating navigation. */
private val NavigationClearance = 112.dp

/** The episode archive, newest first. [rows] is null while loading. Pull down to sync episodes now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpisodesScreen(
    rows: List<EpisodeRow>?,
    onOpenEpisode: (Int) -> Unit,
    modifier: Modifier = Modifier,
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        EpisodeList(rows, onOpenEpisode)
    }
}

@Composable
private fun EpisodeList(rows: List<EpisodeRow>?, onOpenEpisode: (Int) -> Unit) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = insets.calculateTopPadding() + 16.dp,
            bottom = insets.calculateBottomPadding() + NavigationClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            HeaderBlock {
                Text(
                    stringResource(R.string.tab_episodes),
                    style = MaterialTheme.typography.headlineSmall,
                    color = HftColors.Ink,
                )
            }
        }
        if (rows != null && rows.isEmpty()) {
            item { EmptyCard(stringResource(R.string.empty_episodes)) }
        }
        items(rows.orEmpty(), key = { it.number }) { row -> EpisodeItem(row, onOpenEpisode) }
    }
}

@Composable
private fun EpisodeItem(row: EpisodeRow, onOpenEpisode: (Int) -> Unit) {
    OutlinedBlock(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenEpisode(row.number) }) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.episode_number, row.number) + " · " + row.date.format(episodeDateFormat),
                    style = MaterialTheme.typography.labelMedium,
                    color = HftColors.InkSoft,
                    modifier = Modifier.weight(1f),
                )
                if (row.mentionsHolding) {
                    Spacer(Modifier.width(8.dp))
                    TomBadge(stringResource(R.string.mentions_holding_cd))
                }
            }
            Text(row.title, style = MaterialTheme.typography.titleMedium, color = HftColors.Ink)
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun EpisodesScreenPreview() {
    HedgeFundTipsTheme {
        EpisodesScreen(
            listOf(
                EpisodeRow(102, LocalDate.of(2026, 12, 11), "Voorbeeldaflevering over chips", true),
                EpisodeRow(101, LocalDate.of(2026, 12, 4), "Rustige week, focus op waarde", false),
            ),
            onOpenEpisode = {},
        )
    }
}
