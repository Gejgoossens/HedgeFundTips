@file:Suppress("MatchingDeclarationName")

package app.hedgefundtips.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftColors
import app.hedgefundtips.ui.theme.HftOutline

/** One tab in the [PillNavigationBar]. */
data class PillTab(val label: String, val selected: Boolean, val onClick: () -> Unit)

/** The floating white pill with the tabs; the active tab is an orange pill. Tabs are at least 48dp tall. */
@Composable
fun PillNavigationBar(tabs: List<PillTab>, modifier: Modifier = Modifier) {
    Box(modifier.padding(end = HftOutline.ShadowX, bottom = HftOutline.ShadowY)) {
        Box(
            Modifier
                .matchParentSize()
                .padding(start = HftOutline.ShadowX, top = HftOutline.ShadowY)
                .background(HftColors.Ink, CircleShape),
        )
        Row(
            Modifier
                .background(HftColors.Paper, CircleShape)
                .border(HftOutline.Width, HftColors.Ink, CircleShape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            tabs.forEach { tab ->
                Box(
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .background(if (tab.selected) HftColors.Orange else HftColors.Paper, CircleShape)
                        .semantics { selected = tab.selected }
                        .clickable(role = Role.Tab, onClick = tab.onClick)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(tab.label, style = MaterialTheme.typography.labelLarge, color = HftColors.Ink)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PillNavigationBarPreview() {
    HedgeFundTipsTheme {
        PillNavigationBar(
            listOf(PillTab("Today", true) {}, PillTab("Portfolio", false) {}, PillTab("Episodes", false) {}),
        )
    }
}
